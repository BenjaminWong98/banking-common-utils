package com.benjaminwong.portfolio.common.web.telemetry;

import com.benjaminwong.portfolio.common.core.error.CommonErrorCode;
import com.benjaminwong.portfolio.common.core.error.DomainException;
import com.benjaminwong.portfolio.common.core.exception.ExternalServiceException;
import com.benjaminwong.portfolio.common.core.telemetry.ErrorContext;
import com.benjaminwong.portfolio.common.core.telemetry.ErrorEventType;
import com.benjaminwong.portfolio.common.core.telemetry.ErrorSeverity;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.TimeoutException;

public class ErrorClassificationEngine {

    public static ErrorContext classify(Throwable ex) {

        if (ex instanceof DomainException domainEx) {
            return new ErrorContext(
                    domainEx.getErrorCode().code(),
                    400,
                    null,
                    ErrorEventType.DOMAIN_ERROR,
                    ErrorSeverity.MEDIUM,
                    domainEx.getMessage(),
                    ex.getClass().getSimpleName()
            );
        }

        if (ex instanceof WebExchangeBindException bindEx) {

            String message = bindEx.getBindingResult()
                    .getFieldErrors()
                    .stream()
                    .map(error ->
                            error.getField() + ": " + error.getDefaultMessage())
                    .findFirst()
                    .orElse(CommonErrorCode.VALIDATION_FAILED.message());

            return new ErrorContext(
                    CommonErrorCode.VALIDATION_FAILED.code(),
                    400,
                    null,
                    ErrorEventType.VALIDATION_ERROR,
                    ErrorSeverity.LOW,
                    message,
                    ex.getClass().getSimpleName()
            );
        }

        if (ex instanceof ConstraintViolationException validationEx) {

            String message = validationEx.getConstraintViolations()
                    .stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .findFirst()
                    .orElse(CommonErrorCode.VALIDATION_FAILED.message());

            return new ErrorContext(
                    CommonErrorCode.VALIDATION_FAILED.code(),
                    400,
                    null,
                    ErrorEventType.VALIDATION_ERROR,
                    ErrorSeverity.LOW,
                    message,
                    ex.getClass().getSimpleName()
            );
        }

        if (ex instanceof ExternalServiceException externalEx) {
            return new ErrorContext(
                    externalEx.getCode(),
                    502,
                    externalEx.getServiceName(),
                    ErrorEventType.EXTERNAL_SERVICE_ERROR,
                    ErrorSeverity.HIGH,
                    externalEx.getMessage(),
                    ex.getClass().getSimpleName()
            );
        }

        if (ex instanceof TimeoutException) {
            return new ErrorContext(
                    "B-5002",
                    504,
                    null,
                    ErrorEventType.TIMEOUT,
                    ErrorSeverity.HIGH,
                    ex.getMessage(),
                    ex.getClass().getSimpleName()
            );
        }

        if (ex instanceof CallNotPermittedException) {
            return new ErrorContext(
                    "B-5001",
                    503,
                    null,
                    ErrorEventType.CIRCUIT_BREAKER,
                    ErrorSeverity.HIGH,
                    ex.getMessage(),
                    ex.getClass().getSimpleName()
            );
        }

        if (ex instanceof ResponseStatusException rse) {
            return new ErrorContext(
                    "HTTP-" + rse.getStatusCode().value(),
                    rse.getStatusCode().value(),
                    null,
                    ErrorEventType.UNKNOWN_ERROR,
                    ErrorSeverity.MEDIUM,
                    rse.getReason(),
                    ex.getClass().getSimpleName()
            );
        }

        return new ErrorContext(
                "B-9999",
                500,
                null,
                ErrorEventType.UNKNOWN_ERROR,
                ErrorSeverity.CRITICAL,
                ex.getMessage(),
                ex.getClass().getSimpleName()
        );
    }
}