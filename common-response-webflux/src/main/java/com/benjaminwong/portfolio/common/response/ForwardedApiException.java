package com.benjaminwong.portfolio.common.response;

import com.benjaminwong.portfolio.common.core.base.ApiResponse;
import org.springframework.http.HttpStatusCode;

/** Use only for downstream errors deliberately exposed as part of the caller's API. */
public final class ForwardedApiException extends RuntimeException {
    private final HttpStatusCode status;
    private final ApiResponse<?> response;

    public ForwardedApiException(HttpStatusCode status, ApiResponse<?> response) {
        super(response.code());
        if (!status.isError()) {
            throw new IllegalArgumentException("Forwarded API response must have an error status");
        }
        this.status = status;
        this.response = response;
    }

    public HttpStatusCode status() { return status; }
    public ApiResponse<?> response() { return response; }
}
