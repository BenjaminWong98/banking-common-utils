package com.benjaminwong.portfolio.common.web.telemetry;

import com.benjaminwong.portfolio.common.core.base.ServiceId;
import com.benjaminwong.portfolio.common.core.telemetry.ErrorContext;
import com.benjaminwong.portfolio.common.core.telemetry.ErrorTelemetryEvent;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class ErrorTelemetryPublisher {

    private final Tracer tracer;

    public void publish(
            ErrorContext context,
            ServiceId serviceId,
            String traceId,
            String spanId,
            String path,
            String method
    ) {

        ErrorTelemetryEvent event = ErrorTelemetryEvent.of(
                Instant.now(),
                traceId,
                spanId,
                serviceId,
                context.eventType(),
                context.severity(),
                context.errorCode(),
                context.message(),
                context.exceptionType(),
                method,
                path,
                context.httpStatus(),
                context.dependencyService()
        );

        log.error("ERROR_EVENT {}", event);
    }
}