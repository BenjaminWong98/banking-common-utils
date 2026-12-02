package com.benjaminwong.portfolio.common.core.base;

import java.time.Instant;

public record ApiResponse<T>(
        Instant timestamp,
        String traceId,
        String spanId,
        String code,
        String message,
        String path,
        T data
) {

    public static <T> ApiResponse<T> success(
            String traceId,
            String spanId,
            String code,
            String message,
            String path,
            T data
    ) {
        return new ApiResponse<>(
                Instant.now(),
                traceId,
                spanId,
                code,
                message,
                path,
                data
        );
    }

    public static <T> ApiResponse<T> error(
            String traceId,
            String spanId,
            String code,
            String message,
            String path,
            T data
    ) {
        return new ApiResponse<>(
                Instant.now(),
                traceId,
                spanId,
                code,
                message,
                path,
                data
        );
    }
}