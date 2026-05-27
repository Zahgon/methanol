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
package com.github.mizosoft.methanol.internal.extensions;

import static com.github.mizosoft.methanol.internal.Utils.requireValidHeader;
import static com.github.mizosoft.methanol.internal.Utils.requireValidHeaderName;
import static com.github.mizosoft.methanol.internal.Utils.requireValidHeaderValue;
import static com.github.mizosoft.methanol.internal.Validate.requireArgument;
import static java.util.Objects.requireNonNull;
import com.github.mizosoft.methanol.HeadersAccumulator;
import java.net.http.HttpHeaders;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BiPredicate;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;

public final class HeadersBuilder {

    private final Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    @MonotonicNonNull
    private HeadersAccumulatorView lazyAccumulatorView;

    public HeadersBuilder() {
    }

    public void add(String name, String value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void addAll(String... headers) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void addAll(HttpHeaders headers) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void addAll(HeadersBuilder builder) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void addLenient(String name, String value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void addAllLenient(HttpHeaders headers) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Adds all given headers. Assumes keys & values can't be null.
     */
    private void addAllLenient(Map<String, List<String>> headers) {
        headers.forEach((name, values) -> this.headers.computeIfAbsent(name, __ -> new ArrayList<>()).addAll(values));
    }

    public void set(String name, String value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void set(String name, List<String> values) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void setIfAbsent(String name, String value) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void setIfAbsent(String name, List<String> values) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void setLenient(String name, List<String> values) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public boolean remove(String name) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public boolean rename(String name, String newName) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public boolean removeIf(BiPredicate<String, String> filter) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void clear() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public Optional<String> lastValue(String name) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public HttpHeaders build() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public HeadersAccumulator<?> asHeadersAccumulator() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private final class HeadersAccumulatorView implements HeadersAccumulator<HeadersAccumulatorView> {

        @Override
        public HeadersAccumulatorView header(String name, String value) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HeadersAccumulatorView headers(String... headers) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HeadersAccumulatorView headers(HttpHeaders headers) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HeadersAccumulatorView setHeader(String name, String value) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HeadersAccumulatorView setHeader(String name, List<String> values) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HeadersAccumulatorView setHeaderIfAbsent(String name, String value) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HeadersAccumulatorView setHeaderIfAbsent(String name, List<String> values) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HeadersAccumulatorView removeHeaders() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HeadersAccumulatorView removeHeader(String name) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public HeadersAccumulatorView removeHeadersIf(BiPredicate<String, String> filter) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
