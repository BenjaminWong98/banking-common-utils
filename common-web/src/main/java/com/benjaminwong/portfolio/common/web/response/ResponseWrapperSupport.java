package com.benjaminwong.portfolio.common.web.response;

import com.benjaminwong.portfolio.common.core.base.ApiResponse;
import io.micrometer.tracing.Tracer;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;

public final class ResponseWrapperSupport {

    private ResponseWrapperSupport() {}

    // =====================================
    // CHECK: already wrapped
    // =====================================
    public static boolean isAlreadyWrapped(Object body) {
        return body instanceof ApiResponse;
    }

    // =====================================
    // CHECK: JSON response eligibility
    // =====================================
    public static boolean isJsonResponse(ServerHttpRequest request) {
        String accept = request.getHeaders().getFirst("Accept");

        if (accept == null || accept.isBlank()) {
            return true; // default assume JSON
        }

        return accept.contains(MediaType.APPLICATION_JSON_VALUE)
                || accept.contains(MediaType.ALL_VALUE)
                || accept.contains("*/*");
    }

    // =====================================
    // WRAP SUCCESS RESPONSE
    // =====================================
    public static <T> ApiResponse<T> wrapSuccess(
            T body,
            Tracer tracer,
            ServerHttpRequest request
    ) {
        String traceId = (tracer.currentSpan() != null)
                ? tracer.currentSpan().context().traceId()
                : "N/A";

        String spanId = (tracer.currentSpan() != null)
                ? tracer.currentSpan().context().spanId()
                : "N/A";

        return ApiResponse.success(
                traceId,
                spanId,
                "B-0000",
                "Operation successful",
                request.getPath().value(),
                body
        );
    }
}