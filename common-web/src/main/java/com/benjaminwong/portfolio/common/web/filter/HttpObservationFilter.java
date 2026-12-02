package com.benjaminwong.portfolio.common.web.filter;

import com.benjaminwong.portfolio.common.core.base.ServiceId;
import com.benjaminwong.portfolio.common.web.observation.ObservationKeys;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Component
@Order(-100)
@RequiredArgsConstructor
public class HttpObservationFilter implements WebFilter {

    private static final String TRACE_HEADER = "X-Trace-Id";
    private static final String SERVICE_HEADER = "X-Service-Id";

    private final ObservationRegistry observationRegistry;
    private final ServiceId currentServiceId;
    private final Tracer tracer;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {

        long startTime = System.currentTimeMillis();

        Observation observation = Observation.createNotStarted(
                "http.server.request",
                observationRegistry
        ).start();

        // ===============================
        // REQUEST METADATA (ENTRY POINT)
        // ===============================
        observation.lowCardinalityKeyValue(
                ObservationKeys.SERVICE,
                currentServiceId.name()
        );

        observation.lowCardinalityKeyValue(
                ObservationKeys.METHOD,
                safeMethod(exchange)
        );

        observation.lowCardinalityKeyValue(
                ObservationKeys.PATH,
                exchange.getRequest().getPath().value()
        );

        // ===============================
        // TRACE + SERVICE HEADER (MOVED FROM TraceResponseFilter)
        // ===============================
        exchange.getResponse().beforeCommit(() -> {
            HttpHeaders headers = exchange.getResponse().getHeaders();

            if (tracer.currentSpan() != null) {
                String traceId = tracer.currentSpan().context().traceId();

                if (missing(headers, TRACE_HEADER)) {
                    headers.add(TRACE_HEADER, traceId);
                }
            }

            if (missing(headers, SERVICE_HEADER)) {
                headers.add(SERVICE_HEADER, currentServiceId.name());
            }

            return Mono.empty();
        });

        return chain.filter(exchange)
                .doOnSuccess(aVoid -> enrichSuccess(exchange, observation, startTime))
                .doOnError(ex -> enrichError(exchange, observation, ex, startTime))
                .doFinally(signalType -> {
                    attachTrace(observation);
                    observation.stop();
                });
    }

    private boolean missing(HttpHeaders headers, String key) {
        return headers.getFirst(key) == null;
    }

    private void enrichSuccess(ServerWebExchange exchange,
                               Observation observation,
                               long startTime) {

        ServerHttpResponse response = exchange.getResponse();

        int status = response.getStatusCode() != null
                ? response.getStatusCode().value()
                : 200;

        long latency = System.currentTimeMillis() - startTime;

        observation.lowCardinalityKeyValue(
                ObservationKeys.STATUS,
                String.valueOf(status)
        );

        observation.lowCardinalityKeyValue(
                ObservationKeys.OUTCOME,
                "SUCCESS"
        );

        observation.lowCardinalityKeyValue(
                ObservationKeys.LATENCY,
                String.valueOf(latency)
        );
    }

    private void enrichError(ServerWebExchange exchange,
                             Observation observation,
                             Throwable ex,
                             long startTime) {

        ServerHttpResponse response = exchange.getResponse();

        int status = response.getStatusCode() != null
                ? response.getStatusCode().value()
                : 500;

        long latency = System.currentTimeMillis() - startTime;

        observation.lowCardinalityKeyValue(
                ObservationKeys.STATUS,
                String.valueOf(status)
        );

        observation.lowCardinalityKeyValue(
                ObservationKeys.OUTCOME,
                "ERROR"
        );

        observation.lowCardinalityKeyValue(
                ObservationKeys.LATENCY,
                String.valueOf(latency)
        );

        observation.error(ex);
    }

    private void attachTrace(Observation observation) {
        if (tracer.currentSpan() != null) {
            observation.highCardinalityKeyValue(
                    ObservationKeys.TRACE_ID,
                    tracer.currentSpan().context().traceId()
            );

            observation.highCardinalityKeyValue(
                    ObservationKeys.SPAN_ID,
                    tracer.currentSpan().context().spanId()
            );
        }
    }

    private String safeMethod(ServerWebExchange exchange) {
        return exchange.getRequest().getMethod() != null
                ? exchange.getRequest().getMethod().name()
                : "N/A";
    }
}