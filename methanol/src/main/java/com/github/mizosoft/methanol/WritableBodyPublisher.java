/*
 * Copyright (c) 2025 Moataz Hussein
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package com.github.mizosoft.methanol;

import static com.github.mizosoft.methanol.internal.Validate.requireArgument;
import static com.github.mizosoft.methanol.internal.Validate.requireState;
import static java.util.Objects.requireNonNull;
import com.github.mizosoft.methanol.internal.Utils;
import com.github.mizosoft.methanol.internal.flow.AbstractPollableSubscription;
import com.github.mizosoft.methanol.internal.flow.FlowSupport;
import com.google.errorprone.annotations.concurrent.GuardedBy;
import java.io.Flushable;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.nio.ByteBuffer;
import java.nio.channels.AsynchronousCloseException;
import java.nio.channels.Channels;
import java.nio.channels.ClosedChannelException;
import java.nio.channels.WritableByteChannel;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.Flow.Publisher;
import java.util.concurrent.Flow.Subscriber;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BooleanSupplier;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * A {@code BodyPublisher} that allows streaming the body's content through an {@code OutputStream}
 * or a {@code WritableByteChannel}. It is recommended to use {@link
 * MoreBodyPublishers#ofOutputStream} or {@link MoreBodyPublishers#ofWritableByteChannel} instead of
 * directly using this class.
 *
 * <p>After writing is finished, the publisher must be closed to complete the request (either by
 * calling {@link #close()} or closing the {@code OutputStream} or the {@code WritableByteChannel},
 * or using a try-with-resources construct). Additionally, {@link #closeExceptionally(Throwable)}
 * can be used to fail the request in case an error is encountered while writing.
 *
 * <p>Note that ({@link #contentLength()} always returns {@code -1}). If the content length is known
 * prior to writing, {@link BodyPublishers#fromPublisher(Publisher, long)} can be used to attach the
 * known length to this publisher.
 */
public final class WritableBodyPublisher implements BodyPublisher, Flushable, AutoCloseable {

    private static final VarHandle STATE;

    static {
        try {
            STATE = MethodHandles.lookup().findVarHandle(WritableBodyPublisher.class, "state", State.class);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static final int SIGNALS_AVAILABLE_BIT = 1 << 31;

    private final AtomicBoolean subscribed = new AtomicBoolean();

    private final Stream stream;

    // VarHandle indirection.
    @SuppressWarnings("FieldMayBeFinal")
    private State state = Initial.INSTANCE;

    private interface State {
    }

    private enum Initial implements State {

        INSTANCE
    }

    private static final class Subscribed implements State {

        final SubscriptionImpl subscription;

        Subscribed(SubscriptionImpl subscription) {
            this.subscription = requireNonNull(subscription);
        }
    }

    private static final class Closed implements State {

        static final Closed NORMALLY = new Closed(null);

        @Nullable
        final Throwable exception;

        Closed(@Nullable Throwable exception) {
            this.exception = exception;
        }

        static Closed normally() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        static Closed exceptionally(Throwable exception) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    @MonotonicNonNull
    private WritableByteChannel lazyChannel;

    @MonotonicNonNull
    private OutputStream lazyOutputStream;

    private WritableBodyPublisher(int bufferSize, int memoryQuota, QueuedMemoryTracker tracker) {
        requireArgument(bufferSize > 0, "Non-positive bufferSize");
        requireArgument(memoryQuota > 0, "Non-positive maxBufferedBytes");
        requireArgument(memoryQuota >= bufferSize, "memoryQuota < bufferSize");
        this.stream = new Stream(bufferSize, memoryQuota, this::isClosed, requireNonNull(tracker));
    }

    /**
     * Returns a {@code WritableByteChannel} for writing this body's content.
     */
    public WritableByteChannel byteChannel() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a {@code OutputStream} for writing this body's content.
     */
    public OutputStream outputStream() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Unless already closed, causes the subscribed (or yet to subscribe) client to fail with the
     * given exception.
     */
    public void closeExceptionally(Throwable exception) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Unless already closed, causes the subscribed (or yet to subscribe) client to be completed after
     * the content written so far has been consumed.
     */
    @Override
    public void close() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns {@code true} if this publisher is closed by either {@link #close} or {@link
     * #closeExceptionally}.
     */
    public boolean isClosed() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Makes any buffered content available for consumption by downstream.
     *
     * @throws IllegalStateException if closed
     * @throws UncheckedIOException if an interruption occurs while waiting
     */
    @Override
    public void flush() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public long contentLength() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public void subscribe(Subscriber<? super ByteBuffer> subscriber) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @SuppressWarnings("AssignmentExpression")
    private void fireOrKeepAliveOnNextIf(boolean condition) {
        State currentState;
        if (condition && (currentState = state) instanceof Subscribed) {
            ((Subscribed) currentState).subscription.fireOrKeepAliveOnNext();
        }
    }

    /**
     * Returns a new {@code WritableBodyPublisher}.
     */
    public static WritableBodyPublisher create() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code WritableBodyPublisher} with the given buffer size (number of bytes to
     * buffer before making them available to the HTTP client).
     */
    public static WritableBodyPublisher create(int bufferSize) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    // For testing.
    interface QueuedMemoryTracker {

        void queued(int size);

        void dequeued(int size);
    }

    private enum NoopQueuedMemoryTracker implements QueuedMemoryTracker {

        INSTANCE;

        @Override
        public void queued(int size) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void dequeued(int size) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    static WritableBodyPublisher create(int bufferSize, QueuedMemoryTracker queuedMemoryTracker) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    static int queuedMemoryQuotaFor(int bufferSize) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private final class SinkChannel implements WritableByteChannel {

        SinkChannel() {
        }

        @Override
        public int write(ByteBuffer src) throws IOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public boolean isOpen() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void close() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    /**
     * WritableByteChannel adapter for an OutputStream. Most work is done by Channels::newOutputStream
     * but overridden to forward flush() and close() to this publisher.
     */
    private final class SinkOutputStream extends OutputStream {

        private final OutputStream out;

        SinkOutputStream(WritableByteChannel channel) {
            this.out = Channels.newOutputStream(channel);
        }

        @Override
        public void write(int b) throws IOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void flush() throws IOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void close() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private final class SubscriptionImpl extends AbstractPollableSubscription<ByteBuffer> {

        SubscriptionImpl(Subscriber<? super ByteBuffer> downstream) {
            super(downstream, FlowSupport.SYNC_EXECUTOR);
        }

        @Override
        @Nullable
        protected ByteBuffer poll() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        protected boolean isComplete() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        protected void abort(boolean flowInterrupted) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private static final class Stream {

        private final Lock lock = new ReentrantLock();

        private final Condition hasQueuedMemoryQuota = lock.newCondition();

        /**
         * A lock that serializes writing to {@code pipe}.
         */
        @GuardedBy("lock")
        private final Queue<ByteBuffer> queue = new ArrayDeque<>();

        private final QueuedMemoryTracker queuedMemoryTracker;

        /**
         * Checks whether the publisher is closed. Used for checking asynchronous closure.
         */
        private final BooleanSupplier isClosed;

        private final int queuedMemoryQuota;

        private final int bufferSize;

        @GuardedBy("lock")
        private int queuedMemory;

        @GuardedBy("lock")
        @Nullable
        private ByteBuffer sinkBuffer;

        Stream(int bufferSize, int queuedMemoryQuota, BooleanSupplier isClosed, QueuedMemoryTracker queuedMemoryTracker) {
            this.bufferSize = bufferSize;
            this.queuedMemoryQuota = queuedMemoryQuota;
            this.isClosed = isClosed;
            this.queuedMemoryTracker = queuedMemoryTracker;
        }

        int write(ByteBuffer src) throws IOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        boolean flush() throws InterruptedIOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @GuardedBy("lock")
        private boolean flush(boolean closing) throws InterruptedIOException {
            var buffer = sinkBuffer;
            if (buffer == null || buffer.position() == 0) {
                return false;
            }
            // Only wait for space if we're not closing. Otherwise, this will be the last buffer to push
            // so there is no need to thwart.
            var remainingSlice = buffer.slice();
            var readableBuffer = buffer.flip().asReadOnlyBuffer();
            if (!closing) {
                try {
                    while (queuedMemory > queuedMemoryQuota - readableBuffer.remaining()) {
                        hasQueuedMemoryQuota.await();
                    }
                } catch (InterruptedException e) {
                    throw Utils.toInterruptedIOException(e);
                }
            }
            if (closing) {
                sinkBuffer = null;
            } else if (buffer.position() < buffer.limit()) {
                // Keep the remaining free space.
                sinkBuffer = remainingSlice;
            }
            queue.add(readableBuffer);
            queuedMemory += readableBuffer.remaining();
            queuedMemoryTracker.queued(readableBuffer.remaining());
            return true;
        }

        void close(boolean flowInterrupted) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Nullable
        ByteBuffer poll() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        boolean isComplete() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
