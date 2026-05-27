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

import static com.github.mizosoft.methanol.internal.Utils.requirePositiveDuration;
import static com.github.mizosoft.methanol.internal.Validate.castNonNull;
import static com.github.mizosoft.methanol.internal.Validate.requireArgument;
import static java.util.Objects.requireNonNull;
import static java.util.Objects.requireNonNullElse;
import com.github.mizosoft.methanol.BodyDecoder.Factory;
import com.github.mizosoft.methanol.Methanol.Interceptor.Chain;
import com.github.mizosoft.methanol.internal.Utils;
import com.github.mizosoft.methanol.internal.adapter.PayloadHandlerExecutor;
import com.github.mizosoft.methanol.internal.cache.RedirectingInterceptor;
import com.github.mizosoft.methanol.internal.concurrent.Delayer;
import com.github.mizosoft.methanol.internal.concurrent.SharedExecutors;
import com.github.mizosoft.methanol.internal.extensions.HeadersBuilder;
import com.github.mizosoft.methanol.internal.extensions.HttpResponsePublisher;
import com.github.mizosoft.methanol.internal.flow.FlowSupport;
import com.github.mizosoft.methanol.internal.function.Unchecked;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import com.google.errorprone.annotations.InlineMe;
import java.io.IOException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.net.Authenticator;
import java.net.CookieHandler;
import java.net.InetAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandler;
import java.net.http.HttpResponse.BodySubscriber;
import java.net.http.HttpResponse.PushPromiseHandler;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.Flow.Publisher;
import java.util.concurrent.Flow.Subscription;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * An {@code HttpClient} with interceptors, request decoration, HTTP caching and reactive
 * extensions.
 *
 * <p>In addition to implementing the {@link HttpClient} API, this class allows to:
 *
 * <ul>
 *   <li>Specify a {@link BaseBuilder#baseUri(URI) base URI}.
 *   <li>Specify a default {@link HttpRequest#timeout() request timeout}.
 *   <li>Specify a read timeout.
 *   <li>Add a set of default HTTP headers for inclusion in requests if absent.
 *   <li>Add an {@link HttpCache HTTP caching} layer.
 *   <li>{@link BaseBuilder#autoAcceptEncoding(boolean) Transparent} response decompression.
 *   <li>Intercept requests and responses going through this client.
 *   <li>Specify an {@link AdapterCodec} to automatically convert to/from request/response bodies.
 *   <li>Get {@code Publisher<HttpResponse<T>>} for asynchronous requests.
 * </ul>
 *
 * <p>A {@code Methanol} client relies on a standard {@code HttpClient} instance for sending
 * requests, referred to as its backend. You can obtain builders for {@code Methanol} using either
 * {@link #newBuilder()} or {@link #newBuilder(HttpClient)}. The latter takes a prebuilt backend,
 * while the former allows configuring a backend to be newly created each time {@link
 * BaseBuilder#build()} is invoked. Note that {@code HttpCaches} are not usable with a prebuilt
 * backend.
 */
@SuppressWarnings("OptionalUsedAsFieldOrParameterType")
public class Methanol extends HttpClient {

    private static final Logger logger = System.getLogger(Methanol.class.getName());

    // Since Java 21.
    @Nullable
    private static final MethodHandle SHUTDOWN;

    // Since Java 21.
    @Nullable
    private static final MethodHandle AWAIT_TERMINATION;

    // Since Java 21.
    @Nullable
    private static final MethodHandle IS_TERMINATED;

    // Since Java 21.
    @Nullable
    private static final MethodHandle SHUTDOWN_NOW;

    // Since Java 21.
    @Nullable
    private static final MethodHandle CLOSE;

    static {
        var lookup = MethodHandles.lookup();
        MethodHandle shutdown;
        try {
            shutdown = lookup.findVirtual(HttpClient.class, "shutdown", MethodType.methodType(void.class));
        } catch (NoSuchMethodException e) {
            shutdown = null;
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        if (shutdown == null) {
            SHUTDOWN = null;
            AWAIT_TERMINATION = null;
            IS_TERMINATED = null;
            SHUTDOWN_NOW = null;
            CLOSE = null;
        } else {
            SHUTDOWN = shutdown;
            try {
                AWAIT_TERMINATION = lookup.findVirtual(HttpClient.class, "awaitTermination", MethodType.methodType(boolean.class, Duration.class));
                IS_TERMINATED = lookup.findVirtual(HttpClient.class, "isTerminated", MethodType.methodType(boolean.class));
                SHUTDOWN_NOW = lookup.findVirtual(HttpClient.class, "shutdownNow", MethodType.methodType(void.class));
                CLOSE = lookup.findVirtual(HttpClient.class, "close", MethodType.methodType(void.class));
            } catch (NoSuchMethodException | IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private final HttpClient backend;

    private final Redirect redirectPolicy;

    private final HttpHeaders defaultHeaders;

    private final Optional<String> userAgent;

    private final Optional<URI> baseUri;

    private final Optional<Duration> headersTimeout;

    private final Optional<Duration> requestTimeout;

    private final Optional<Duration> readTimeout;

    private final Optional<AdapterCodec> adapterCodec;

    private final boolean autoAcceptEncoding;

    private final boolean emitProcessedResponseHeaders;

    private final List<Interceptor> interceptors;

    private final List<Interceptor> backendInterceptors;

    private final List<HttpCache> caches;

    /**
     * The complete list of interceptors invoked throughout the chain.
     */
    private final List<Interceptor> mergedInterceptors;

    private Methanol(BaseBuilder<?> builder) {
        backend = builder.buildBackend();
        redirectPolicy = requireNonNullElse(builder.redirectPolicy, backend.followRedirects());
        defaultHeaders = builder.defaultHeadersBuilder.build();
        userAgent = Optional.ofNullable(builder.userAgent);
        baseUri = Optional.ofNullable(builder.baseUri);
        headersTimeout = Optional.ofNullable(builder.headersTimeout);
        requestTimeout = Optional.ofNullable(builder.requestTimeout);
        readTimeout = Optional.ofNullable(builder.readTimeout);
        adapterCodec = Optional.ofNullable(builder.adapterCodec);
        autoAcceptEncoding = builder.autoAcceptEncoding;
        emitProcessedResponseHeaders = builder.emitProcessedResponseHeaders;
        interceptors = List.copyOf(builder.interceptors);
        backendInterceptors = List.copyOf(builder.backendInterceptors);
        caches = builder.caches;
        var mergedInterceptors = new ArrayList<>(interceptors);
        mergedInterceptors.add(new RewritingInterceptor(baseUri, requestTimeout, adapterCodec, defaultHeaders, autoAcceptEncoding, emitProcessedResponseHeaders));
        headersTimeout.ifPresent(timeout -> mergedInterceptors.add(new HeadersTimeoutInterceptor(timeout, castNonNull(builder.headersTimeoutDelayer))));
        readTimeout.ifPresent(timeout -> mergedInterceptors.add(new ReadTimeoutInterceptor(timeout, castNonNull(builder.readTimeoutDelayer))));
        if (!caches.isEmpty()) {
            mergedInterceptors.add(new RedirectingInterceptor(redirectPolicy, backend.executor().orElseGet(SharedExecutors::executor)));
        }
        caches.forEach(cache -> mergedInterceptors.add(cache.interceptor(implicitHeaderPredicateOf(backend))));
        mergedInterceptors.addAll(backendInterceptors);
        this.mergedInterceptors = Collections.unmodifiableList(mergedInterceptors);
    }

    private static Predicate<String> implicitHeaderPredicateOf(HttpClient client) {
        Predicate<String> predicate = name -> name.equalsIgnoreCase("Host");
        if (client.authenticator().isPresent()) {
            predicate = predicate.or(name -> name.equalsIgnoreCase("Authorization") || name.equalsIgnoreCase("Proxy-Authorization"));
        }
        if (client.cookieHandler().isPresent()) {
            predicate = predicate.or(name -> name.equalsIgnoreCase("Cookie") || name.equalsIgnoreCase("Cookie2"));
        }
        return predicate;
    }

    /**
     * Returns a {@code Publisher} for the {@code HttpResponse<T>} resulting from asynchronously
     * sending the given request.
     */
    public <T> Publisher<HttpResponse<T>> exchange(HttpRequest request, BodyHandler<T> bodyHandler) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a {@code Publisher} for the sequence of {@code HttpResponse<T>} resulting from
     * asynchronously sending the given request along with accepting incoming {@link
     * PushPromiseHandler push promises} using the given {@code Function}. The function accepts an
     * incoming push promise by returning a non-{@code null} {@code BodyHandler<T>} for handling the
     * pushed response body. If a {@code null} handler is returned, the push promise will be rejected.
     *
     * <p>Note that the published sequence has no specific order, and hence the main response is not
     * guaranteed to be the first and may appear anywhere in the sequence.
     */
    public <T> Publisher<HttpResponse<T>> exchange(HttpRequest request, BodyHandler<T> bodyHandler, Function<HttpRequest, @Nullable BodyHandler<T>> pushPromiseMapper) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns the underlying {@code HttpClient} used for sending requests.
     */
    public HttpClient underlyingClient() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns this client's {@code User-Agent}.
     */
    public Optional<String> userAgent() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns this client's base URI.
     */
    public Optional<URI> baseUri() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns the default {@link HttpRequest#timeout() request timeout} used when no timeout is
     * explicitly set on an {@link HttpRequest}.
     */
    public Optional<Duration> requestTimeout() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns the headers timeout.
     */
    public Optional<Duration> headersTimeout() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns the {@link MoreBodySubscribers#withReadTimeout(BodySubscriber, Duration) read timeout}
     * used for every request.
     */
    public Optional<Duration> readTimeout() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns an immutable list of this client's {@link BaseBuilder#interceptor(Interceptor)
     * interceptors}.
     */
    public List<Interceptor> interceptors() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns an immutable list of this client's {@link BaseBuilder#backendInterceptor(Interceptor)
     * backend interceptors}.
     */
    public List<Interceptor> backendInterceptors() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns the list of interceptors invoked after request decoration.
     *
     * @deprecated Use {@link #backendInterceptors()}
     */
    @Deprecated(since = "1.5.0")
    public List<Interceptor> postDecorationInterceptors() {
        return backendInterceptors;
    }

    /**
     * Returns this client's default headers.
     */
    public HttpHeaders defaultHeaders() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns this client's {@link Builder#autoAcceptEncoding auto Accept-Encoding} setting.
     */
    public boolean autoAcceptEncoding() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns this client's {@link HttpCache cache}.
     */
    public Optional<HttpCache> cache() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public List<HttpCache> caches() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public Optional<AdapterCodec> adapterCodec() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Optional<CookieHandler> cookieHandler() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Optional<Duration> connectTimeout() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Redirect followRedirects() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Optional<ProxySelector> proxy() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public SSLContext sslContext() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public SSLParameters sslParameters() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Optional<Authenticator> authenticator() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Version version() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Optional<Executor> executor() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public WebSocket.Builder newWebSocketBuilder() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public <T> HttpResponse<T> send(HttpRequest request, BodyHandler<T> bodyHandler) throws IOException, InterruptedException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, BodyHandler<T> bodyHandler) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, BodyHandler<T> bodyHandler, @Nullable PushPromiseHandler<T> pushPromiseHandler) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * {@link #send(HttpRequest, BodyHandler) Sends} the given request and converts the response body
     * into an object of the given type.
     */
    public <T> HttpResponse<T> send(HttpRequest request, Class<T> type) throws IOException, InterruptedException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * {@link #sendAsync(HttpRequest, BodyHandler) Asynchronously sends} the given request and
     * converts the response body into an object of the given type.
     */
    public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, Class<T> type) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * {@link #send(HttpRequest, BodyHandler) Sends} the given request and converts the response body
     * into an object of the given type.
     */
    public <T> HttpResponse<T> send(HttpRequest request, TypeRef<T> typeRef) throws IOException, InterruptedException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * {@link #sendAsync(HttpRequest, BodyHandler) Asynchronously sends} the given request and
     * converts the response body into an object of the given type.
     */
    public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, TypeRef<T> typeRef) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private <T> BodyHandler<T> handlerOf(HttpRequest request, TypeRef<T> typeRef) {
        var adapterCodec = MutableRequest.adapterCodecOf(request).or(() -> this.adapterCodec);
        var hints = TaggableRequest.hintsOf(request);
        var deferredValueTypeRef = typeRef.isParameterizedType() && typeRef.rawType() == Supplier.class ? typeRef.resolveSupertype(Supplier.class).typeArgumentAt(0).orElseThrow(// A parameterized type must contain a type arg.
        AssertionError::new) : null;
        if ((typeRef.isRawType() && typeRef.rawType() == ResponsePayload.class) || (deferredValueTypeRef != null && deferredValueTypeRef.isRawType() && deferredValueTypeRef.rawType() == ResponsePayload.class)) {
            // Add ResponsePayload-specific hints (see BasicAdapter.Decoder).
            var hintsBuilder = hints.mutate();
            adapterCodec.ifPresent(codec -> hintsBuilder.put(AdapterCodec.class, codec));
            executor().ifPresent(executor -> hintsBuilder.put(PayloadHandlerExecutor.class, new PayloadHandlerExecutor(executor)));
            hints = hintsBuilder.build();
        }
        var effectiveAdapterCodec = adapterCodec.orElseGet(AdapterCodec::installed);
        if (deferredValueTypeRef != null) {
            @SuppressWarnings("unchecked")
            var bodyHandler = (BodyHandler<T>) effectiveAdapterCodec.deferredHandlerOf(deferredValueTypeRef, hints);
            return bodyHandler;
        } else {
            return effectiveAdapterCodec.handlerOf(typeRef, hints);
        }
    }

    @CanIgnoreReturnValue
    private static URI validateUri(URI uri) {
        var scheme = uri.getScheme();
        requireArgument(scheme != null, "URI has no scheme: %s", uri);
        requireArgument(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"), "Unsupported scheme: %s", scheme);
        requireArgument(uri.getHost() != null, "URI has no host: %s", uri);
        return uri;
    }

    private static <T> PushPromiseHandler<T> transformPushPromiseHandler(PushPromiseHandler<T> pushPromiseHandler, UnaryOperator<BodyHandler<T>> bodyHandlerTransformer, UnaryOperator<HttpResponse<T>> responseTransformer) {
        return (initialRequest, pushRequest, acceptor) -> pushPromiseHandler.applyPushPromise(initialRequest, pushRequest, acceptor.compose(bodyHandlerTransformer).andThen(future -> future.thenApply(responseTransformer)));
    }

    /**
     * Returns a new {@link Methanol.Builder}.
     */
    public static Builder newBuilder() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@link Methanol.WithClientBuilder} with a prebuilt backend.
     */
    public static WithClientBuilder newBuilder(HttpClient backend) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Creates a default {@code Methanol} instance.
     */
    public static Methanol create() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private static final class MethanolForJava21AndLater extends Methanol {

        MethanolForJava21AndLater(BaseBuilder<?> builder) {
            super(builder);
        }

        // @Override
        @SuppressWarnings({ "Since15", "UnusedMethod", "EffectivelyPrivate" })
        public void shutdown() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        // @Override
        @SuppressWarnings({ "Since15", "UnusedMethod", "EffectivelyPrivate" })
        public boolean awaitTermination(Duration duration) throws InterruptedException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        // @Override
        @SuppressWarnings({ "Since15", "UnusedMethod", "EffectivelyPrivate" })
        public boolean isTerminated() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        // @Override
        @SuppressWarnings({ "Since15", "UnusedMethod", "EffectivelyPrivate" })
        public void shutdownNow() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        // @Override
        @SuppressWarnings({ "UnusedMethod", "EffectivelyPrivate" })
        public void close() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    /**
     * An object that intercepts requests before being sent and responses before being returned.
     */
    public interface Interceptor {

        /**
         * Intercepts given request and returns the resulting response, usually by forwarding to the
         * given chain.
         */
        <T> HttpResponse<T> intercept(HttpRequest request, Chain<T> chain) throws IOException, InterruptedException;

        /**
         * Intercepts the given request and returns a {@code CompletableFuture} for the resulting
         * response, usually by forwarding to the given chain.
         */
        <T> CompletableFuture<HttpResponse<T>> interceptAsync(HttpRequest request, Chain<T> chain);

        /**
         * Returns an interceptor that forwards the request after applying the given operator.
         */
        static Interceptor create(Function<HttpRequest, HttpRequest> operator) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * An object that gives interceptors the ability to relay requests to sibling interceptors, till
         * eventually being sent by the client's backend.
         *
         * @param <T> the response body type
         */
        interface Chain<T> {

            /**
             * Returns the {@code BodyHandler} this chain uses for handling the response.
             */
            BodyHandler<T> bodyHandler();

            /**
             * Returns the {@code PushPromiseHandler} this chain uses for handling push promises.
             */
            Optional<PushPromiseHandler<T>> pushPromiseHandler();

            /**
             * Returns a new chain that uses the given {@code BodyHandler}.
             */
            Chain<T> withBodyHandler(BodyHandler<T> bodyHandler);

            /**
             * Returns a new chain that uses the given {@code PushPromiseHandler}.
             */
            Chain<T> withPushPromiseHandler(@Nullable PushPromiseHandler<T> pushPromiseHandler);

            /**
             * Returns a new chain that uses given handlers, possibly targeting another response type.
             */
            default <U> Chain<U> with(BodyHandler<U> bodyHandler, @Nullable PushPromiseHandler<U> pushPromiseHandler) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            /**
             * Returns a new chain after applying the given function to this chain's body handler.
             */
            default Chain<T> with(UnaryOperator<BodyHandler<T>> bodyHandlerTransformer) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            /**
             * Returns a new chain after applying the given functions to this chain's body and push
             * promise handlers, and only to the latter if a push promise handler is present.
             */
            default Chain<T> with(UnaryOperator<BodyHandler<T>> bodyHandlerTransformer, UnaryOperator<PushPromiseHandler<T>> pushPromiseHandlerTransformer) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            /**
             * Forwards the request to the next interceptor or to the client's backend if called by the
             * last interceptor.
             */
            HttpResponse<T> forward(HttpRequest request) throws IOException, InterruptedException;

            /**
             * Forwards the request to the next interceptor, or asynchronously to the client's backend if
             * called by the last interceptor.
             */
            CompletableFuture<HttpResponse<T>> forwardAsync(HttpRequest request);
        }
    }

    /**
     * A base {@code Methanol} builder allowing to set the non-standard properties.
     */
    public abstract static class BaseBuilder<B extends BaseBuilder<B>> {

        final HeadersBuilder defaultHeadersBuilder = new HeadersBuilder();

        @MonotonicNonNull
        String userAgent;

        @MonotonicNonNull
        URI baseUri;

        @MonotonicNonNull
        Duration requestTimeout;

        @MonotonicNonNull
        Duration headersTimeout;

        @MonotonicNonNull
        Delayer headersTimeoutDelayer;

        @MonotonicNonNull
        Duration readTimeout;

        @MonotonicNonNull
        Delayer readTimeoutDelayer;

        @MonotonicNonNull
        AdapterCodec adapterCodec;

        boolean autoAcceptEncoding = true;

        boolean emitProcessedResponseHeaders = false;

        final List<Interceptor> interceptors = new ArrayList<>();

        final List<Interceptor> backendInterceptors = new ArrayList<>();

        // These fields are put here for convenience, they're only writable by Builder.
        List<HttpCache> caches = List.of();

        @MonotonicNonNull
        Redirect redirectPolicy;

        BaseBuilder() {
        }

        /**
         * Calls the given consumer against this builder.
         */
        @CanIgnoreReturnValue
        public final B apply(Consumer<? super B> consumer) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets a default {@code User-Agent} header to use when sending requests.
         *
         * @throws IllegalArgumentException if {@code userAgent} is an invalid header value
         */
        @CanIgnoreReturnValue
        public B userAgent(String userAgent) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets the base {@code URI} with which each outgoing requests' {@code URI} is {@link
         * URI#resolve(URI) resolved}.
         */
        @CanIgnoreReturnValue
        public B baseUri(String uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets the base {@code URI} with which each outgoing requests' {@code URI} is {@link
         * URI#resolve(URI) resolved}.
         */
        @CanIgnoreReturnValue
        public B baseUri(URI uri) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Adds the given default header.
         */
        @CanIgnoreReturnValue
        public B defaultHeader(String name, String value) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Adds each of the given default headers.
         */
        @CanIgnoreReturnValue
        public B defaultHeaders(String... headers) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Configures the default headers as specified by the given consumer.
         */
        @CanIgnoreReturnValue
        public B defaultHeaders(Consumer<HeadersAccumulator<?>> configurator) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets a default {@link HttpRequest.Builder#timeout() request timeout} to use on every request
         * when no timeout is explicitly set on an {@link HttpRequest.Builder}.
         */
        @CanIgnoreReturnValue
        public B requestTimeout(Duration requestTimeout) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets a timeout that will raise an {@link HttpHeadersTimeoutException} if all response headers
         * aren't received within the timeout. Timeout events are scheduled using a system-wide {@code
         * ScheduledExecutorService}.
         */
        @CanIgnoreReturnValue
        public B headersTimeout(Duration headersTimeout) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Same as {@link #headersTimeout(Duration)} but specifies a {@code ScheduledExecutorService} to
         * use for scheduling timeout events.
         */
        @CanIgnoreReturnValue
        public B headersTimeout(Duration headersTimeout, ScheduledExecutorService scheduler) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @CanIgnoreReturnValue
        B headersTimeout(Duration headersTimeout, Delayer delayer) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets a {@link MoreBodySubscribers#withReadTimeout(BodySubscriber, Duration) read timeout}
         * that is applied to every request. Timeout events are scheduled using a system-wide {@code
         * ScheduledExecutorService}.
         */
        @CanIgnoreReturnValue
        public B readTimeout(Duration readTimeout) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets a default {@link MoreBodySubscribers#withReadTimeout(BodySubscriber, Duration,
         * ScheduledExecutorService) readtimeout} that is applied to very request, using the given
         * {@code ScheduledExecutorService} for scheduling timeout events.
         */
        @CanIgnoreReturnValue
        public B readTimeout(Duration readTimeout, ScheduledExecutorService scheduler) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @CanIgnoreReturnValue
        private B readTimeout(Duration readTimeout, Delayer delayer) {
            this.readTimeout = requirePositiveDuration(readTimeout);
            this.readTimeoutDelayer = requireNonNull(delayer);
            return self();
        }

        /**
         * Specifies the {@code AdapterCodec} with which request and response payloads are mapped.
         */
        @CanIgnoreReturnValue
        public B adapterCodec(AdapterCodec adapterCodec) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * If enabled, each request will have an {@code Accept-Encoding} header appended, the value of
         * which is the set of {@link Factory#installedBindings() supported encodings}. Additionally,
         * each received response will be transparently decompressed by wrapping its {@code BodyHandler}
         * with {@link MoreBodyHandlers#decoding(BodyHandler)}.
         *
         * <p>This value is {@code true} by default.
         */
        @CanIgnoreReturnValue
        public B autoAcceptEncoding(boolean autoAcceptEncoding) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * If enabled, response headers being processed by any {@link Interceptor} will still be emitted in
         * the response with its original name prefixed by {@code X-Methanol-Processed-}.
         * This affects for example the {@code Content-Encoding} and {@code Content-Length} headers in case the
         * response was already decompressed.
         *
         * <p>This value is {@code false} by default.
         * @since 1.10.0
         */
        @CanIgnoreReturnValue
        public B emitProcessedResponseHeaders(boolean emitProcessedResponseHeaders) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Adds an interceptor that is invoked right after the client receives a request. The
         * interceptor receives the request before it is decorated (its {@code URI} resolved with the
         * base {@code URI}, default headers added, etc...) or handled by an {@link HttpCache}.
         */
        @CanIgnoreReturnValue
        public B interceptor(Interceptor interceptor) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Adds an interceptor that is invoked right before the request is forwarded to the client's
         * backend. The interceptor receives the request after it is handled by all {@link
         * #interceptor(Interceptor) client interceptors}, is decorated (its {@code URI} resolved with
         * the base {@code URI}, default headers added, etc...) and finally handled by an {@link
         * HttpCache}. This implies that backend interceptors aren't called if network isn't used,
         * normally due to the presence of an {@code HttpCache} that is capable of serving a stored
         * response.
         */
        @CanIgnoreReturnValue
        public B backendInterceptor(Interceptor interceptor) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * @deprecated Use {@link #backendInterceptor(Interceptor)}
         */
        @CanIgnoreReturnValue
        @Deprecated(since = "1.5.0")
        @InlineMe(replacement = "this.backendInterceptor(interceptor)")
        public final B postDecorationInterceptor(Interceptor interceptor) {
            return backendInterceptor(interceptor);
        }

        /**
         * Creates a new {@code Methanol} instance.
         */
        public Methanol build() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        abstract B self();

        abstract HttpClient buildBackend();
    }

    /**
     * A builder for {@code Methanol} instances with a pre-specified backend {@code HttpClient}.
     */
    public static final class WithClientBuilder extends BaseBuilder<WithClientBuilder> {

        private final HttpClient backend;

        WithClientBuilder(HttpClient backend) {
            this.backend = requireNonNull(backend);
        }

        @Override
        WithClientBuilder self() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        HttpClient buildBackend() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    /**
     * A builder of {@code Methanol} instances.
     */
    public static class Builder extends BaseBuilder<Builder> implements HttpClient.Builder {

        // Since Java 19.
        @Nullable
        private static final MethodHandle LOCAL_ADDRESS;

        static {
            MethodHandle localAddress;
            try {
                localAddress = MethodHandles.lookup().findVirtual(HttpClient.Builder.class, "localAddress", MethodType.methodType(HttpClient.Builder.class, InetAddress.class));
            } catch (NoSuchMethodException e) {
                localAddress = null;
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
            LOCAL_ADDRESS = localAddress;
        }

        final HttpClient.Builder backendBuilder = HttpClient.newBuilder();

        private Builder() {
        }

        /**
         * Sets the {@link HttpCache} to be used by the client.
         */
        @CanIgnoreReturnValue
        public Builder cache(HttpCache cache) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets a chain of caches to be called one after another, in the order specified by the given
         * list. Each cache forwards to the other till a suitable response is found or the request is
         * sent to network. Although not enforced, it is highly recommended for the caches to be sorted
         * in the order of decreasing locality.
         */
        @CanIgnoreReturnValue
        public Builder cacheChain(List<HttpCache> caches) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @CanIgnoreReturnValue
        public Builder cookieHandler(CookieHandler cookieHandler) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @CanIgnoreReturnValue
        public Builder connectTimeout(Duration duration) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @CanIgnoreReturnValue
        public Builder sslContext(SSLContext sslContext) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @CanIgnoreReturnValue
        public Builder sslParameters(SSLParameters sslParameters) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @CanIgnoreReturnValue
        public Builder executor(Executor executor) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @CanIgnoreReturnValue
        public Builder followRedirects(Redirect policy) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @CanIgnoreReturnValue
        public Builder version(Version version) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @CanIgnoreReturnValue
        public Builder priority(int priority) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @CanIgnoreReturnValue
        public Builder proxy(ProxySelector proxySelector) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        @CanIgnoreReturnValue
        public Builder authenticator(Authenticator authenticator) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        Builder self() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        HttpClient buildBackend() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        static Builder create() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private static final class BuilderForJava19AndLater extends Builder {

            BuilderForJava19AndLater() {
            }

            // Note that the return type MUST be exactly the same as the overridden method's return type
            // (in HttpClient.Builder). This is because we compile under Java 11 (or later with a
            // --release 11 flag). When the override is covariant, the JVM will call the super interface
            // method and not this one, because the exact return type is part of the method signature, and
            // the compiler doesn't generate a synthetic method with the overridden function's signature
            // because it didn't exist while compiling.
            // @Override
            @SuppressWarnings({ "Since15", "UnusedMethod", "EffectivelyPrivate" })
            public HttpClient.Builder localAddress(InetAddress localAddr) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }
    }

    private static final class InterceptorChain<T> implements Interceptor.Chain<T> {

        private final HttpClient backend;

        private final BodyHandler<T> bodyHandler;

        @Nullable
        private final PushPromiseHandler<T> pushPromiseHandler;

        private final List<Interceptor> interceptors;

        private final int currentInterceptorIndex;

        InterceptorChain(HttpClient backend, BodyHandler<T> bodyHandler, @Nullable PushPromiseHandler<T> pushPromiseHandler, List<Interceptor> interceptors) {
            this(backend, bodyHandler, pushPromiseHandler, interceptors, 0);
        }

        private InterceptorChain(HttpClient backend, BodyHandler<T> bodyHandler, @Nullable PushPromiseHandler<T> pushPromiseHandler, List<Interceptor> interceptors, int currentInterceptorIndex) {
            this.backend = requireNonNull(backend);
            this.bodyHandler = requireNonNull(bodyHandler);
            this.pushPromiseHandler = pushPromiseHandler;
            this.interceptors = requireNonNull(interceptors);
            this.currentInterceptorIndex = currentInterceptorIndex;
        }

        @Override
        public BodyHandler<T> bodyHandler() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Optional<PushPromiseHandler<T>> pushPromiseHandler() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Interceptor.Chain<T> withBodyHandler(BodyHandler<T> bodyHandler) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Interceptor.Chain<T> withPushPromiseHandler(@Nullable PushPromiseHandler<T> pushPromiseHandler) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public <U> Chain<U> with(BodyHandler<U> bodyHandler, @Nullable PushPromiseHandler<U> pushPromiseHandler) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HttpResponse<T> forward(HttpRequest request) throws IOException, InterruptedException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public CompletableFuture<HttpResponse<T>> forwardAsync(HttpRequest request) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private InterceptorChain<T> nextInterceptorChain() {
            return new InterceptorChain<>(backend, bodyHandler, pushPromiseHandler, interceptors, currentInterceptorIndex + 1);
        }
    }

    /**
     * An interceptor that rewrites requests and responses as configured.
     */
    private static final class RewritingInterceptor implements Interceptor {

        private final Optional<URI> baseUri;

        private final Optional<Duration> requestTimeout;

        private final Optional<AdapterCodec> adapterCodec;

        private final HttpHeaders defaultHeaders;

        private final boolean autoAcceptEncoding;

        private final boolean emitProcessedResponseHeaders;

        RewritingInterceptor(Optional<URI> baseUri, Optional<Duration> requestTimeout, Optional<AdapterCodec> adapterCodec, HttpHeaders defaultHeaders, boolean autoAcceptEncoding, boolean emitProcessedResponseHeaders) {
            this.baseUri = baseUri;
            this.requestTimeout = requestTimeout;
            this.adapterCodec = adapterCodec;
            this.defaultHeaders = defaultHeaders;
            this.autoAcceptEncoding = autoAcceptEncoding;
            this.emitProcessedResponseHeaders = emitProcessedResponseHeaders;
        }

        @Override
        public <T> HttpResponse<T> intercept(HttpRequest request, Chain<T> chain) throws IOException, InterruptedException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public <T> CompletableFuture<HttpResponse<T>> interceptAsync(HttpRequest request, Chain<T> chain) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private boolean autoAcceptEncoding(HttpRequest request) {
            return autoAcceptEncoding && !request.method().equalsIgnoreCase("HEAD");
        }

        private HttpRequest rewriteRequest(HttpRequest request) {
            var rewrittenRequest = MutableRequest.copyOf(request);
            if (rewrittenRequest.adapterCodec().isEmpty()) {
                adapterCodec.ifPresent(rewrittenRequest::adapterCodec);
            }
            baseUri.map(baseUri -> baseUri.resolve(request.uri())).ifPresent(rewrittenRequest::uri);
            validateUri(rewrittenRequest.uri());
            var originalHeadersMap = request.headers().map();
            var defaultHeadersMap = defaultHeaders.map();
            defaultHeadersMap.forEach((name, values) -> {
                if (!originalHeadersMap.containsKey(name)) {
                    values.forEach(value -> rewrittenRequest.header(name, value));
                }
            });
            if (autoAcceptEncoding && !originalHeadersMap.containsKey("Accept-Encoding") && !defaultHeadersMap.containsKey("Accept-Encoding")) {
                var supportedEncodings = BodyDecoder.Factory.installedBindings().keySet();
                if (!supportedEncodings.isEmpty()) {
                    rewrittenRequest.header("Accept-Encoding", String.join(", ", supportedEncodings));
                }
            }
            // Overwrite Content-Type if the request body has a MediaType.
            rewrittenRequest.mimeBody().map(MimeBody::mediaType).ifPresent(mediaType -> rewrittenRequest.setHeader("Content-Type", mediaType.toString()));
            if (request.timeout().isEmpty()) {
                requestTimeout.ifPresent(rewrittenRequest::timeout);
            }
            return rewrittenRequest.toImmutableRequest();
        }

        private static <T> Chain<T> decoding(Chain<T> chain, boolean emitProcessedResponseHeaders) {
            return chain.with(MoreBodyHandlers::decoding, pushPromiseHandler -> transformPushPromiseHandler(pushPromiseHandler, MoreBodyHandlers::decoding, r -> removeOrMapContentEncoding(r, emitProcessedResponseHeaders)));
        }

        private static <T> HttpResponse<T> removeOrMapContentEncoding(HttpResponse<T> response, boolean emitProcessedResponseHeaders) {
            // Don't strip if the response wasn't compressed.
            if (response.headers().map().containsKey("Content-Encoding")) {
                var responseBuilder = ResponseBuilder.from(response);
                if (emitProcessedResponseHeaders) {
                    responseBuilder.renameHeader("Content-Encoding", "X-Methanol-Processed-Content-Encoding").renameHeader("Content-Length", "X-Methanol-Processed-Content-Length");
                } else {
                    responseBuilder.removeHeader("Content-Encoding").removeHeader("Content-Length");
                }
                return responseBuilder.build();
            } else {
                return response;
            }
        }
    }

    private static final class HeadersTimeoutInterceptor implements Interceptor {

        private final Duration headersTimeout;

        private final Delayer delayer;

        HeadersTimeoutInterceptor(Duration headersTimeout, Delayer delayer) {
            this.headersTimeout = headersTimeout;
            this.delayer = delayer;
        }

        @Override
        public <T> HttpResponse<T> intercept(HttpRequest request, Chain<T> chain) throws IOException, InterruptedException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public <T> CompletableFuture<HttpResponse<T>> interceptAsync(HttpRequest request, Chain<T> chain) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private <T> Chain<T> withHeadersTimeout(Chain<T> chain, TimeoutTrigger timeoutTrigger) {
            // TODO handle push promises
            return chain.with(bodyHandler -> responseInfo -> timeoutTrigger.cancel() ? bodyHandler.apply(responseInfo) : new TimedOutSubscriber<>());
        }

        private static final class TimeoutTrigger {

            private final CompletableFuture<Void> onTimeout = new CompletableFuture<>();

            TimeoutTrigger() {
            }

            void trigger() {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            @SuppressWarnings("FutureReturnValueIgnored")
            void onTimeout(Runnable action) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            @SuppressWarnings("FutureReturnValueIgnored")
            void onCancellation(Runnable action) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            boolean cancel() {
                throw new UnsupportedOperationException("STUB: not implemented");
            }
        }

        private static final class TimedOutSubscriber<T> implements BodySubscriber<T> {

            TimedOutSubscriber() {
            }

            @Override
            public CompletionStage<T> getBody() {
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
        }
    }

    /**
     * Applies {@link MoreBodyHandlers#withReadTimeout read timeouts} to responses and push promises.
     */
    private static final class ReadTimeoutInterceptor implements Interceptor {

        private final Duration readTimeout;

        private final Delayer delayer;

        ReadTimeoutInterceptor(Duration readTimeout, Delayer delayer) {
            this.readTimeout = readTimeout;
            this.delayer = delayer;
        }

        @Override
        public <T> HttpResponse<T> intercept(HttpRequest request, Chain<T> chain) throws IOException, InterruptedException {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public <T> CompletableFuture<HttpResponse<T>> interceptAsync(HttpRequest request, Chain<T> chain) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private <T> Chain<T> withReadTimeout(Chain<T> chain) {
            return chain.with(bodyHandler -> MoreBodyHandlers.withReadTimeout(bodyHandler, readTimeout, delayer), pushPromiseHandler -> transformPushPromiseHandler(pushPromiseHandler, bodyHandler -> MoreBodyHandlers.withReadTimeout(bodyHandler, readTimeout, delayer), UnaryOperator.identity()));
        }
    }
}
