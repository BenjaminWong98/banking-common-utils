package com.benjaminwong.portfolio.common.response;

import com.benjaminwong.portfolio.common.core.base.ApiResponse;
import com.benjaminwong.portfolio.common.core.error.DomainException;
import com.benjaminwong.portfolio.common.core.exception.ExternalServiceException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.ResolvableType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.codec.HttpMessageWriter;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.TimeoutException;

public final class ApiErrorWriter implements WebExceptionHandler, Ordered {
    private static final ResolvableType TYPE = ResolvableType.forClass(ApiResponse.class);
    private final ApiEnvelope envelope;
    private final HttpMessageWriter<Object> writer;

    @SuppressWarnings("unchecked")
    ApiErrorWriter(ApiEnvelope envelope, ServerCodecConfigurer codecs) {
        this.envelope = envelope;
        this.writer = (HttpMessageWriter<Object>) codecs.getWriters().stream()
                .filter(codec -> codec.canWrite(TYPE, MediaType.APPLICATION_JSON)).findFirst().orElseThrow();
    }

    @Override public int getOrder() { return -2; }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable error) {
        return Mono.defer(() -> {
            if (exchange.getResponse().isCommitted()) {
                return Mono.error(error);
            }
            if (error instanceof ForwardedApiException forwarded) {
                return write(exchange, forwarded.status(), forwarded.response());
            }
            if (error instanceof DomainException domain) {
                var code = domain.getErrorCode();
                return write(exchange, HttpStatusCode.valueOf(code.httpStatus()), code.code(), code.message());
            }
            if (error instanceof WebExchangeBindException
                    || error instanceof HandlerMethodValidationException validation
                    && !validation.isForReturnValue()
                    || error instanceof ConstraintViolationException) {
                return write(exchange, HttpStatus.BAD_REQUEST, "B-4000", "Request validation failed");
            }
            if (error instanceof ErrorResponse framework) {
                exchange.getResponse().getHeaders().putAll(framework.getHeaders());
                return writeStatus(exchange, framework.getStatusCode());
            }
            if (hasCause(error, TimeoutException.class) || hasCause(error, io.netty.handler.timeout.ReadTimeoutException.class)) {
                return writeStatus(exchange, HttpStatus.GATEWAY_TIMEOUT);
            }
            if (error instanceof ExternalServiceException || error instanceof WebClientRequestException
                    || error instanceof WebClientResponseException || hasCause(error, java.io.IOException.class)) {
                LoggerFactory.getLogger(getClass()).warn("Upstream request failed: {}", error.getClass().getSimpleName());
                return writeStatus(exchange, HttpStatus.BAD_GATEWAY);
            }
            LoggerFactory.getLogger(getClass()).error("Unhandled API error", error);
            return writeStatus(exchange, HttpStatus.INTERNAL_SERVER_ERROR);
        });
    }

    private boolean hasCause(Throwable error, Class<? extends Throwable> type) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (type.isInstance(cause)) return true;
        }
        return false;
    }

    public Mono<Void> writeStatus(ServerWebExchange exchange, HttpStatusCode status) {
        if (status.value() == 500) {
            return Mono.defer(() -> write(exchange, status, envelope.internalError(exchange)));
        }
        HttpStatus known = HttpStatus.resolve(status.value());
        return write(exchange, status, "HTTP-" + status.value(), known == null ? "Request failed" : known.getReasonPhrase());
    }

    public Mono<Void> write(ServerWebExchange exchange, HttpStatusCode status, String code, String message) {
        return Mono.defer(() -> write(exchange, status, envelope.error(exchange, code, message)));
    }

    private Mono<Void> write(ServerWebExchange exchange, HttpStatusCode status, ApiResponse<?> body) {
        var response = exchange.getResponse();
        if (!response.setStatusCode(status)) {
            return Mono.error(new IllegalStateException("Response is already committed"));
        }
        var headers = response.getHeaders();
        headers.remove(HttpHeaders.CONTENT_LENGTH);
        headers.remove(HttpHeaders.CONTENT_ENCODING);
        headers.remove(HttpHeaders.CONTENT_DISPOSITION);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return writer.write(Mono.just(body), TYPE, MediaType.APPLICATION_JSON, response, Map.of());
    }
}
