package com.benjaminwong.portfolio.common.core.telemetry;

public enum ErrorEventType {
    VALIDATION_ERROR,
    DOMAIN_ERROR,
    EXTERNAL_SERVICE_ERROR,
    TIMEOUT,
    CIRCUIT_BREAKER,
    UNKNOWN_ERROR
}