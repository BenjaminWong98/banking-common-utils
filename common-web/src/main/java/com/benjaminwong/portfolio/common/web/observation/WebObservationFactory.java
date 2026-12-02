package com.benjaminwong.portfolio.common.web.observation;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Tracer;

public final class WebObservationFactory {

    private WebObservationFactory() {
    }

    public static Observation start(
            ObservationRegistry registry,
            String observationName
    ) {

        return Observation.createNotStarted(
                observationName,
                registry
        ).start();
    }

    public static void attachTraceContext(
            Observation observation,
            Tracer tracer
    ) {

        if (tracer.currentSpan() == null) {
            return;
        }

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