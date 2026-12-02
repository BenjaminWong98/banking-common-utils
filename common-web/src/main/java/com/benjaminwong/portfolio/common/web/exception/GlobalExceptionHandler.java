package com.benjaminwong.portfolio.common.web.exception;

import com.benjaminwong.portfolio.common.core.base.ApiResponse;
import com.benjaminwong.portfolio.common.core.base.ServiceId;
import com.benjaminwong.portfolio.common.core.error.CommonErrorCode;
import com.benjaminwong.portfolio.common.core.error.ErrorCode;
import com.benjaminwong.portfolio.common.core.error.DomainException;
import com.benjaminwong.portfolio.common.core.exception.ExternalServiceException;
import com.benjaminwong.portfolio.common.core.telemetry.ErrorContext;
import com.benjaminwong.portfolio.common.web.observation.ObservationKeys;
import com.benjaminwong.portfolio.common.web.observation.WebObservationFactory;
import com.benjaminwong.portfolio.common.web.telemetry.ErrorClassificationEngine;
import com.benjaminwong.portfolio.common.web.telemetry.ErrorTelemetryPublisher;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Tracer;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ServerWebExchange;

import java.util.concurrent.TimeoutException;

@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final Tracer tracer;
    private final ServiceId currentServiceId;
    private final ErrorTelemetryPublisher telemetryPublisher;
    private final ObservationRegistry observationRegistry;

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ApiResponse<Void>> handleDomainException(
            DomainException ex,
            ServerWebExchange exchange
    ) {

        publishTelemetry(ex, exchange);

        ErrorCode err = ex.getErrorCode();

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                err.code(),
                err.message(),
                ex.getServiceId(),
                exchange
        );
    }

    @ExceptionHandler(ExternalServiceException.class)
    public ResponseEntity<ApiResponse<Void>> handleExternalServiceException(
            ExternalServiceException ex,
            ServerWebExchange exchange
    ) {

        publishTelemetry(ex, exchange);

        log.error(
                "Dependency Failure: Source={}, Code={}",
                ex.getServiceName(),
                ex.getCode()
        );

        String message = String.format(
                "[%s] -> %s",
                currentServiceId.name(),
                ex.getMessage()
        );

        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(ApiResponse.error(
                        getTraceId(),
                        getSpanId(),
                        ex.getCode(),
                        message,
                        exchange.getRequest().getPath().value(),
                        null
                ));
    }

    @ExceptionHandler(CallNotPermittedException.class)
    public ResponseEntity<ApiResponse<Void>> handleCircuitBreaker(
            CallNotPermittedException ex,
            ServerWebExchange exchange
    ) {

        publishTelemetry(ex, exchange);

        return buildResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                CommonErrorCode.CIRCUIT_OPEN,
                exchange
        );
    }

    @ExceptionHandler(TimeoutException.class)
    public ResponseEntity<ApiResponse<Void>> handleTimeout(
            TimeoutException ex,
            ServerWebExchange exchange
    ) {

        publishTelemetry(ex, exchange);

        return buildResponse(
                HttpStatus.GATEWAY_TIMEOUT,
                CommonErrorCode.TIMEOUT,
                exchange
        );
    }

    @ExceptionHandler(WebExchangeBindException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(
            WebExchangeBindException ex,
            ServerWebExchange exchange
    ) {

        publishTelemetry(ex, exchange);

        String message = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error ->
                        error.getField() + ": " + error.getDefaultMessage())
                .findFirst()
                .orElse(CommonErrorCode.VALIDATION_FAILED.message());

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                CommonErrorCode.VALIDATION_FAILED.code(),
                message,
                currentServiceId,
                exchange
        );
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(
            ConstraintViolationException ex,
            ServerWebExchange exchange
    ) {

        publishTelemetry(ex, exchange);

        String message = ex.getConstraintViolations()
                .stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .findFirst()
                .orElse(CommonErrorCode.VALIDATION_FAILED.message());

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                CommonErrorCode.VALIDATION_FAILED.code(),
                message,
                currentServiceId,
                exchange
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneral(
            Exception ex,
            ServerWebExchange exchange
    ) {

        publishTelemetry(ex, exchange);

        log.error("[{}] Critical System Error:", currentServiceId, ex);

        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                CommonErrorCode.INTERNAL_SERVER_ERROR,
                exchange
        );
    }

    // =========================================================
    // Internal Helpers
    // =========================================================

    private ResponseEntity<ApiResponse<Void>> buildResponse(
            HttpStatus status,
            String code,
            String message,
            ServiceId origin,
            ServerWebExchange exchange
    ) {

        String formattedMessage = message.startsWith("[")
                ? message
                : String.format("[%s] %s", origin.name(), message);

        return ResponseEntity.status(status)
                .body(ApiResponse.error(
                        getTraceId(),
                        getSpanId(),
                        code,
                        formattedMessage,
                        exchange.getRequest().getPath().value(),
                        null
                ));
    }

    private ResponseEntity<ApiResponse<Void>> buildResponse(
            HttpStatus status,
            CommonErrorCode errorCode,
            ServerWebExchange exchange
    ) {

        return buildResponse(
                status,
                errorCode.code(),
                errorCode.message(),
                currentServiceId,
                exchange
        );
    }

    private void publishTelemetry(
            Exception ex,
            ServerWebExchange exchange
    ) {

        String traceId = getTraceId();
        String spanId = getSpanId();

        ErrorContext context = ErrorClassificationEngine.classify(ex);

        // =====================================================
        // Structured Telemetry Event Publishing
        // =====================================================

        telemetryPublisher.publish(
                context,
                currentServiceId,
                traceId,
                spanId,
                exchange.getRequest().getPath().value(),
                exchange.getRequest().getMethod() != null
                        ? exchange.getRequest().getMethod().name()
                        : "N/A"
        );

        // =====================================================
        // Micrometer Observation
        // =====================================================

        Observation observation = WebObservationFactory.start(
                observationRegistry,
                ObservationKeys.ERROR_EVENT
        );

        observation.lowCardinalityKeyValue(
                ObservationKeys.SERVICE,
                currentServiceId.name()
        );

        observation.lowCardinalityKeyValue(
                ObservationKeys.METHOD,
                exchange.getRequest().getMethod() != null
                        ? exchange.getRequest().getMethod().name()
                        : "N/A"
        );

        observation.lowCardinalityKeyValue(
                ObservationKeys.PATH,
                exchange.getRequest().getPath().value()
        );

        observation.lowCardinalityKeyValue(
                ObservationKeys.ERROR_TYPE,
                context.eventType().name()
        );

        observation.lowCardinalityKeyValue(
                ObservationKeys.ERROR_CODE,
                context.errorCode()
        );

        observation.lowCardinalityKeyValue(
                ObservationKeys.ERROR_SEVERITY,
                context.severity().name()
        );

        if (context.dependencyService() != null) {
            observation.lowCardinalityKeyValue(
                    ObservationKeys.DEPENDENCY_SERVICE,
                    context.dependencyService()
            );
        }

        observation.highCardinalityKeyValue(
                ObservationKeys.TRACE_ID,
                traceId
        );

        observation.highCardinalityKeyValue(
                ObservationKeys.SPAN_ID,
                spanId
        );

        observation.error(ex);

        observation.stop();
    }

    private String getTraceId() {

        return tracer.currentSpan() != null
                ? tracer.currentSpan().context().traceId()
                : "N/A";
    }

    private String getSpanId() {

        return tracer.currentSpan() != null
                ? tracer.currentSpan().context().spanId()
                : "N/A";
    }
}