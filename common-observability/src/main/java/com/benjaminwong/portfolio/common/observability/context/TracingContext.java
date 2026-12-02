package com.benjaminwong.portfolio.common.observability.context;

import io.micrometer.tracing.Tracer;
import java.util.Optional;

public final class TracingContext {
    private TracingContext() {}

    public static String getTraceId(Tracer tracer) {
        return Optional.ofNullable(tracer)
                .map(Tracer::currentSpan)
                .map(span -> span.context().traceId())
                .orElse("N/A");
    }

    public static String getSpanId(Tracer tracer) {
        return Optional.ofNullable(tracer)
                .map(Tracer::currentSpan)
                .map(span -> span.context().spanId())
                .orElse("N/A");
    }
}