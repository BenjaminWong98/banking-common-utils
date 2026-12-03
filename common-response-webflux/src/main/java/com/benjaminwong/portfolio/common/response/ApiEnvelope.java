package com.benjaminwong.portfolio.common.response;

import com.benjaminwong.portfolio.common.core.base.ApiResponse;
import com.benjaminwong.portfolio.common.core.base.ServiceId;
import org.springframework.core.env.Environment;
import org.springframework.web.server.ServerWebExchange;

final class ApiEnvelope {
    private final Environment environment;
    private final ResponseAutoConfiguration.SpanIdsProvider tracing;
    private final String serviceId;

    ApiEnvelope(Environment environment, ResponseAutoConfiguration.SpanIdsProvider tracing) {
        this.environment = environment;
        this.tracing = tracing;
        this.serviceId = ServiceId.fromValue(environment.getProperty("spring.application.name")).getValue();
    }

    ApiResponse<?> success(ServerWebExchange exchange, Object body) {
        var ids = tracing.get(exchange);
        return ApiResponse.success(serviceId, ids.traceId(), ids.spanId(),
                environment.getRequiredProperty("banking.response.success-code"),
                environment.getRequiredProperty("banking.response.success-message"), path(exchange), body);
    }

    ApiResponse<?> error(ServerWebExchange exchange, String code, String message) {
        var ids = tracing.get(exchange);
        return ApiResponse.error(serviceId, ids.traceId(), ids.spanId(), code, message, path(exchange), null);
    }

    ApiResponse<?> internalError(ServerWebExchange exchange) {
        return error(exchange, environment.getRequiredProperty("banking.response.internal-error-code"),
                environment.getRequiredProperty("banking.response.internal-error-message"));
    }

    private String path(ServerWebExchange exchange) {
        return exchange.getRequest().getPath().value();
    }
}
