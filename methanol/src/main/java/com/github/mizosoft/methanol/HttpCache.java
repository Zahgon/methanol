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

import static com.github.mizosoft.methanol.internal.Validate.castNonNull;
import static com.github.mizosoft.methanol.internal.Validate.requireArgument;
import static com.github.mizosoft.methanol.internal.Validate.requireState;
import static java.util.Objects.requireNonNull;
import static java.util.Objects.requireNonNullElse;
import static java.util.Objects.requireNonNullElseGet;
import com.github.mizosoft.methanol.Methanol.Interceptor;
import com.github.mizosoft.methanol.internal.Utils;
import com.github.mizosoft.methanol.internal.cache.CacheInterceptor;
import com.github.mizosoft.methanol.internal.cache.CacheReadingPublisher;
import com.github.mizosoft.methanol.internal.cache.CacheResponse;
import com.github.mizosoft.methanol.internal.cache.CacheResponseMetadata;
import com.github.mizosoft.methanol.internal.cache.CacheWritingPublisher;
import com.github.mizosoft.methanol.internal.cache.DiskStore;
import com.github.mizosoft.methanol.internal.cache.InternalStorageExtension;
import com.github.mizosoft.methanol.internal.cache.LocalCache;
import com.github.mizosoft.methanol.internal.cache.NetworkResponse;
import com.github.mizosoft.methanol.internal.cache.Store;
import com.github.mizosoft.methanol.internal.cache.Store.Viewer;
import com.github.mizosoft.methanol.internal.concurrent.SharedExecutors;
import com.github.mizosoft.methanol.internal.flow.FlowSupport;
import com.github.mizosoft.methanol.internal.function.Unchecked;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.io.Flushable;
import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * An <a href="https://developer.mozilla.org/en-US/docs/Web/HTTP/Caching">HTTP cache</a> that
 * resides between a {@link Methanol} client and its backend {@code HttpClient}.
 *
 * <p>An {@code HttpCache} instance is utilized by configuring it with {@link
 * Methanol.Builder#cache(HttpCache)}. The cache operates by inserting itself as an {@code
 * Interceptor} that can short-circuit requests by serving responses from a specified storage.
 *
 * @see <a href="https://mizosoft.github.io/methanol/caching/">Caching with Methanol</a>
 */
public final class HttpCache implements AutoCloseable, Flushable {

    private static final Logger logger = System.getLogger(HttpCache.class.getName());

    private static final int CACHE_VERSION = 1;

    private final Store store;

    private final Executor executor;

    private final boolean isDefaultExecutor;

    private final StatsRecorder statsRecorder;

    private final Clock clock;

    private final boolean synchronizeWrites;

    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private final Optional<Listener> userListener;

    private final Listener listener;

    private final LocalCache asyncLocalCache;

    private final LocalCache syncLocalCache;

    private volatile boolean disable;

    private HttpCache(Store store, Executor executor, boolean isDefaultExecutor, Builder builder) {
        this.store = requireNonNull(store);
        this.executor = requireNonNull(executor);
        this.isDefaultExecutor = isDefaultExecutor;
        this.statsRecorder = requireNonNullElseGet(builder.statsRecorder, StatsRecorder::createConcurrentRecorder);
        this.clock = requireNonNullElse(builder.clock, Utils.systemMillisUtc());
        this.synchronizeWrites = builder.synchronizeWrites;
        this.userListener = Optional.ofNullable(builder.listener);
        this.listener = new CompositeListener(userListener.orElse(DisabledListener.INSTANCE), new StatsRecordingListener(statsRecorder));
        this.asyncLocalCache = new LocalCacheImpl(executor);
        this.syncLocalCache = new LocalCacheImpl(FlowSupport.SYNC_EXECUTOR);
    }

    Store store() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns the directory used by this cache if entries are being cached on disk.
     */
    public Optional<Path> directory() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns this cache's max size in bytes.
     */
    public long maxSize() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns an {@code Optional} containing this cache's executor if one is explicitly set.
     */
    public Optional<Executor> executor() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns the {@link Listener} set by the user.
     */
    public Optional<Listener> listener() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns the size this cache occupies in bytes.
     */
    public long size() throws IOException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a snapshot of statistics accumulated so far.
     */
    public Stats stats() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a snapshot of statistics accumulated so far for the given {@code URI}.
     */
    public Stats stats(URI uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Initializes this cache. A cache that operates on disk needs to initialize its in-memory data
     * structures before usage to restore indexing data from previous sessions. Initialization entails
     * reading index files, iterating over entries available on cache's directory and possibly
     * creating new index files.
     *
     * <p>The cache initializes itself automatically on first use. An application might choose to call
     * this method (or {@link #initializeAsync()}) during its startup sequence to allow the cache to
     * operate directly when it's first used.
     *
     * @deprecated As of {@code 1.8.0}, a cache is always initialized when created.
     */
    @Deprecated(since = "1.8.0", forRemoval = true)
    public void initialize() {
    }

    /**
     * Asynchronously {@link #initialize() initializes} this cache
     *
     * @deprecated As of {@code 1.8.0}, a cache is always initialized when created.
     */
    @Deprecated(since = "1.8.0", forRemoval = true)
    // Inlining is meaningless.
    @SuppressWarnings("InlineMeSuggester")
    public CompletableFuture<Void> initializeAsync() {
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Returns an iterator over the {@code URIs} of responses known to this cache. The returned
     * iterator supports removal.
     */
    public Iterator<URI> uris() throws IOException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Removes all entries from this cache.
     *
     * @throws IllegalStateException if closed
     */
    public void clear() throws IOException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Removes the entry associated with the given URI if one is present.
     *
     * @throws IllegalStateException if closed
     */
    public boolean remove(URI uri) throws IOException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Removes the entry associated with the given request if one is present.
     *
     * @throws IllegalStateException if closed
     */
    public boolean remove(HttpRequest request) throws IOException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets whether this cache is enabled. A disabled cache neither reads from nor writes to
     * underlying storage, just as if it was never installed. Caches start enabled, and can be later
     * disabled and re-enabled any number of times.
     *
     * <p>This function is intended to be used to disable the cache when underlying storage
     * disconnects or becomes faulty, and consequently reading from or writing to the cache always
     * fails. This can be detected when too many {@link Listener#onWriteFailure(HttpRequest,
     * Throwable) write} and/or {@link Listener#onReadFailure(HttpRequest, Throwable) read} failures
     * occur.
     */
    public void enable(boolean on) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns whether this cache is {@link #enable(boolean) enabled}.
     */
    public boolean isEnabled() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Atomically clears and closes this cache.
     *
     * @throws IllegalStateException if closed
     */
    public void dispose() throws IOException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public void flush() throws IOException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Closes this cache. Attempting to operate on a closed cache either directly (e.g. removing an
     * entry) or indirectly (e.g. sending requests over a client that uses this cache) will likely
     * cause an {@code IllegalStateException} (or perhaps some other exception) to be thrown.
     */
    @Override
    public void close() throws IOException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public String toString() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns an interceptor that serves responses from this cache if applicable.
     */
    Interceptor interceptor(Predicate<String> implicitHeaderPredicate) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    static String toStoreKey(HttpRequest request) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    static String toStoreKey(URI uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Nullable
    private static CacheResponseMetadata tryRecoverMetadata(Viewer viewer) {
        try {
            return CacheResponseMetadata.decode(viewer.metadata());
        } catch (IOException e) {
            try {
                viewer.removeEntry();
            } catch (IOException removeEx) {
                e.addSuppressed(removeEx);
            }
            logger.log(Level.WARNING, "Unrecoverable cache entry", e);
            return null;
        }
    }

    /**
     * Returns a new {@code HttpCache.Builder}.
     */
    public static Builder newBuilder() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private static CacheReadingPublisher.Listener toReadListener(Listener listener, HttpRequest request) {
        return new CacheReadingPublisher.Listener() {

            @Override
            public void onReadSuccess() {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            @Override
            public void onReadFailure(Throwable exception) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        };
    }

    private static CacheWritingPublisher.Listener toWriteListener(Listener listener, HttpRequest request) {
        return new CacheWritingPublisher.Listener() {

            @Override
            public void onWriteSuccess() {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            @Override
            public void onWriteFailure(Throwable exception) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        };
    }

    private final class LocalCacheImpl implements LocalCache {

        private final Executor executor;

        LocalCacheImpl(Executor executor) {
            this.executor = executor;
        }

        @Override
        public CompletableFuture<Optional<CacheResponse>> get(HttpRequest request) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
        private Optional<CacheResponse> readCacheResponse(Optional<Viewer> viewer, HttpRequest request) {
            var cacheResponse = viewer.map(HttpCache::tryRecoverMetadata).filter(metadata -> metadata.matches(request)).map(metadata -> new CacheResponse(metadata.toResponseBuilder().buildTrackedResponse(), // We're sure we have a Viewer here.
            viewer.orElseThrow(), executor, toReadListener(listener, request)));
            if (cacheResponse.isEmpty()) {
                viewer.ifPresent(Viewer::close);
            }
            return cacheResponse;
        }

        @Override
        public CompletableFuture<Boolean> update(CacheResponse cacheResponse) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public CompletableFuture<Optional<NetworkResponse>> put(HttpRequest request, NetworkResponse networkResponse, @Nullable CacheResponse existingCacheResponse) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public CompletableFuture<Boolean> removeAll(List<URI> uris) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    /**
     * A listener to request/response {@literal &} read/write events within the cache.
     */
    public interface Listener {

        /**
         * Called when the cache receives a request.
         */
        default void onRequest(HttpRequest request) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Called when the cache is about to use the network due to a cache miss. The given response
         * represents the inapplicable cache response if one was available.
         */
        default void onNetworkUse(HttpRequest request, @Nullable TrackedResponse<?> cacheResponse) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Called when the cache is ready to serve the response. The given response's {@link
         * CacheAwareResponse#cacheStatus() cache status} can be examined to know how the response was
         * constructed by the cache. This method is called before the response body is read.
         */
        default void onResponse(HttpRequest request, CacheAwareResponse<?> response) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Called when the response body has been successfully read from cache.
         */
        default void onReadSuccess(HttpRequest request) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Called when a failure is encountered while reading the response body from cache.
         */
        default void onReadFailure(HttpRequest request, Throwable exception) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Called when the response has been successfully written to cache.
         */
        default void onWriteSuccess(HttpRequest request) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Called when a failure is encountered while writing the response to cache.
         */
        default void onWriteFailure(HttpRequest request, Throwable exception) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private enum DisabledListener implements Listener {

        INSTANCE
    }

    private static final class StatsRecordingListener implements Listener {

        private final StatsRecorder statsRecorder;

        StatsRecordingListener(StatsRecorder statsRecorder) {
            this.statsRecorder = statsRecorder;
        }

        @Override
        public void onRequest(HttpRequest request) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void onNetworkUse(HttpRequest request, @Nullable TrackedResponse<?> cacheResponse) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void onResponse(HttpRequest request, CacheAwareResponse<?> response) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void onReadSuccess(HttpRequest request) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void onReadFailure(HttpRequest request, Throwable exception) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void onWriteSuccess(HttpRequest request) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void onWriteFailure(HttpRequest request, Throwable exception) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private static final class CompositeListener implements Listener {

        private final List<Listener> listeners;

        CompositeListener(Listener... listeners) {
            this.listeners = List.of(listeners);
        }

        @Override
        public void onRequest(HttpRequest request) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void onNetworkUse(HttpRequest request, @Nullable TrackedResponse<?> cacheResponse) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void onResponse(HttpRequest request, CacheAwareResponse<?> response) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void onReadSuccess(HttpRequest request) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void onReadFailure(HttpRequest request, Throwable exception) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void onWriteSuccess(HttpRequest request) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void onWriteFailure(HttpRequest request, Throwable exception) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    /**
     * Statistics of an {@code HttpCache}.
     */
    public interface Stats {

        /**
         * Returns the number of requests intercepted by the cache.
         */
        long requestCount();

        /**
         * Returns the number of requests resulting in a cache hit, including conditional hits.
         */
        long hitCount();

        /**
         * Returns the number of requests resulting in a cache miss, including conditional misses
         * (unsatisfied revalidation requests).
         */
        long missCount();

        /**
         * Returns the number of times the cache had to use the network.
         */
        long networkUseCount();

        /**
         * Returns the number of times a response was successfully read from cache.
         */
        default long readSuccessCount() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns the number of times a response wasn't read from cache due to a read failure.
         */
        default long readFailureCount() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns the number of times a response was successfully written to cache.
         */
        long writeSuccessCount();

        /**
         * Returns the number of times a response wasn't written to cache due to a write failure.
         */
        long writeFailureCount();

        /**
         * Returns a value between {@code 0.0} and {@code 1.0} representing the ratio between the hit
         * and request counts.
         */
        default double hitRate() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a value between {@code 0.0} and {@code 1.0} representing the ratio between the miss
         * and request counts.
         */
        default double missRate() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private static double rate(long x, long y) {
            return y == 0 || x >= y ? 1.0 : (double) x / y;
        }

        /**
         * Returns a {@code Stats} with zero counters.
         */
        static Stats empty() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    /**
     * Strategy for recoding {@code HttpCache} statistics. Recording methods are given the {@code URI}
     * of the request being intercepted by the cache.
     *
     * <p>A {@code StatsRecorder} must be thread-safe.
     */
    public interface StatsRecorder {

        /**
         * Called when a request is intercepted by the cache.
         */
        void recordRequest(URI uri);

        /**
         * Called when a request results in a cache hit, either directly or after successful
         * revalidation with the server.
         */
        void recordHit(URI uri);

        /**
         * Called when a request results in a cache miss, either due to a missing cache entry or after
         * failed revalidation with the server.
         */
        void recordMiss(URI uri);

        /**
         * Called when the cache is about to use the network.
         */
        void recordNetworkUse(URI uri);

        /**
         * Called when a response is successfully read from cache.
         */
        default void recordReadSuccess(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Called when a failure is encountered while reading a response from cache.
         */
        default void recordReadFailure(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Called when a response is successfully written to cache.
         */
        void recordWriteSuccess(URI uri);

        /**
         * Called when a failure is encountered while writing a response to cache.
         */
        void recordWriteFailure(URI uri);

        /**
         * Returns a {@code Stats} snapshot for the recorded statistics for all {@code URIs}.
         */
        Stats snapshot();

        /**
         * Returns a {@code Stats} snapshot for the recorded statistics of the given {@code URI}.
         */
        Stats snapshot(URI uri);

        /**
         * Creates a {@code StatsRecorder} that atomically increments each count and doesn't record per
         * {@code URI} stats.
         *
         * <p>This is the {@code StatsRecorder} used by default.
         */
        static StatsRecorder createConcurrentRecorder() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Creates a {@code StatsRecorder} that atomically increments each count and records per {@code
         * URI} stats.
         *
         * <p>Independence of per {@code URI} stats is dictated by {@link URI#equals(Object)}. That is,
         * stats of {@code https://example.com/a} and {@code https://example.com/a?x=y} are recorded
         * independently as the {@code URIs} are not equal, although they have the same host and path.
         */
        static StatsRecorder createConcurrentPerUriRecorder() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a disabled {@code StatsRecorder}.
         */
        static StatsRecorder disabled() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private static class ConcurrentStatsRecorder implements StatsRecorder {

        private final LongAdder requestCounter = new LongAdder();

        private final LongAdder hitCounter = new LongAdder();

        private final LongAdder missCounter = new LongAdder();

        private final LongAdder networkUseCounter = new LongAdder();

        private final LongAdder readSuccessCounter = new LongAdder();

        private final LongAdder readFailureCounter = new LongAdder();

        private final LongAdder writeSuccessCounter = new LongAdder();

        private final LongAdder writeFailureCounter = new LongAdder();

        ConcurrentStatsRecorder() {
        }

        @Override
        public void recordRequest(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordHit(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordMiss(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordNetworkUse(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordReadSuccess(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordReadFailure(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordWriteSuccess(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordWriteFailure(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Stats snapshot() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Stats snapshot(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private static final class ConcurrentPerUriStatsRecorder extends ConcurrentStatsRecorder {

        private final ConcurrentMap<URI, StatsRecorder> perUriRecorders = new ConcurrentHashMap<>();

        ConcurrentPerUriStatsRecorder() {
        }

        @Override
        public void recordRequest(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordHit(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordMiss(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordNetworkUse(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordReadSuccess(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordReadFailure(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordWriteSuccess(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordWriteFailure(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Stats snapshot(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private enum DisabledStatsRecorder implements StatsRecorder {

        INSTANCE;

        @Override
        public void recordRequest(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordHit(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordMiss(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordNetworkUse(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordWriteSuccess(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void recordWriteFailure(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Stats snapshot() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Stats snapshot(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private static final class StatsSnapshot implements Stats {

        static final Stats EMPTY = new StatsSnapshot(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L);

        private final long requestCount;

        private final long hitCount;

        private final long missCount;

        private final long networkUseCount;

        private final long readSuccessCount;

        private final long readFailureCounter;

        private final long writeSuccessCount;

        private final long writeFailureCount;

        StatsSnapshot(long requestCount, long hitCount, long missCount, long networkUseCount, long readSuccessCount, long readFailureCounter, long writeSuccessCount, long writeFailureCount) {
            this.requestCount = requestCount;
            this.hitCount = hitCount;
            this.missCount = missCount;
            this.networkUseCount = networkUseCount;
            this.readSuccessCount = readSuccessCount;
            this.readFailureCounter = readFailureCounter;
            this.writeSuccessCount = writeSuccessCount;
            this.writeFailureCount = writeFailureCount;
        }

        @Override
        public long requestCount() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public long hitCount() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public long missCount() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public long networkUseCount() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public long readSuccessCount() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public long readFailureCount() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public long writeSuccessCount() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public long writeFailureCount() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public int hashCode() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public boolean equals(@Nullable Object obj) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public String toString() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    /**
     * A builder of {@code HttpCaches}.
     */
    public static final class Builder {

        @MonotonicNonNull
        InternalStorageExtension storageExtension;

        @MonotonicNonNull
        Executor executor;

        @MonotonicNonNull
        StatsRecorder statsRecorder;

        @MonotonicNonNull
        Listener listener;

        @MonotonicNonNull
        Clock clock;

        boolean synchronizeWrites;

        Builder() {
        }

        /**
         * Specifies that HTTP responses are to be cached on memory with the given size bound.
         */
        @CanIgnoreReturnValue
        public Builder cacheOnMemory(long maxSize) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that HTTP responses are to be persisted on disk, under the given directory, with
         * the given size bound.
         */
        @CanIgnoreReturnValue
        public Builder cacheOnDisk(Path directory, long maxSize) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that HTTP responses are to be persisted on the given storage extension.
         */
        @CanIgnoreReturnValue
        public Builder cacheOn(StorageExtension storageExtension) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets the executor to be used by the cache.
         */
        @CanIgnoreReturnValue
        public Builder executor(Executor executor) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets the cache's {@code StatsRecorder}.
         */
        @CanIgnoreReturnValue
        public Builder statsRecorder(StatsRecorder statsRecorder) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets the cache's {@code Listener}.
         */
        @CanIgnoreReturnValue
        public Builder listener(Listener listener) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets whether response completion waits for corresponding cache writes to complete. If this
         * setting is false, which is the default, cache writes may continue in background even after
         * the corresponding response is completed. Setting this to true makes sure that cache writing
         * is done after the corresponding response is completed.
         *
         * <p>To increase concurrency, this setting should generally be left unset. It is intended to be
         * set to true if predictability is desired, typically in situations like testing.
         */
        @CanIgnoreReturnValue
        public Builder synchronizeWrites(boolean synchronizeWrites) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @CanIgnoreReturnValue
        Builder clock(Clock clock) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private InternalStorageExtension storageExtension() {
            var storeExtension = this.storageExtension;
            requireState(storeExtension != null, "A storage backend must be specified");
            return castNonNull(storeExtension);
        }

        /**
         * Creates a new {@code HttpCache}.
         *
         * @throws java.io.UncheckedIOException if a problem occurs while creating the cache
         */
        public HttpCache build() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
