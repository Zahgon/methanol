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
import static java.util.Objects.requireNonNull;
import com.github.mizosoft.methanol.internal.Utils;
import com.github.mizosoft.methanol.internal.adapter.BasicAdapter;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpResponse.BodySubscriber;
import java.net.http.HttpResponse.ResponseInfo;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * An object that converts objects to or from request or response bodies respectively, using a
 * defined format. The two specialized subtypes are {@link Encoder} and {@link Decoder}.
 *
 * <p>A {@code BodyAdapter} communicates the format it uses and the set of types it supports through
 * {@link #isCompatibleWith(MediaType)} and {@link #supportsType(TypeRef)} respectively. For
 * example, a {@code BodyAdapter} that uses JSON is compatible with any {@code application/json}
 * media type, and supports any object type supported by the underlying serializer/deserializer.
 */
public interface BodyAdapter {

    /**
     * Returns {@code true} if the format this adapter uses is {@link
     * MediaType#isCompatibleWith(MediaType) compatible} with the given media type.
     */
    boolean isCompatibleWith(MediaType mediaType);

    /**
     * Returns {@code true} if this adapter supports the given type.
     */
    boolean supportsType(TypeRef<?> typeRef);

    /**
     * A {@link BodyAdapter} that encodes objects into request bodies.
     */
    interface Encoder extends BodyAdapter {

        /**
         * Returns a {@link BodyPublisher} that encodes the given object into a request body using the
         * format specified by the given media type. If the given media type is {@code null}, the
         * encoder uses its default format parameters (e.g., charset).
         *
         * @throws UnsupportedOperationException if the given object's runtime type or the given media
         *     type is not supported
         */
        BodyPublisher toBody(Object value, @Nullable MediaType mediaType);

        /**
         * Returns a {@link BodyPublisher} that encodes the given object into a request body based on
         * the given {@link TypeRef}, using the given hints {@link Hints} for encoder-specific
         * customization.
         *
         * @implSpec The default implementation is equivalent to {@code return toBody(value,
         *     hints.mediaTypeOrAny())}. This doesn't take the given {@code TypeRef} into account.
         *     Implementations can override this method to encode the given object based on the type
         *     advertised by the caller, or customize encoding based on the given hints. The former can
         *     be different from the runtime type in case of generics and/or canonical polymorphic types
         *     that have arbitrary runtime implementations (e.g., {@code List<T>}).
         * @throws UnsupportedOperationException if any of the given type or hints' media type is not
         *     supported
         * @throws IllegalArgumentException if the given object is not an instance of the given type
         */
        default <T> BodyPublisher toBody(T value, TypeRef<T> typeRef, Hints hints) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns an immutable list containing the installed encoders.
         */
        static List<Encoder> installed() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a registered encoder that supports the given object type and media type, if any. If
         * the given media type is {@code null}, any encoder supporting the given object type is
         * returned.
         */
        static Optional<Encoder> getEncoder(TypeRef<?> typeRef, @Nullable MediaType mediaType) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns the basic encoder. The basic encoder is compatible with any media type, and supports
         * encoding any subtype of:
         *
         * <ul>
         *   <li>{@code CharSequence} (encoded using {@code MediaType}'s charset or UTF-8 if absent)
         *   <li>{@code InputStream}
         *   <li>{@code byte[]}
         *   <li>{@code ByteBuffer}
         *   <li>{@code Path} (represents a file from which the request content is sent)
         *   <li>{@code Supplier<? extends InputStream>}
         *   <li>{@code Iterable<byte[]>}
         * </ul>
         */
        static Encoder basic() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    /**
     * A {@link BodyAdapter} that decodes response bodies into objects.
     */
    interface Decoder extends BodyAdapter {

        /**
         * Returns a {@link BodySubscriber} that decodes the response body into an object of the given
         * type using the format specified by the given media type. If the given media type is {@code
         * null}, the decoder's default format parameters (e.g., charset) are used.
         *
         * @throws UnsupportedOperationException if any of the given type or media type is not supported
         */
        <T> BodySubscriber<T> toObject(TypeRef<T> typeRef, @Nullable MediaType mediaType);

        /**
         * Returns a {@link BodySubscriber} that decodes the response body into an object of the given
         * type using the given {@link Hints}.
         *
         * @implSpec The default implementation is equivalent to {@code return toObject(typeRef,
         *     hints.mediaTypeOrAny())}. Implementations can override this method to customize decoding
         *     based on the given hints.
         * @throws UnsupportedOperationException if any of the given type or hint's media type is not
         *     supported
         */
        default <T> BodySubscriber<T> toObject(TypeRef<T> typeRef, Hints hints) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a completed {@link BodySubscriber} that lazily decodes the response body into an
         * object of the given type using the format specified by the given media type. If {@code
         * mediaType} is {@code null}, the decoder uses its default format parameters (e.g., charset).
         *
         * @implSpec The default implementation returns a subscriber completed with a supplier that
         *     blocks, uninterruptedly, on the subscriber returned by {@link #toObject(TypeRef,
         *     MediaType)}. Any exception raised while blocking is rethrown from the supplier as a
         *     {@link CompletionException}. Decoders that support reading from a blocking source should
         *     override this method to defer reading from such a source until the supplier is called.
         * @throws UnsupportedOperationException if any of the given type or media type is not supported
         */
        default <T> BodySubscriber<Supplier<T>> toDeferredObject(TypeRef<T> typeRef, @Nullable MediaType mediaType) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a completed {@link BodySubscriber} that lazily decodes the response body into an
         * object of the given type using the given {@link Hints}.
         *
         * @implSpec The default implementation is equivalent to {@code return toDeferredObject(typeRef,
         *     hints.mediaTypeOrAny())}. Implementations may override this method to customize decoding
         *     based on the given hints
         * @throws UnsupportedOperationException if any of the given type or media type is not supported
         */
        default <T> BodySubscriber<Supplier<T>> toDeferredObject(TypeRef<T> typeRef, Hints hints) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns an immutable list containing the installed decoders.
         */
        static List<Decoder> installed() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a registered decoder that supports the given object type and media type, if any. If
         * the given media type is {@code null}, any decoder supporting the given object type is
         * returned.
         */
        static Optional<Decoder> getDecoder(TypeRef<?> typeRef, @Nullable MediaType mediaType) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns the basic decoder. The basic decoder is compatible with any media type, and supports
         * decoding:
         *
         * <ul>
         *   <li>{@code String} (decoded using {@code MediaType}'s charset or UTF-8 if absent)
         *   <li>{@code InputStream}
         *   <li>{@code Reader} (decoded using {@code MediaType}'s charset or UTF-8 if absent)
         *   <li>{@code byte[]}
         *   <li>{@code ByteBuffer}
         *   <li>{@code Stream<String>} (response body lines; {@code MediaType}'s charset or UTF-8 if
         *       absent)
         *   <li>{@link ResponsePayload} (here the decoder expects to receive the {@link ResponseInfo}
         *       hint, and an {@link AdapterCodec} hint that will be used to convert the payload into
         *       the desired type; this is done automatically when sending the request through {@link
         *       Methanol})
         *   <li>{@code Publisher<List<ByteBuffer>>} (a replaying publisher for the response body)
         *   <li>{@code Void} (discards the response body)
         * </ul>
         */
        static Decoder basic() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    /**
     * A collection of hints that provide additional context to customize an adapter's
     * encoding/decoding behavior. Typically, an adapter receives a {@code Hints} object that contains
     * the {@link MediaType} of the intended format as advertised by the request or response.
     * Additionally, an encoder receives a {@code Hints} objects containing the {@link #request()},
     * and a decoder receives one that contains the {@link #responseInfo()}. Some hints are optional,
     * and adapters substitute with default values in the absence thereof (for instance, a JSON
     * adapter may use UTF-8 in the absence of a {@code MediaType} containing a charset parameter). If
     * a hint is required by the adapter, it throws an {@code UnsupportedOperationException} in the
     * absence of such.
     */
    interface Hints {

        /**
         * Returns an immutable map of all hints.
         */
        Map<Class<?>, Object> toMap();

        /**
         * Returns the {@code MediaType} hint.
         */
        default Optional<MediaType> mediaType() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns either the {@code MediaType} hint or {@link MediaType#ANY} if absent.
         */
        default MediaType mediaTypeOrAny() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns the {@code HttpRequest} hint.
         */
        default Optional<HttpRequest> request() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns the {@code ResponseInfo} hint.
         */
        default Optional<ResponseInfo> responseInfo() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns the hint mapped to by the given type.
         */
        <T> Optional<T> get(Class<T> type);

        /**
         * Returns a new {@code Builder} containing this object's hints.
         */
        default Builder mutate() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        boolean equals(Object obj);

        @Override
        int hashCode();

        /**
         * Returns a new {@code Builder}.
         */
        static Builder newBuilder() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a {@code Hints} object containing no hints.
         */
        static Hints empty() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a {@code Hints} object containing the given media type.
         */
        static Hints of(MediaType mediaType) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * A builder of {@code Hint} objects.
         */
        class Builder {

            static final Hints EMPTY_HINTS = new Builder.AbstractHints() {

                @Override
                public Map<Class<?>, Object> toMap() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @Override
                public Optional<MediaType> mediaType() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @Override
                public MediaType mediaTypeOrAny() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @Override
                public Optional<HttpRequest> request() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @Override
                public Optional<ResponseInfo> responseInfo() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @Override
                public <T> Optional<T> get(Class<T> type) {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @Override
                public Builder mutate() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }
            };

            private final Map<Class<?>, Object> unknownHints = new HashMap<>();

            @Nullable
            private MediaType mediaType;

            @Nullable
            private HttpRequest request;

            @Nullable
            private ResponseInfo responseInfo;

            Builder() {
            }

            Builder(Hints hints) {
                putAll(hints);
            }

            @CanIgnoreReturnValue
            Builder putAll(Hints hints) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            @CanIgnoreReturnValue
            Builder putAll(Builder other) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            /**
             * Adds the given request as a hint and a media type hint extracted from either the request's
             * body or {@code Content-Type} header, whichever is present first.
             */
            @CanIgnoreReturnValue
            public Builder forEncoder(HttpRequest request) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            /**
             * Adds the given {@code ResponseInfo} as a hint and a media type hint extracted from the
             * response headers if present.
             */
            @CanIgnoreReturnValue
            public Builder forDecoder(ResponseInfo responseInfo) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            /**
             * Maps the given type to the given hint.
             */
            @CanIgnoreReturnValue
            public <T> Builder put(Class<T> type, T value) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            /**
             * Removes the hint mapped to by the given type.
             */
            @CanIgnoreReturnValue
            public <T> Builder remove(Class<T> type) {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            /**
             * Removes all hints added so far.
             */
            @CanIgnoreReturnValue
            public Builder removeAll() {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            /**
             * Returns a new {@code Hints} object containing the hints added so far.
             */
            public Hints build() {
                throw new UnsupportedOperationException("STUB: not implemented");
            }

            private abstract static class AbstractHints implements Hints {

                AbstractHints() {
                }

                @Override
                public String toString() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @Override
                public boolean equals(@Nullable Object obj) {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @Override
                public int hashCode() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }
            }

            @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
            private static final class KnownHints extends AbstractHints {

                private final Optional<MediaType> mediaType;

                private final Optional<HttpRequest> request;

                private final Optional<ResponseInfo> responseInfo;

                @MonotonicNonNull
                private Map<Class<?>, Object> lazyMap;

                KnownHints(@Nullable MediaType mediaType, @Nullable HttpRequest request, @Nullable ResponseInfo responseInfo) {
                    this.mediaType = Optional.ofNullable(mediaType);
                    this.request = Optional.ofNullable(request);
                    this.responseInfo = Optional.ofNullable(responseInfo);
                }

                @Override
                public Map<Class<?>, Object> toMap() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @Override
                public <T> Optional<T> get(Class<T> type) {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @Override
                public Optional<MediaType> mediaType() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @Override
                public Optional<HttpRequest> request() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @Override
                public Optional<ResponseInfo> responseInfo() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }
            }

            private static final class MapHints extends AbstractHints {

                private final Map<Class<?>, Object> hints;

                MapHints(Map<Class<?>, Object> hints) {
                    this.hints = Map.copyOf(hints);
                }

                @Override
                public Map<Class<?>, Object> toMap() {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }

                @SuppressWarnings("unchecked")
                @Override
                public <T> Optional<T> get(Class<T> type) {
                    throw new UnsupportedOperationException("STUB: not implemented");
                }
            }
        }
    }
}
