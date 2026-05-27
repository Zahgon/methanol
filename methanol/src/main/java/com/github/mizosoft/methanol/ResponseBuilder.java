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
package com.github.mizosoft.methanol;

import static com.github.mizosoft.methanol.internal.Validate.castNonNull;
import static com.github.mizosoft.methanol.internal.Validate.requireArgument;
import static com.github.mizosoft.methanol.internal.Validate.requireState;
import static java.util.Objects.requireNonNull;
import com.github.mizosoft.methanol.CacheAwareResponse.CacheStatus;
import com.github.mizosoft.methanol.internal.extensions.HeadersBuilder;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpClient.Version;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.net.ssl.SSLSession;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * A builder of {@link HttpResponse} instances.
 */
public final class ResponseBuilder<T> implements HeadersAccumulator<ResponseBuilder<T>> {

    private final HeadersBuilder headersBuilder = new HeadersBuilder();

    private int statusCode = HttpURLConnection.HTTP_OK;

    @MonotonicNonNull
    private URI uri;

    @MonotonicNonNull
    private Version version;

    @MonotonicNonNull
    private HttpRequest request;

    @MonotonicNonNull
    private Instant timeRequestSent;

    @MonotonicNonNull
    private Instant timeResponseReceived;

    @Nullable
    private Object body;

    @Nullable
    private SSLSession sslSession;

    @Nullable
    private HttpResponse<T> previousResponse;

    @Nullable
    private TrackedResponse<?> networkResponse;

    @Nullable
    private TrackedResponse<?> cacheResponse;

    @MonotonicNonNull
    private CacheStatus cacheStatus;

    private ResponseBuilder() {
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> apply(Consumer<? super ResponseBuilder<T>> mutator) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> statusCode(int statusCode) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> uri(URI uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> uri(String uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> version(Version version) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public ResponseBuilder<T> header(String name, String value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public ResponseBuilder<T> headers(String... headers) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public ResponseBuilder<T> headers(HttpHeaders headers) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public ResponseBuilder<T> setHeader(String name, String value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public ResponseBuilder<T> setHeader(String name, List<String> values) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public ResponseBuilder<T> setHeaderIfAbsent(String name, String value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public ResponseBuilder<T> setHeaderIfAbsent(String name, List<String> values) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public ResponseBuilder<T> removeHeaders() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public ResponseBuilder<T> removeHeader(String name) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public ResponseBuilder<T> removeHeadersIf(BiPredicate<String, String> filter) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> renameHeader(String name, String newName) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> request(HttpRequest request) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> timeRequestSent(Instant timeRequestSent) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> timeResponseReceived(Instant timeResponseReceived) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    @SuppressWarnings("unchecked")
    public <U> ResponseBuilder<U> body(@Nullable U body) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> dropBody() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> sslSession(@Nullable SSLSession sslSession) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> previousResponse(@Nullable HttpResponse<T> previousResponse) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> networkResponse(@Nullable TrackedResponse<?> networkResponse) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> cacheResponse(@Nullable TrackedResponse<?> cacheResponse) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    public ResponseBuilder<T> cacheStatus(CacheStatus cacheStatus) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @SuppressWarnings("unchecked")
    public HttpResponse<T> build() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @SuppressWarnings("unchecked")
    public TrackedResponse<T> buildTrackedResponse() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @SuppressWarnings("unchecked")
    public CacheAwareResponse<T> buildCacheAwareResponse() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    private ResponseBuilder<T> headers(HttpHeaders headers, boolean bypassHeaderValidation) {
        if (bypassHeaderValidation) {
            headersBuilder.addAllLenient(headers);
        } else {
            headersBuilder.addAll(headers);
        }
        return this;
    }

    /**
     * Returns a new {@code ResponseBuilder}.
     */
    public static <T> ResponseBuilder<T> create() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code ResponseBuilder} that copies the given response's state.
     */
    public static <T> ResponseBuilder<T> from(HttpResponse<T> response) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private static boolean isTrusted(HttpResponse<?> response) {
        return response instanceof HttpResponseImpl || "java.net.http".equals(response.getClass().getModule().getName());
    }

    @NonNull
    private static <T> T ensureSet(@Nullable T property, String name) {
        requireState(property != null, "%s is required", name);
        return castNonNull(property);
    }

    @NonNull
    private static <T> T ensureSetOrElseGet(@Nullable T property, Supplier<T> fallback, String name) {
        return ensureSet(property != null ? property : fallback.get(), name);
    }

    private static class HttpResponseImpl<T> implements HttpResponse<T> {

        private final int statusCode;

        private final URI uri;

        private final Version version;

        private final HttpHeaders headers;

        private final HttpRequest request;

        @Nullable
        private final T body;

        @Nullable
        private final SSLSession sslSession;

        @Nullable
        private final HttpResponse<T> previousResponse;

        HttpResponseImpl(int statusCode, URI uri, Version version, HttpHeaders headers, HttpRequest request, @Nullable T body, @Nullable SSLSession sslSession, @Nullable HttpResponse<T> previousResponse) {
            this.statusCode = statusCode;
            this.uri = uri;
            this.version = version;
            this.headers = headers;
            this.request = request;
            this.body = body;
            this.sslSession = sslSession;
            this.previousResponse = previousResponse;
        }

        @Override
        public int statusCode() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HttpRequest request() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Optional<HttpResponse<T>> previousResponse() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HttpHeaders headers() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @SuppressWarnings("NullAway")
        public T body() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Optional<SSLSession> sslSession() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public URI uri() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Version version() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public String toString() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private static class TrackedResponseImpl<T> extends HttpResponseImpl<T> implements TrackedResponse<T> {

        private final Instant timeRequestSent;

        private final Instant timeResponseReceived;

        TrackedResponseImpl(int statusCode, URI uri, Version version, HttpHeaders headers, HttpRequest request, @Nullable T body, @Nullable SSLSession sslSession, @Nullable HttpResponse<T> previousResponse, Instant timeRequestSent, Instant timeResponseReceived) {
            super(statusCode, uri, version, headers, request, body, sslSession, previousResponse);
            this.timeRequestSent = timeRequestSent;
            this.timeResponseReceived = timeResponseReceived;
        }

        @Override
        public Instant timeRequestSent() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Instant timeResponseReceived() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private static final class CacheAwareResponseImpl<T> extends TrackedResponseImpl<T> implements CacheAwareResponse<T> {

        @Nullable
        private final TrackedResponse<?> networkResponse;

        @Nullable
        private final TrackedResponse<?> cacheResponse;

        private final CacheStatus cacheStatus;

        CacheAwareResponseImpl(int statusCode, URI uri, Version version, HttpHeaders headers, HttpRequest request, @Nullable T body, @Nullable SSLSession sslSession, @Nullable HttpResponse<T> previousResponse, Instant timeRequestSent, Instant timeResponseReceived, @Nullable TrackedResponse<?> networkResponse, @Nullable TrackedResponse<?> cacheResponse, CacheStatus cacheStatus) {
            super(statusCode, uri, version, headers, request, body, sslSession, previousResponse, timeRequestSent, timeResponseReceived);
            this.networkResponse = networkResponse;
            this.cacheResponse = cacheResponse;
            this.cacheStatus = cacheStatus;
        }

        @Override
        public Optional<TrackedResponse<?>> networkResponse() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Optional<TrackedResponse<?>> cacheResponse() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public CacheStatus cacheStatus() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
