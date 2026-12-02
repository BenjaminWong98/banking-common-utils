package com.benjaminwong.portfolio.common.core.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CommonErrorCode implements ErrorCode {

    // Resilience Codes
    CIRCUIT_OPEN("B-5001", "Service is temporarily unavailable due to high failure rate."),
    TIMEOUT("B-5002", "The service took too long to respond."),
    RATE_LIMIT_EXCEEDED("B-5003", "Too many requests. Please try again later."),

    // Standard Codes
    SUCCESS("B-0000", "Operation successful"),
    VALIDATION_FAILED("B-4000", "Request validation failed"),
    INTERNAL_SERVER_ERROR("B-9999", "An unexpected system error occurred");

    private final String code;
    private final String message;

    @Override
    public String code() { return this.code; }

    @Override
    public String message() { return this.message; }
}