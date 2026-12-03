package com.benjaminwong.portfolio.common.core.base;

import java.time.Instant;

public record ApiResponse<T>(
        Instant timestamp,
        String serviceId,
        String traceId,
        String spanId,
        String code,
        String message,
        String path,
        T data
) {

    public static <T> ApiResponse<T> success(
            String serviceId,
            String traceId,
            String spanId,
            String code,
            String message,
            String path,
            T data
    ) {
        return new ApiResponse<>(
                Instant.now(),
                serviceId,
                traceId,
                spanId,
                code,
                message,
                path,
                data
        );
    }

    public static <T> ApiResponse<T> error(
            String serviceId,
            String traceId,
            String spanId,
            String code,
            String message,
            String path,
            T data
    ) {
        return new ApiResponse<>(
                Instant.now(),
                serviceId,
                traceId,
                spanId,
                code,
                message,
                path,
                data
        );
    }
}
