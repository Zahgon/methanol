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

import static com.github.mizosoft.methanol.internal.Utils.isValidToken;
import static com.github.mizosoft.methanol.internal.Utils.requirePositiveDuration;
import static com.github.mizosoft.methanol.internal.Validate.requireArgument;
import static java.util.Objects.requireNonNull;
import com.github.mizosoft.methanol.BodyAdapter.Hints;
import com.github.mizosoft.methanol.internal.extensions.HeadersBuilder;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.net.URI;
import java.net.http.HttpClient.Version;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * A mutable {@link HttpRequest} that supports {@link TaggableRequest tags}, relative URIs {@code &}
 * setting arbitrary objects as request bodies. This class implements {@link HttpRequest.Builder}
 * for setting request fields. Querying a field before it's been set will return its default value.
 * Invoking {@link #toImmutableRequest()} will return an immutable copy that is independent of this
 * instance.
 *
 * <p>{@code MutableRequest} accepts an arbitrary object as the request body, referred to as the
 * payload. The payload is resolved into a {@code BodyPublisher} only when {@link
 * MutableRequest#bodyPublisher() one is requested}. Resolution is done by this request's {@link
 * #adapterCodec(AdapterCodec) AdapterCodec}. Sending the request through a {@link Methanol} client
 * with an {@code AdapterCodec} sets the request's {@code AdapterCodec} automatically if one is not
 * already present. Note that a request with an {@code AdapterCodec} overrides the client's {@code
 * AdapterCodec} both for encoding the request body and decoding the response body.
 *
 * <p>Additionally, this class allows setting a {@code URI} without a host or a scheme or not
 * setting a {@code URI} at all. This is for the case when the request is used with a {@link
 * Methanol} client that has a base URL, against which this request's URL is resolved.
 *
 * <p>{@code MutableRequest} also adds some convenience when the {@code HttpRequest} is used
 * immediately after creation:
 *
 * <pre>{@code
 * client.send(
 *     MutableRequest
 *         .GET("https://www.google.com/search?q=java")
 *         .header("Accept", "text/html"),
 *     BodyHandlers.ofString());
 * }</pre>
 *
 * It is recommended, however, to use {@link #toImmutableRequest()} if the request is stored
 * somewhere before it's sent in order to prevent accidental mutation, especially when the request
 * is sent asynchronously.
 */
public final class MutableRequest extends TaggableRequest implements TaggableRequest.Builder, HeadersAccumulator<MutableRequest>, MimeAwareRequest {

    private static final URI EMPTY_URI = URI.create("");

    private final Map<TypeRef<?>, Object> tags = new HashMap<>();

    private final HeadersBuilder headersBuilder = new HeadersBuilder();

    private final Hints.Builder hintsBuilder = Hints.newBuilder();

    private String method;

    private URI uri;

    /**
     * This request's body, which is either a {@link BodyPublisher} or an {@link UnresolvedBody}. The
     * latter is lazily resolved into the former on calling {@link #bodyPublisher()}.
     */
    @Nullable
    private Object body;

    @MonotonicNonNull
    private Duration timeout;

    @MonotonicNonNull
    private Version version;

    private boolean expectContinue;

    @Nullable
    private HttpHeaders cachedHeaders;

    /**
     * The {@code AdapterCodec} for resolving this request's payload.
     */
    @MonotonicNonNull
    private AdapterCodec adapterCodec;

    private MutableRequest() {
        method = "GET";
        uri = EMPTY_URI;
    }

    private MutableRequest(MutableRequest other) {
        method = other.method;
        uri = other.uri;
        body = other.body;
        expectContinue = other.expectContinue;
        cachedHeaders = other.cachedHeaders;
        headersBuilder.addAll(other.headersBuilder);
        tags.putAll(other.tags);
        hintsBuilder.putAll(other.hintsBuilder);
        // Unnecessary checks to respect MonotonicNonNull's contract.
        if (other.timeout != null) {
            timeout = other.timeout;
        }
        if (other.version != null) {
            version = other.version;
        }
        if (other.adapterCodec != null) {
            adapterCodec = other.adapterCodec;
        }
    }

    /**
     * Sets this request's {@code URI}. Can be relative or without a host or a scheme.
     *
     * @throws IllegalArgumentException if the uri's syntax is invalid
     */
    @CanIgnoreReturnValue
    public MutableRequest uri(String uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets the {@code Cache-Control} header to the given value.
     */
    @CanIgnoreReturnValue
    public MutableRequest cacheControl(CacheControl cacheControl) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Calls the given consumer against this request.
     */
    @CanIgnoreReturnValue
    public MutableRequest apply(Consumer<? super MutableRequest> consumer) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    Map<TypeRef<?>, Object> tags() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest tag(Object value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public <T> MutableRequest tag(Class<T> type, T value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public <T> MutableRequest tag(TypeRef<T> typeRef, T value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest removeTag(Class<?> type) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest removeTag(TypeRef<?> typeRef) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Modifies this request's {@link Hints} by mutating a {@link Hints.Builder}.
     */
    public MutableRequest hints(Consumer<Hints.Builder> hintsMutator) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Adds the given value to this request's {@link Hints}.
     */
    public <T> MutableRequest hint(Class<T> type, T value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Optional<BodyPublisher> bodyPublisher() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Set's the {@link AdapterCodec} to be used for resolving this request's payload.
     */
    @CanIgnoreReturnValue
    public MutableRequest adapterCodec(AdapterCodec adapterCodec) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns the {@link AdapterCodec} to be used for resolving this request's payload.
     */
    public Optional<AdapterCodec> adapterCodec() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public String method() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Optional<Duration> timeout() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public boolean expectContinue() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * {@inheritDoc}
     *
     * <p>An empty {@code URI} (without a scheme, path or a host) is returned if no {@code URI} was
     * previously set.
     */
    @Override
    public URI uri() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Optional<Version> version() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public HttpHeaders headers() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public Hints hints() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets this request's {@code URI}. Can be relative or without a host or a scheme.
     */
    @Override
    @CanIgnoreReturnValue
    public MutableRequest uri(URI uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest expectContinue(boolean enable) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest version(Version version) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest header(String name, String value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest headers(String... headers) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Adds each of the given {@code HttpHeaders}.
     */
    @Override
    @CanIgnoreReturnValue
    public MutableRequest headers(HttpHeaders headers) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest setHeader(String name, String value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public MutableRequest setHeader(String name, List<String> values) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public MutableRequest setHeaderIfAbsent(String name, String value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public MutableRequest setHeaderIfAbsent(String name, List<String> values) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Removes all headers added so far.
     */
    @Override
    @CanIgnoreReturnValue
    public MutableRequest removeHeaders() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Removes any header associated with the given name.
     */
    @Override
    @CanIgnoreReturnValue
    public MutableRequest removeHeader(String name) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Removes all headers matched by the given predicate.
     */
    @Override
    @CanIgnoreReturnValue
    public MutableRequest removeHeadersIf(BiPredicate<String, String> filter) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest timeout(Duration timeout) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest GET() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    // @Override
    @SuppressWarnings("Since15")
    @CanIgnoreReturnValue
    public MutableRequest HEAD() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest POST(BodyPublisher bodyPublisher) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets the request method to POST and sets the payload to the given value. The media type defines
     * the format used for resolving the payload into a {@code BodyPublisher}.
     */
    @CanIgnoreReturnValue
    public MutableRequest POST(Object payload, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets the request method to POST and sets the payload to the given value with an explicitly
     * specified type. The media type defines the format used for resolving the payload into a {@code
     * BodyPublisher}.
     */
    @CanIgnoreReturnValue
    public <T> MutableRequest POST(T payload, TypeRef<T> typeRef, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest PUT(BodyPublisher bodyPublisher) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets the request method to PUT and sets the payload to the given value. The media type defines
     * the format used for resolving the payload into a {@code BodyPublisher}.
     */
    @CanIgnoreReturnValue
    public MutableRequest PUT(Object payload, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets the request method to PUT and sets the payload to the given value with an explicitly
     * specified type. The media type defines the format used for resolving the payload into a {@code
     * BodyPublisher}.
     */
    @CanIgnoreReturnValue
    public <T> MutableRequest PUT(T payload, TypeRef<T> typeRef, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets the request method to PATCH and sets the body publisher to the given value.
     */
    @CanIgnoreReturnValue
    public MutableRequest PATCH(BodyPublisher bodyPublisher) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets the request method to PATCH and sets the payload to the given value. The media type
     * defines the format used for resolving the payload into a {@code BodyPublisher}.
     */
    @CanIgnoreReturnValue
    public MutableRequest PATCH(Object payload, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets the request method to PATCH and sets the payload to the given value with an explicitly
     * specified type. The media type defines the format used for resolving the payload into a {@code
     * BodyPublisher}.
     */
    @CanIgnoreReturnValue
    public <T> MutableRequest PATCH(T payload, TypeRef<T> typeRef, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest DELETE() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    @CanIgnoreReturnValue
    public MutableRequest method(String method, BodyPublisher bodyPublisher) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets the request method and sets the payload to the given value. The media type defines the
     * format used for resolving this payload into a {@code BodyPublisher}.
     */
    @CanIgnoreReturnValue
    public MutableRequest method(String method, Object payload, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets the request method and sets the payload to the given value with an explicitly specified
     * type. The media type defines the format used for resolving this payload into a {@code
     * BodyPublisher}.
     */
    @CanIgnoreReturnValue
    public <T> MutableRequest method(String method, T payload, TypeRef<T> typeRef, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private <T> MimeBody toMimeBody(T payload, TypeRef<T> typeRef, MediaType mediaType) {
        return payload instanceof BodyPublisher ? MoreBodyPublishers.ofMediaType((BodyPublisher) payload, mediaType) : new UnresolvedBody<>(payload, typeRef, mediaType);
    }

    /**
     * Returns an immutable copy of this request. Prefer using {@link #toImmutableRequest()}.
     */
    @Override
    public TaggableRequest build() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns an immutable copy of this request.
     */
    public TaggableRequest toImmutableRequest() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a copy of this request that is independent of this instance.
     */
    @Override
    public MutableRequest copy() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public String toString() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    // Function belongs to a package-private interface.
    @SuppressWarnings("ClassEscapesDefinedScope")
    @Override
    public Optional<MimeBody> mimeBody() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @CanIgnoreReturnValue
    private MutableRequest setMethod(String method, @Nullable Object body) {
        this.method = requireNonNull(method);
        this.body = body;
        return this;
    }

    private static BodyPublisher resolve(TaggableRequest request, Object body, AdapterCodec adapterCodec) {
        if (body instanceof BodyPublisher) {
            return (BodyPublisher) body;
        } else if (body instanceof UnresolvedBody) {
            return ((UnresolvedBody<?>) body).resolve(request, adapterCodec);
        } else {
            throw new IllegalStateException("Unexpected request body: " + body);
        }
    }

    /**
     * Returns a new {@code MutableRequest} that is a copy of the given request.
     */
    public static MutableRequest copyOf(HttpRequest other) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private static MutableRequest copyOfForeignRequest(HttpRequest other) {
        assert !(other instanceof MutableRequest);
        return new MutableRequest().uri(other.uri()).headers(other.headers()).expectContinue(other.expectContinue()).apply(self -> {
            other.timeout().ifPresent(self::timeout);
            other.version().ifPresent(self::version);
            if (other instanceof TaggableRequest) {
                var taggableOther = (TaggableRequest) other;
                self.tags.putAll(taggableOther.tags());
                self.hintsBuilder.putAll(taggableOther.hints());
            }
            if (other instanceof ImmutableRequest) {
                var immutableOther = (ImmutableRequest) other;
                immutableOther.adapterCodec.ifPresent(self::adapterCodec);
                self.setMethod(immutableOther.method, immutableOther.body.orElse(null));
            } else {
                self.setMethod(other.method(), other.bodyPublisher().orElse(null));
            }
        });
    }

    static Optional<AdapterCodec> adapterCodecOf(HttpRequest request) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest}.
     */
    public static MutableRequest create() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a default GET method.
     */
    public static MutableRequest create(String uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a default GET method.
     */
    public static MutableRequest create(URI uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a GET method.
     */
    public static MutableRequest GET(String uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a GET method.
     */
    public static MutableRequest GET(URI uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a HEAD method.
     */
    public static MutableRequest HEAD(String uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a HEAD method.
     */
    public static MutableRequest HEAD(URI uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a DELETE method.
     */
    public static MutableRequest DELETE(String uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a DELETE method.
     */
    public static MutableRequest DELETE(URI uri) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a POST method.
     */
    public static MutableRequest POST(String uri, BodyPublisher bodyPublisher) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a POST method.
     */
    public static MutableRequest POST(URI uri, BodyPublisher bodyPublisher) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a POST method.
     */
    public static MutableRequest POST(String uri, Object payload, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a POST method.
     */
    public static MutableRequest POST(URI uri, Object payload, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a POST method.
     */
    public static <T> MutableRequest POST(String uri, T payload, TypeRef<T> typeRef, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a POST method.
     */
    public static <T> MutableRequest POST(URI uri, T payload, TypeRef<T> typeRef, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a PUT method.
     */
    public static MutableRequest PUT(String uri, BodyPublisher bodyPublisher) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a PUT method.
     */
    public static MutableRequest PUT(URI uri, BodyPublisher bodyPublisher) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a PUT method.
     */
    public static MutableRequest PUT(String uri, Object payload, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a PUT method.
     */
    public static MutableRequest PUT(URI uri, Object payload, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a PUT method.
     */
    public static <T> MutableRequest PUT(String uri, T payload, TypeRef<T> typeRef, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a PUT method.
     */
    public static <T> MutableRequest PUT(URI uri, T payload, TypeRef<T> typeRef, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a PATCH method.
     */
    public static MutableRequest PATCH(String uri, BodyPublisher bodyPublisher) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a PATCH method.
     */
    public static MutableRequest PATCH(URI uri, BodyPublisher bodyPublisher) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a PATCH method.
     */
    public static MutableRequest PATCH(String uri, Object payload, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a PATCH method.
     */
    public static MutableRequest PATCH(URI uri, Object payload, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a PATCH method.
     */
    public static <T> MutableRequest PATCH(String uri, T payload, TypeRef<T> typeRef, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns a new {@code MutableRequest} with the given URI and a PATCH method.
     */
    public static <T> MutableRequest PATCH(URI uri, T payload, TypeRef<T> typeRef, MediaType mediaType) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private static final class ImmutableRequest extends TaggableRequest implements MimeAwareRequest {

        final String method;

        final URI uri;

        final HttpHeaders headers;

        /**
         * See {@link MutableRequest#body}.
         */
        final Optional<?> body;

        final Optional<Duration> timeout;

        final Optional<Version> version;

        final Optional<AdapterCodec> adapterCodec;

        final boolean expectContinue;

        final Map<TypeRef<?>, Object> tags;

        final Hints hints;

        ImmutableRequest(MutableRequest other) {
            method = other.method;
            uri = other.uri;
            headers = other.headers();
            body = Optional.ofNullable(other.body);
            timeout = Optional.ofNullable(other.timeout);
            version = Optional.ofNullable(other.version);
            adapterCodec = Optional.ofNullable(other.adapterCodec);
            expectContinue = other.expectContinue;
            tags = other.tags();
            hints = other.hints();
        }

        @Override
        Map<TypeRef<?>, Object> tags() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Hints hints() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public String method() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public URI uri() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HttpHeaders headers() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Optional<BodyPublisher> bodyPublisher() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public boolean expectContinue() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Optional<Duration> timeout() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Optional<Version> version() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public String toString() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @SuppressWarnings("unchecked")
        @Override
        public Optional<MimeBody> mimeBody() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private static final class UnresolvedBody<T> implements MimeBody {

        private final T payload;

        private final TypeRef<T> typeRef;

        private final MediaType mediaType;

        @Nullable
        private BodyPublisher resolvedBodyPublisher;

        UnresolvedBody(T payload, TypeRef<T> typeRef, MediaType mediaType) {
            this.typeRef = requireNonNull(typeRef);
            this.payload = requireNonNull(payload);
            this.mediaType = requireNonNull(mediaType);
        }

        BodyPublisher resolve(TaggableRequest request, AdapterCodec adapterCodec) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        void unresolve() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public MediaType mediaType() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
