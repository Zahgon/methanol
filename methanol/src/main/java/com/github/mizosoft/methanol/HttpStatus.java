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

import java.net.http.HttpResponse;

/**
 * Static functions for checking response status codes.
 */
public class HttpStatus {

    private HttpStatus() {
    }

    /**
     * Returns {@code true} if {@code statusCode} is a 1xx informational status code.
     */
    public static boolean isInformational(int statusCode) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns {@code true} if {@code response.statusCode()} is a 1xx informational status code.
     */
    public static boolean isInformational(HttpResponse<?> response) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns {@code true} if {@code statusCode} is a 2xx successful status code.
     */
    public static boolean isSuccessful(int statusCode) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns {@code true} if {@code response.statusCode()} is a 2xx successful status code.
     */
    public static boolean isSuccessful(HttpResponse<?> response) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns {@code true} if {@code statusCode} is a 3xx redirection status code.
     */
    public static boolean isRedirection(int statusCode) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns {@code true} if {@code response.statusCode()} is a 3xx redirection status code.
     */
    public static boolean isRedirection(HttpResponse<?> response) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns {@code true} if {@code statusCode} is a 4xx client error status code.
     */
    public static boolean isClientError(int statusCode) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns {@code true} if {@code response.statusCode()} is a 4xx client error status code.
     */
    public static boolean isClientError(HttpResponse<?> response) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns {@code true} if {@code statusCode} is a 5xx server error status code.
     */
    public static boolean isServerError(int statusCode) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Returns {@code true} if {@code response.statusCode()} is a 5xx server error status code.
     */
    public static boolean isServerError(HttpResponse<?> response) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    enum StatusKind {

        INFORMATIONAL(100), SUCCESSFUL(200), REDIRECTION(300), CLIENT_ERROR(400), SERVER_ERROR(500);

        private final int from;

        private final int to;

        StatusKind(int from) {
            this(from, from + 99);
        }

        StatusKind(int from, int to) {
            this.from = from;
            this.to = to;
        }

        boolean includes(int statusCode) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
