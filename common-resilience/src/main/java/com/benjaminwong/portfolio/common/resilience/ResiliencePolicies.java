package com.benjaminwong.portfolio.common.resilience;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import org.springframework.boot.context.properties.ConfigurationProperties;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class ResiliencePolicies {
    private final Settings settings;
    private final Map<String, CircuitBreaker> breakers = new ConcurrentHashMap<>();

    public ResiliencePolicies(Settings settings) { this.settings = settings; }

    public <T> Mono<T> execute(String name, Supplier<Mono<T>> call) {
        return execute(name, call, false, error -> false);
    }

    public <T> Mono<T> executeIdempotent(String name, Supplier<Mono<T>> call, Predicate<Throwable> retryable) {
        return execute(name, call, true, retryable);
    }

    private <T> Mono<T> execute(String name, Supplier<Mono<T>> call, boolean retry, Predicate<Throwable> retryable) {
        return Mono.defer(() -> {
            var policy = settings.policies().getOrDefault(name, Policy.EMPTY).inherit(settings.defaults());
            var breaker = breakers.computeIfAbsent(name, key -> CircuitBreaker.of(key, CircuitBreakerConfig.custom()
                    .slidingWindowSize(policy.slidingWindowSize())
                    .minimumNumberOfCalls(policy.minimumNumberOfCalls())
                    .failureRateThreshold(policy.failureRateThreshold())
                    .waitDurationInOpenState(policy.waitInOpenState()).build()));
            Mono<T> attempt = Mono.defer(call).timeout(policy.timeout());
            if (retry && policy.maxAttempts() > 1) {
                attempt = attempt.retryWhen(Retry.fixedDelay(policy.maxAttempts() - 1L, policy.retryDelay())
                        .filter(error -> error instanceof TimeoutException || retryable.test(error))
                        .onRetryExhaustedThrow((spec, signal) -> signal.failure()));
            }
            return attempt.transformDeferred(CircuitBreakerOperator.of(breaker));
        });
    }

    @ConfigurationProperties("banking.resilience")
    public record Settings(Policy defaults, Map<String, Policy> policies) {
        public Settings { policies = policies == null ? Map.of() : Map.copyOf(policies); }
    }

    public record Policy(Integer slidingWindowSize, Integer minimumNumberOfCalls, Float failureRateThreshold,
                         Duration waitInOpenState, Duration timeout, Integer maxAttempts, Duration retryDelay) {
        static final Policy EMPTY = new Policy(null, null, null, null, null, null, null);

        Policy inherit(Policy parent) {
            return new Policy(or(slidingWindowSize, parent.slidingWindowSize),
                    or(minimumNumberOfCalls, parent.minimumNumberOfCalls),
                    or(failureRateThreshold, parent.failureRateThreshold), or(waitInOpenState, parent.waitInOpenState),
                    or(timeout, parent.timeout), or(maxAttempts, parent.maxAttempts), or(retryDelay, parent.retryDelay));
        }

        private static <T> T or(T value, T fallback) { return value == null ? fallback : value; }
    }
}
