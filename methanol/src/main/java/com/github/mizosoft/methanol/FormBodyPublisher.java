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

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Objects.requireNonNull;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.net.URLEncoder;
import java.net.http.HttpRequest.BodyPublishers;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.concurrent.Flow.Subscriber;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;

/**
 * A {@code BodyPublisher} for form submission using the {@code application/x-www-form-urlencoded}
 * request type.
 */
public final class FormBodyPublisher implements MimeBodyPublisher {

    private final Map<String, List<String>> queries;

    @MonotonicNonNull
    private String encodedString;

    private FormBodyPublisher(Map<String, List<String>> queries) {
        this.queries = queries;
    }

    /**
     * Returns the url-encoded string of this body's queries.
     */
    public String encodedString() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private String computeEncodedString() {
        StringJoiner joiner = new StringJoiner("&");
        for (var entry : queries.entrySet()) {
            String encodedName = encodeFormValueUtf8(entry.getKey());
            for (var value : entry.getValue()) {
                joiner.add(encodedName + "=" + encodeFormValueUtf8(value));
            }
        }
        return joiner.toString();
    }

    /**
     * Returns the first value of the query associated with the given key.
     *
     * @param name the query's name
     */
    public Optional<String> firstQuery(String name) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns the last value of the query associated with the given key.
     *
     * @param name the query's name
     */
    public Optional<String> lastQuery(String name) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns this body's queries.
     */
    public Map<String, List<String>> queries() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public MediaType mediaType() {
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

    private static String encodeFormValueUtf8(String value) {
        return URLEncoder.encode(value, UTF_8);
    }

    /**
     * Returns a new {@code FormBodyPublisher.Builder}.
     */
    public static Builder newBuilder() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * A builder of {@code FormBodyPublisher} instances.
     */
    public static final class Builder {

        private final Map<String, List<String>> queries;

        Builder() {
            queries = new LinkedHashMap<>();
        }

        /**
         * Adds the query specified by the given name and value.
         *
         * @param name the query's name
         * @param value the query's value
         */
        @CanIgnoreReturnValue
        public Builder query(String name, String value) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a new {@code FormBodyPublisher} with the added queries.
         */
        public FormBodyPublisher build() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
