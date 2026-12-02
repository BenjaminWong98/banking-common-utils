package com.benjaminwong.portfolio.common.core.base;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;

@Getter
@RequiredArgsConstructor
public enum ServiceId {
    // Standardized IDs used across the platform
    AUTH_SERVICE("auth-service"),
    GATEWAY_SERVICE("gateway-service"),
    USER_SERVICE("user-service"),
    ACCOUNT_SERVICE("account-service"),
    PAYMENT_SERVICE("payment-service"),
    API_GATEWAY("gateway-service"),

    // Fallback for unrecognized services or local development
    UNKNOWN_SERVICE("unknown");

    private final String value;

    /**
     * Safely maps a String (like spring.application.name) to a ServiceId.
     * This replaces your old .toUpperCase().replace("-", "_") logic with
     * a more resilient stream-based lookup.
     */
    public static ServiceId fromValue(String value) {
        if (value == null) return UNKNOWN_SERVICE;

        return Arrays.stream(ServiceId.values())
                .filter(service -> service.getValue().equalsIgnoreCase(value))
                .findFirst()
                .orElse(UNKNOWN_SERVICE);
    }
}