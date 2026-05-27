/*
 * Copyright (c) 2024 Moataz Hussein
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
package com.github.mizosoft.methanol.internal.extensions;

import static java.util.Objects.requireNonNull;
import com.github.mizosoft.methanol.internal.Utils;
import com.github.mizosoft.methanol.internal.flow.FlowSupport;
import com.github.mizosoft.methanol.internal.flow.Prefetcher;
import com.github.mizosoft.methanol.internal.flow.Upstream;
import com.google.errorprone.annotations.concurrent.GuardedBy;
import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.net.http.HttpResponse.BodySubscriber;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedByInterruptException;
import java.nio.channels.ClosedChannelException;
import java.nio.channels.InterruptibleChannel;
import java.nio.channels.ReadableByteChannel;
import java.nio.channels.spi.AbstractInterruptibleChannel;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow.Subscription;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * A subscriber that exposes the flow of bytes as a {@link ReadableByteChannel}. The channel is
 * {@link InterruptibleChannel} and either closing it asynchronously or interrupting the reader
 * thread causes blocks on {@code read()} to throw the appropriate exception and the upstream to be
 * cancelled. Any errors received from upstream are immediately thrown when reading if detected,
 * even if some bytes were available.
 */
public final class ByteChannelBodySubscriber implements BodySubscriber<ReadableByteChannel> {

    private static final ByteBuffer TOMBSTONE = ByteBuffer.allocate(0);

    private static final List<ByteBuffer> TOMBSTONE_LIST = List.of(TOMBSTONE);

    private static final VarHandle PENDING_EXCEPTION;

    static {
        try {
            PENDING_EXCEPTION = MethodHandles.lookup().findVarHandle(Channel.class, "pendingException", Throwable.class);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private final Upstream upstream = new Upstream();

    private final Prefetcher prefetcher = new Prefetcher();

    private final Channel channel = new Channel(FlowSupport.prefetch());

    public ByteChannelBodySubscriber() {
    }

    @Override
    public CompletionStage<ReadableByteChannel> getBody() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public void onSubscribe(Subscription subscription) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public void onNext(List<ByteBuffer> item) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public void onError(Throwable throwable) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public void onComplete() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    enum ReceiveResult {

        CLOSED, OVERFLOWED, RECEIVED
    }

    private static final class ConsumedPendingException extends Exception {

        // Not thrown, just used for CAS control.
        @SuppressWarnings("StaticAssignmentOfThrowable")
        static final ConsumedPendingException INSTANCE = new ConsumedPendingException();

        private ConsumedPendingException() {
            super("", null, false, false);
        }
    }

    // ByteBuffer sentinel values.
    @SuppressWarnings("ReferenceEquality")
    private final class Channel extends AbstractInterruptibleChannel implements ReadableByteChannel {

        private final Lock readLock = new ReentrantLock();

        private final Deque<ByteBuffer> polledBuffers = new ArrayDeque<>();

        private final BlockingQueue<List<ByteBuffer>> readQueue;

        // VarHandle indirection.
        @SuppressWarnings("unused")
        @MonotonicNonNull
        private volatile Throwable pendingException;

        Channel(int capacity) {
            // Make room for TOMBSTONE_LIST.
            readQueue = new ArrayBlockingQueue<>(capacity + 1);
        }

        ReceiveResult receive(List<ByteBuffer> buffers) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        void receiveCompletion(@Nullable Throwable exception) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public int read(ByteBuffer dst) throws IOException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private void requireOpen() throws IOException {
            if (!isOpen()) {
                throw new ClosedChannelException();
            }
        }

        private void throwIfPending() throws IOException {
            var exception = pendingException;
            if (exception != null && exception != ConsumedPendingException.INSTANCE) {
                throw new IOException("Upstream error", exception);
            }
        }

        @GuardedBy("readLock")
        private int readBytes(ByteBuffer dst) throws IOException {
            int read = 0;
            try {
                begin();
                while (dst.hasRemaining() && isOpen()) {
                    ByteBuffer next;
                    if (read <= 0) {
                        next = takeNext();
                    } else if ((next = pollNext()) == null) {
                        break;
                    }
                    throwIfPending();
                    if (next == TOMBSTONE) {
                        // Only expose EOF if no bytes were read.
                        if (read == 0) {
                            read = -1;
                        }
                        break;
                    } else {
                        read += Utils.copyRemaining(next, dst);
                    }
                }
            } finally {
                end(read > 0);
            }
            return read;
        }

        @GuardedBy("readLock")
        @Nullable
        private ByteBuffer pollNext() {
            ByteBuffer next;
            while ((next = nextPolled()) == null) {
                var buffers = readQueue.poll();
                if (buffers == null) {
                    return null;
                }
                polledBuffers.addAll(buffers);
                updatePrefetcher();
            }
            return next;
        }

        @GuardedBy("readLock")
        private ByteBuffer takeNext() throws ClosedByInterruptException {
            ByteBuffer next;
            while ((next = nextPolled()) == null) {
                try {
                    var buffers = readQueue.take();
                    polledBuffers.addAll(buffers);
                    updatePrefetcher();
                } catch (InterruptedException e) {
                    // Assert interruption status.
                    Thread.currentThread().interrupt();
                    throw new ClosedByInterruptException();
                }
            }
            return next;
        }

        @GuardedBy("readLock")
        @Nullable
        private ByteBuffer nextPolled() {
            ByteBuffer next;
            while ((next = polledBuffers.peek()) != null) {
                if (next.hasRemaining() || next == TOMBSTONE) {
                    return next;
                }
                // Consume.
                polledBuffers.poll();
            }
            return null;
        }

        @GuardedBy("readLock")
        void updatePrefetcher() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        protected void implCloseChannel() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
