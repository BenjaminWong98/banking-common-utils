package com.benjaminwong.portfolio.common.core.telemetry;

import com.benjaminwong.portfolio.common.core.base.ServiceId;

import java.time.Instant;

public record ErrorTelemetryEvent(

        Instant timestamp,

        String traceId,
        String spanId,

        ServiceId sourceService,

        ErrorEventType eventType,
        ErrorSeverity severity,

        String errorCode,
        String errorMessage,
        String exceptionType,

        String httpMethod,
        String path,
        Integer httpStatus,

        String dependencyService

) {
    public static ErrorTelemetryEvent of(
            Instant timestamp,
            String traceId,
            String spanId,
            ServiceId sourceService,
            ErrorEventType eventType,
            ErrorSeverity severity,
            String errorCode,
            String errorMessage,
            String exceptionType,
            String httpMethod,
            String path,
            Integer httpStatus,
            String dependencyService
    ) {
        return new ErrorTelemetryEvent(
                timestamp,
                traceId,
                spanId,
                sourceService,
                eventType,
                severity,
                errorCode,
                errorMessage,
                exceptionType,
                httpMethod,
                path,
                httpStatus,
                dependencyService
        );
    }
}