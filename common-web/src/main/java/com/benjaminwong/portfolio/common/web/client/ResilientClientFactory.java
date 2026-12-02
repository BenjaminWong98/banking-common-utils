package com.benjaminwong.portfolio.common.web.client;

import com.benjaminwong.portfolio.common.core.base.ServiceId;
import com.benjaminwong.portfolio.common.core.exception.ExternalServiceException;
import com.benjaminwong.portfolio.common.observability.context.ReactorContextUtil;
import com.benjaminwong.portfolio.common.web.observation.ResilienceObservationHandler;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import io.github.resilience4j.reactor.retry.RetryOperator;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@RequiredArgsConstructor
public class ResilientClientFactory {

    private final WebClient.Builder webClientBuilder;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RetryRegistry retryRegistry;
    private final Tracer tracer;
    private final ObservationRegistry observationRegistry;
    private final ResilienceObservationHandler resilienceObservationHandler;

    private final ConcurrentHashMap<ServiceId, Boolean> initialized = new ConcurrentHashMap<>();

    public <T> Mono<T> get(ServiceId targetService, String uri, Class<T> responseType) {

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(targetService.name());
        Retry retry = retryRegistry.retry(targetService.name());

        attachListenersOnce(targetService, cb, retry);

        Observation observation = Observation.createNotStarted(
                "http.client.request",
                observationRegistry
        ).start();

        long start = System.currentTimeMillis();

        return ReactorContextUtil.withContext(
                webClientBuilder.build()
                        .get()
                        .uri(uri)
                        .header("X-Internal-Call", "true")
                        .retrieve()
                        .onStatus(status -> status.isError(),
                                response -> handleDownstreamError(targetService, response))
                        .bodyToMono(responseType)
                        // OUTERMOST SAFETY LAYER (correct order)
                        .transformDeferred(RetryOperator.of(retry))
                        .transformDeferred(CircuitBreakerOperator.of(cb))
                        // OBSERVABILITY FINALIZATION
                        .doOnSuccess(res -> finishObservation(observation, targetService, true, start))
                        .doOnError(err -> finishObservation(observation, targetService, false, start))
        );
    }

    public <T, R> Mono<T> post(ServiceId targetService, String uri, R body, Class<T> responseType) {

        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(targetService.name());
        Retry retry = retryRegistry.retry(targetService.name());

        attachListenersOnce(targetService, cb, retry);

        Observation observation = Observation.createNotStarted(
                "http.client.request",
                observationRegistry
        ).start();

        long start = System.currentTimeMillis();

        return ReactorContextUtil.withContext(
                webClientBuilder.build()
                        .post()
                        .uri(uri)
                        .header("X-Internal-Call", "true")
                        .bodyValue(body)
                        .retrieve()
                        .onStatus(status -> status.isError(),
                                response -> handleDownstreamError(targetService, response))
                        .bodyToMono(responseType)
                        .transformDeferred(RetryOperator.of(retry))
                        .transformDeferred(CircuitBreakerOperator.of(cb))
                        .doOnSuccess(res -> finishObservation(observation, targetService, true, start))
                        .doOnError(err -> finishObservation(observation, targetService, false, start))
        );
    }

    private void finishObservation(
            Observation observation,
            ServiceId service,
            boolean success,
            long start
    ) {
        long latency = System.currentTimeMillis() - start;

        observation.lowCardinalityKeyValue("dependency.service", service.name());
        observation.lowCardinalityKeyValue("outcome", success ? "SUCCESS" : "FAILURE");
        observation.lowCardinalityKeyValue("latency.ms", String.valueOf(latency));

        if (!success) {
            observation.error(new RuntimeException("Downstream failure: " + service.name()));
        }

        observation.stop();
    }

    private void attachListenersOnce(ServiceId service, CircuitBreaker cb, Retry retry) {

        if (initialized.putIfAbsent(service, true) != null) {
            return;
        }

        cb.getEventPublisher().onEvent(event -> {

            String traceId = tracer.currentSpan() != null
                    ? tracer.currentSpan().context().traceId()
                    : "N/A";

            resilienceObservationHandler.handleCircuitBreakerEvent(service, event);
        });

        retry.getEventPublisher().onEvent(event -> {

            String traceId = tracer.currentSpan() != null
                    ? tracer.currentSpan().context().traceId()
                    : "N/A";

            resilienceObservationHandler.handleRetryEvent(service, event);
        });
    }

    private Mono<ExternalServiceException> handleDownstreamError(ServiceId targetService, ClientResponse response) {

        String traceId = (tracer.currentSpan() != null)
                ? tracer.currentSpan().context().traceId()
                : "N/A";

        String spanId = (tracer.currentSpan() != null)
                ? tracer.currentSpan().context().spanId()
                : "N/A";

        String statusCode = String.valueOf(response.statusCode().value());

        return response.bodyToMono(String.class)
                .defaultIfEmpty("No detailed error message provided by " + targetService.name())
                .flatMap(errorBody -> {

                    log.error("[Trace: {}][Span: {}] Downstream Failure: {} returned {}",
                            traceId, spanId, targetService.name(), statusCode);

                    return Mono.error(new ExternalServiceException(
                            targetService,
                            statusCode,
                            errorBody
                    ));
                });
    }
}