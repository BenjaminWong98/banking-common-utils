package com.benjaminwong.portfolio.common.core.telemetry;

public record ErrorContext(

        String errorCode,
        Integer httpStatus,
        String dependencyService,

        ErrorEventType eventType,
        ErrorSeverity severity,

        String message,
        String exceptionType

) {
}