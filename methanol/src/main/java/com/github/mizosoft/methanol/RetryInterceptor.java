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
import static com.github.mizosoft.methanol.internal.Validate.requireArgument;
import static java.util.Objects.requireNonNull;
import com.github.mizosoft.methanol.internal.Utils;
import com.github.mizosoft.methanol.internal.cache.HttpDates;
import com.github.mizosoft.methanol.internal.concurrent.CancellationPropagatingFuture;
import com.github.mizosoft.methanol.internal.concurrent.Delayer;
import com.github.mizosoft.methanol.internal.util.Compare;
import com.github.mizosoft.methanol.internal.util.Http;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import java.io.IOException;
import java.lang.System.Logger;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

/**
 * An interceptor that retries HTTP requests based on configurable conditions.
 *
 * <p>Retry conditions are evaluated in the order they are added. The first matching condition
 * determines the next request to send. Later conditions are not evaluated.
 *
 * <h2>Example:</h2>
 *
 * Retry server errors with exponential backoff:
 *
 * <pre>{@code
 * var client = Methanol.newBuilder()
 *     .interceptor(RetryInterceptor.newBuilder()
 *         .maxRetries(3)
 *         .backoff(BackoffStrategy.exponential(
 *             Duration.ofMillis(100),
 *             Duration.ofSeconds(10)).withJitter())
 *         .onStatus(500, 502, 503, 504)
 *         .onException(ConnectException.class)
 *         .build())
 *     .build();
 * }</pre>
 *
 * @see Builder
 */
public final class RetryInterceptor implements Methanol.Interceptor {

    private static final Logger logger = System.getLogger(RetryInterceptor.class.getName());

    private final BiPredicate<HttpRequest, Chain<?>> selector;

    private final int maxRetries;

    private final Function<HttpRequest, HttpRequest> beginWith;

    private final List<RetryCondition> conditions;

    private final BackoffStrategy backoffStrategy;

    @Nullable
    private final Duration timeout;

    private final Clock clock;

    private final Delayer delayer;

    private final Listener listener;

    private final boolean throwOnExhaustion;

    private RetryInterceptor(BiPredicate<HttpRequest, Chain<?>> selector, Builder builder) {
        this.selector = requireNonNull(selector);
        this.maxRetries = builder.maxRetries;
        this.beginWith = builder.beginWith;
        this.conditions = List.copyOf(builder.conditions);
        this.backoffStrategy = builder.backoffStrategy;
        this.timeout = builder.timeout;
        this.clock = builder.clock;
        this.delayer = builder.delayer;
        this.listener = builder.listener;
        this.throwOnExhaustion = builder.throwOnExhaustion;
    }

    @Override
    public <T> HttpResponse<T> intercept(HttpRequest request, Chain<T> chain) throws IOException, InterruptedException {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    @Override
    public <T> CompletableFuture<HttpResponse<T>> interceptAsync(HttpRequest request, Chain<T> chain) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private HttpTimeoutException timeout(HttpRequest initialRequest, @Nullable Context<?> context) {
        var exception = new HttpTimeoutException("Retries for " + (context != null ? context.request() : initialRequest) + " timed out after " + (context != null ? context.retryCount() + 1 : 0) + " attempts");
        if (context != null) {
            context.exception().ifPresent(exception::addSuppressed);
            listener.onComplete(Context.of(context.request(), null, exception, context.retryCount()));
        } else {
            listener.onComplete(Context.of(initialRequest, null, exception, 0));
        }
        return exception;
    }

    private RetryAction proceed(Context<?> context) {
        if (context.deadline().isPresent() && !clock.instant().isBefore(context.deadline().get())) {
            // Listener will be called by timeout().
            return Timeout.INSTANCE;
        } else if (context.retryCount() >= maxRetries) {
            listener.onExhaustion(context);
            if (throwOnExhaustion) {
                return Exhausted.INSTANCE;
            } else {
                return Complete.INSTANCE;
            }
        } else {
            return eval(context).<RetryAction>map(nextRequest -> {
                var delay = backoffStrategy.backoff(context);
                listener.onRetry(context, nextRequest, delay);
                return new Retry(nextRequest, delay);
            }).orElseGet(() -> {
                listener.onComplete(context);
                return Complete.INSTANCE;
            });
        }
    }

    private Optional<HttpRequest> eval(Context<?> context) {
        return conditions.stream().map(condition -> condition.test(context)).flatMap(Optional::stream).findFirst();
    }

    private HttpRequest applyTimeout(HttpRequest request, @Nullable Duration timeout) {
        return timeout != null && (request.timeout().isEmpty() || timeout.compareTo(request.timeout().get()) < 0) ? MutableRequest.copyOf(request).timeout(timeout).toImmutableRequest() : request;
    }

    private static <E extends Exception> E suppressing(@Nullable Context<?> context, E exception) {
        if (context != null) {
            context.exception().ifPresent(exception::addSuppressed);
        }
        return exception;
    }

    private static void closeBodyQuietly(HttpResponse<?> response) {
        if (response.body() instanceof AutoCloseable) {
            try {
                ((AutoCloseable) response.body()).close();
            } catch (Exception e) {
                logger.log(Logger.Level.WARNING, "Failed to close response body", e);
            }
        }
    }

    /**
     * Returns a new builder of {@code RetryInterceptor} instances.
     */
    public static Builder newBuilder() {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private final class AsyncRetrier<T> {

        private final HttpRequest request;

        private final Chain<T> chain;

        @Nullable
        private final Instant deadline;

        AsyncRetrier(HttpRequest request, Chain<T> chain, @Nullable Instant deadline) {
            this.request = request;
            this.chain = chain;
            this.deadline = deadline;
        }

        CompletableFuture<HttpResponse<T>> send() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        private CompletableFuture<HttpResponse<T>> continueRetry(@Nullable Context<T> context, Retry retry) {
            if (retry.delay.isZero()) {
                return continueRetryAfterDelay(context, retry);
            }
            // If we'll reach or exceed the deadline while waiting, give up now.
            if (deadline != null && Duration.between(clock.instant(), deadline).compareTo(retry.delay) <= 0) {
                return CompletableFuture.failedFuture(timeout(request, context));
            }
            return CancellationPropagatingFuture.of(delayer.delay(() -> {
            }, retry.delay, Runnable::run)).thenCompose(__ -> continueRetryAfterDelay(context, retry));
        }

        private CompletableFuture<HttpResponse<T>> continueRetryAfterDelay(@Nullable Context<T> context, Retry retry) {
            Duration requestTimeout = null;
            if (deadline != null) {
                var now = clock.instant();
                if (!now.isBefore(deadline)) {
                    return CompletableFuture.failedFuture(timeout(request, context));
                }
                requestTimeout = Duration.between(now, deadline);
            }
            return chain.forwardAsync(applyTimeout(retry.request, requestTimeout)).handle((response, exception) -> handleRetry(Context.of(retry.request, response, Utils.getDeepCompletionCause(exception), context != null ? context.retryCount() + 1 : 0, deadline))).thenCompose(Function.identity());
        }

        private CompletableFuture<HttpResponse<T>> handleRetry(Context<T> context) {
            var action = proceed(context);
            if (action instanceof Retry) {
                context.response().ifPresent(RetryInterceptor::closeBodyQuietly);
                return continueRetry(context, (Retry) action);
            } else if (action == Timeout.INSTANCE) {
                context.response().ifPresent(RetryInterceptor::closeBodyQuietly);
                return CompletableFuture.failedFuture(timeout(request, context));
            } else if (action == Exhausted.INSTANCE) {
                context.response().ifPresent(RetryInterceptor::closeBodyQuietly);
                return CompletableFuture.failedFuture(suppressing(context, new HttpRetriesExhaustedException("Retries for " + context.request() + " exhausted after " + (context.retryCount() + 1) + " attempts")));
            } else if (action == Complete.INSTANCE) {
                return context.response().map(CompletableFuture::completedFuture).or(() -> context.exception().map(CompletableFuture::<HttpResponse<T>>failedFuture)).orElseThrow(() -> new AssertionError("Expected response or exception to be present in context: " + context));
            } else {
                throw new AssertionError("Unexpected action: " + action);
            }
        }
    }

    private interface RetryAction {
    }

    private static final class Retry implements RetryAction {

        final HttpRequest request;

        final Duration delay;

        Retry(HttpRequest request, Duration delay) {
            this.request = request;
            this.delay = delay;
        }
    }

    private enum Timeout implements RetryAction {

        INSTANCE
    }

    private enum Exhausted implements RetryAction {

        INSTANCE
    }

    private enum Complete implements RetryAction {

        INSTANCE
    }

    /**
     * Context for deciding whether an HTTP call should be retried.
     */
    public interface Context<T> {

        /**
         * Returns the last-sent request. Note that this might be different from the {@link
         * HttpResponse#request() request} of this context's response (e.g. redirects).
         */
        HttpRequest request();

        /**
         * Returns the resulting response. Exactly one of {@code response()} or {@link #exception()} is
         * non-null.
         */
        Optional<HttpResponse<T>> response();

        /**
         * Returns the resulting exception. Exactly one of {@link #response()} or {@code exception()} is
         * non-null.
         */
        Optional<Throwable> exception();

        /**
         * Returns the number of times the request has been retried.
         */
        int retryCount();

        /**
         * Returns an {@code Optional} specifying the deadline for retrying, specified according to
         * {@link Builder#timeout(Duration)}. If the given deadline is exceeded before a non-retryable
         * response or exception is received, a {@link HttpTimeoutException} is thrown.
         */
        Optional<Instant> deadline();

        /**
         * Creates a new retry context based on the given state.
         *
         * @throws IllegalArgumentException if it is not the case that exactly one of {@code response}
         *     or {@code exception} is non-null, or if {@code retryCount} is negative
         */
        static <T> Context<T> of(HttpRequest request, @Nullable HttpResponse<T> response, @Nullable Throwable exception, int retryCount) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Creates a new retry context based on the given state.
         *
         * @throws IllegalArgumentException if it is not the case that exactly one of {@code response}
         *     or {@code exception} is non-null, or if {@code retryCount} is negative
         */
        static <T> Context<T> of(HttpRequest request, @Nullable HttpResponse<T> response, @Nullable Throwable exception, int retryCount, @Nullable Instant deadline) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    /**
     * A strategy for backing off (delaying) before a retry.
     */
    @FunctionalInterface
    public interface BackoffStrategy {

        /**
         * Returns the {@link Duration} to wait for before retrying the request for the given retry
         * number.
         */
        Duration backoff(Context<?> context);

        /**
         * Returns a {@code BackoffStrategy} that applies <a
         * href="https://aws.amazon.com/blogs/architecture/exponential-backoff-and-jitter/">full
         * jitter</a> to this {@code BackoffStrategy}. Calling this method is equivalent to {@link
         * #withJitter(double) withJitter(1.0)}.
         */
        default BackoffStrategy withJitter() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a {@code BackoffStrategy} that applies <a
         * href="https://aws.amazon.com/blogs/architecture/exponential-backoff-and-jitter/">full
         * jitter</a> to this {@code BackoffStrategy}, where the degree of "fullness" is specified by
         * the given factor.
         */
        default BackoffStrategy withJitter(double factor) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a {@code BackoffStrategy} that applies no delays.
         */
        static BackoffStrategy none() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a {@code BackoffStrategy} that applies a fixed delay every retry.
         */
        static BackoffStrategy fixed(Duration delay) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a {@code BackoffStrategy} that applies a linearly increasing delay every retry, where
         * {@code base} specifies the first delay, and {@code cap} specifies the maximum delay.
         */
        static BackoffStrategy linear(Duration base, Duration cap) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a {@code BackoffStrategy} that applies an exponentially (base 2) increasing delay
         * every retry, where {@code base} specifies the first delay, and {@code cap} specifies the
         * maximum delay.
         */
        static BackoffStrategy exponential(Duration base, Duration cap) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Returns a {@code BackoffStrategy} that gets the delay from the value of response's {@code
         * Retry-After} header, or defers to the given {@code BackoffStrategy} if no such header exists.
         */
        static BackoffStrategy retryAfterOr(BackoffStrategy fallback) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    static BackoffStrategy retryAfterOrBackoffStrategy(BackoffStrategy fallback, Clock clock) {
        throw new UnsupportedOperationException("STUB: not implemented");
    }

    private static Optional<Duration> tryFindDelayFromRetryAfter(HttpResponse<?> response, Clock clock) {
        return response.headers().firstValue("Retry-After").flatMap(value -> HttpDates.tryParseDeltaSeconds(value).or(() -> HttpDates.tryParseHttpDate(value).map(retryDate -> Compare.max(Duration.ZERO, Duration.between(clock.instant(), retryDate.toInstant(ZoneOffset.UTC))))));
    }

    /**
     * A listener for {@link RetryInterceptor} events. Useful for logging, metrics collection, and
     * monitoring retry behavior.
     */
    public interface Listener {

        /**
         * Called when the interceptor is about to send the request for the first time.
         */
        default void onFirstAttempt(HttpRequest request) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Called when the interceptor is about to retry a request. The given context specifies the
         * retryable state. The given request and delay specify the next request to send (after any
         * request modification) and how long to wait before sending it, respectively.
         */
        default void onRetry(Context<?> context, HttpRequest nextRequest, Duration delay) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Called when the interceptor is about to return the given state as-is because no retry
         * condition matches.
         */
        default void onComplete(Context<?> context) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Called when the interceptor exhausts allowed retry attempts without a successful response.
         * The given context's {@link Context#retryCount()} is equal to the specified {@link
         * Builder#maxRetries(int)}.
         */
        default void onExhaustion(Context<?> context) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private enum EmptyListener implements Listener {

        INSTANCE
    }

    /**
     * A builder of {@link RetryInterceptor} instances.
     *
     * <p><b>Note:</b> Retry conditions are evaluated in the order they are added. The first matching
     * condition determines the next request. Later conditions are not evaluated.
     */
    public static final class Builder {

        private static final int DEFAULT_MAX_RETRIES = 5;

        private int maxRetries = DEFAULT_MAX_RETRIES;

        private Function<HttpRequest, HttpRequest> beginWith = Function.identity();

        private BackoffStrategy backoffStrategy = BackoffStrategy.none();

        @MonotonicNonNull
        private Duration timeout;

        private Clock clock = Utils.systemMillisUtc();

        private Delayer delayer = Delayer.defaultDelayer();

        private Listener listener = EmptyListener.INSTANCE;

        private boolean throwOnExhaustion;

        private boolean retryNonIdempotent;

        private final List<RetryCondition> conditions = new ArrayList<>();

        Builder() {
        }

        /**
         * Specifies the request modifier to be applied before the request is sent for the first time
         * (attempt 0, not a retry). This can be used to add request headers that should be present on
         * all attempts.
         */
        @CanIgnoreReturnValue
        public Builder beginWith(Function<HttpRequest, HttpRequest> requestModifier) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies the maximum times the interceptor is allowed to retry the request. After the given
         * number of retries is exhausted, the interceptor returns the request or exception as-is, or
         * throws an {@link HttpRetriesExhaustedException} if {@link #throwOnExhaustion()} is specified.
         * The default {@code maxRetries} is 5.
         */
        @CanIgnoreReturnValue
        public Builder maxRetries(int maxRetries) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies the {@code BackoffStrategy} to apply every retry. The default {@code
         * BackoffStrategy} is {@link BackoffStrategy#none()}.
         */
        @CanIgnoreReturnValue
        public Builder backoff(BackoffStrategy backoffStrategy) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to retry the request if an exception with any of the given
         * types is thrown.
         */
        @SafeVarargs
        @CanIgnoreReturnValue
        public final Builder onException(Class<? extends Throwable>... exceptionTypes) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to retry the request, after applying the given request
         * modifier, if an exception with any of the given types is thrown.
         */
        @CanIgnoreReturnValue
        public Builder onException(Set<Class<? extends Throwable>> exceptionTypes, Function<Context<?>, HttpRequest> requestModifier) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to retry the request if an exception that satisfies the
         * given predicate is thrown.
         */
        @CanIgnoreReturnValue
        public Builder onException(Predicate<Throwable> exceptionPredicate) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to retry the request, after applying the given request
         * modifier, if an exception that satisfies the given predicate is thrown.
         */
        @CanIgnoreReturnValue
        public Builder onException(Predicate<Throwable> exceptionPredicate, Function<Context<?>, HttpRequest> requestModifier) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to retry the request if a response with any of the given
         * status codes is received.
         */
        @CanIgnoreReturnValue
        public Builder onStatus(int... codes) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to retry the request, after applying the given request
         * modifier, if a response with any of the given status codes is received.
         */
        @CanIgnoreReturnValue
        public Builder onStatus(Set<Integer> codes, Function<Context<?>, HttpRequest> requestModifier) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to retry the request if a response whose code satisfies the
         * given predicate is received.
         */
        @CanIgnoreReturnValue
        public Builder onStatus(Predicate<Integer> statusPredicate) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to retry the request, after applying the given request
         * modifier, if a response whose code satisfies the given predicate is received.
         */
        @CanIgnoreReturnValue
        public Builder onStatus(Predicate<Integer> statusPredicate, Function<Context<?>, HttpRequest> requestModifier) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to retry the request if a response that satisfies the given
         * predicate is received.
         */
        @CanIgnoreReturnValue
        public Builder onResponse(Predicate<HttpResponse<?>> responsePredicate) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to retry the request, after applying the given request
         * modifier, if a response that satisfies the given predicate is received.
         */
        @CanIgnoreReturnValue
        public Builder onResponse(Predicate<HttpResponse<?>> responsePredicate, Function<Context<?>, HttpRequest> requestModifier) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to retry the request if the retry {@link Context} satisfies
         * the given predicate.
         */
        @CanIgnoreReturnValue
        public Builder on(Predicate<Context<?>> predicate) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to retry the request, after applying the given request
         * modifier, if the retry {@link Context} satisfies the given predicate.
         */
        @CanIgnoreReturnValue
        public Builder on(Predicate<Context<?>> predicate, Function<Context<?>, HttpRequest> requestModifier) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets a timeout for the entire retry process. If the timeout is exceeded before receiving a
         * non-retryable response or exception, an {@link HttpTimeoutException} is thrown with the last
         * exception (if any) as a suppressed exception.
         *
         * <p>The timeout applies from the start of the first attempt until either:
         *
         * <ul>
         *   <li>A non-retryable response or exception is received
         *   <li>Maximum retries are exhausted
         *   <li>The timeout expires
         * </ul>
         */
        @CanIgnoreReturnValue
        public Builder timeout(Duration timeout) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Sets the listener for retry events.
         */
        @CanIgnoreReturnValue
        public Builder listener(Listener listener) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that the interceptor is to throw an {@link HttpRetriesExhaustedException} if the
         * maximum number of retries is exceeded, with the last-thrown exception (if any) added as a
         * suppressed exception.
         *
         * <p>By default, when retries are exhausted, the last response or exception is returned/thrown
         * as-is. This allows you to specify a "give up and throw" behavior on the interceptor.
         */
        @CanIgnoreReturnValue
        public Builder throwOnExhaustion() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Specifies that requests that are not <a
         * href="https://datatracker.ietf.org/doc/html/rfc7231#section-4.2.2">idempotent</a> are to be
         * retried. By default, only idempotent requests are retried.
         */
        @CanIgnoreReturnValue
        public Builder retryNonIdempotent() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @CanIgnoreReturnValue
        Builder delayer(Delayer delayer) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @CanIgnoreReturnValue
        Builder clock(Clock clock) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Builds a new {@code RetryInterceptor} that retries all requests based on the conditions
         * specified so far.
         */
        public RetryInterceptor build() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Builds a new {@code RetryInterceptor} that only retries requests matched by the given
         * predicate based on the conditions specified so far.
         */
        public RetryInterceptor build(Predicate<HttpRequest> selector) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        /**
         * Builds a new {@code RetryInterceptor} that only retries requests matched by the given
         * predicate based on the conditions specified so far.
         */
        public RetryInterceptor build(BiPredicate<HttpRequest, Chain<?>> selector) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    private static final class RetryCondition {

        final Predicate<Context<?>> predicate;

        final Function<Context<?>, HttpRequest> requestModifier;

        RetryCondition(Predicate<Context<?>> predicate, Function<Context<?>, HttpRequest> requestModifier) {
            this.predicate = requireNonNull(predicate);
            this.requestModifier = requireNonNull(requestModifier);
        }

        Optional<HttpRequest> test(Context<?> context) {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }

    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private static final class ContextImpl<T> implements Context<T> {

        private final HttpRequest request;

        private final Optional<HttpResponse<T>> response;

        private final Optional<Throwable> exception;

        private final int retryCount;

        private final Optional<Instant> deadline;

        ContextImpl(HttpRequest request, @Nullable HttpResponse<T> response, @Nullable Throwable exception, int retryCount, @Nullable Instant deadline) {
            requireArgument(response != null ^ exception != null, "Exactly one of response or exception must be non-null");
            requireArgument(retryCount >= 0, "Expected retryCount to be non-negative");
            this.request = request;
            this.response = Optional.ofNullable(response);
            this.exception = Optional.ofNullable(exception);
            this.retryCount = retryCount;
            this.deadline = Optional.ofNullable(deadline);
        }

        @Override
        public HttpRequest request() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Optional<HttpResponse<T>> response() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Optional<Throwable> exception() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public int retryCount() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public Optional<Instant> deadline() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }

        @Override
        public String toString() {
            throw new UnsupportedOperationException("STUB: not implemented");
        }
    }
}
