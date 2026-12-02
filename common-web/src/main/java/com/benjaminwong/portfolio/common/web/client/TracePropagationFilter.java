package com.benjaminwong.portfolio.common.web.client;

import io.micrometer.tracing.Tracer;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;

public class TracePropagationFilter {

    public static ExchangeFilterFunction create(Tracer tracer) {

        return (request, next) -> {

            String traceId = tracer.currentSpan() != null
                    ? tracer.currentSpan().context().traceId()
                    : null;

            String spanId = tracer.currentSpan() != null
                    ? tracer.currentSpan().context().spanId()
                    : null;

            ClientRequest mutated = ClientRequest.from(request)
                    .header("X-Trace-Id", traceId == null ? "N/A" : traceId)
                    .header("X-Span-Id", spanId == null ? "N/A" : spanId)
                    .build();

            return next.exchange(mutated);
        };
    }
}