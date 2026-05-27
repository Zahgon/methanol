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
package com.github.mizosoft.methanol.internal.flow;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.concurrent.Flow.Subscription;

/**
 * A one-use atomic reference to an upstream subscription.
 */
public final class Upstream {

    private static final Subscription UNSET_SUBSCRIPTION = new Subscription() {

        @Override
        public void request(long n) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void cancel() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    };

    private static final Subscription CANCELLED_SUBSCRIPTION = new Subscription() {

        @Override
        public void request(long n) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public void cancel() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    };

    private static final VarHandle SUBSCRIPTION;

    static {
        try {
            SUBSCRIPTION = MethodHandles.lookup().findVarHandle(Upstream.class, "subscription", Subscription.class);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private volatile Subscription subscription = UNSET_SUBSCRIPTION;

    public Upstream() {
    }

    /**
     * Returns {@code true} if the subscription was {@link #setOrCancel(Subscription) set}.
     */
    public boolean isSet() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public boolean isCancelled() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Sets incoming subscription, cancels it if already set.
     */
    public boolean setOrCancel(Subscription incoming) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Requests {@code n} items from upstream if set.
     */
    public void request(long n) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Cancels the upstream if set.
     */
    public void cancel() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    /**
     * Just loses the reference to upstream if cancellation it is not required.
     */
    public void clear() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public void cancel(boolean flowInterrupted) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    public Subscription get() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }
}
