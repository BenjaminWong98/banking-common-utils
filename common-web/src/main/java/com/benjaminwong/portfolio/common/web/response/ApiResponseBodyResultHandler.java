package com.benjaminwong.portfolio.common.web.response;

import io.micrometer.tracing.Tracer;
import org.reactivestreams.Publisher;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.web.reactive.HandlerResult;
import org.springframework.web.reactive.accept.RequestedContentTypeResolver;
import org.springframework.web.reactive.result.method.annotation.ResponseBodyResultHandler;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Order(-1)
public class ApiResponseBodyResultHandler extends ResponseBodyResultHandler implements Ordered {

    private final Tracer tracer;

    public ApiResponseBodyResultHandler(
            ServerCodecConfigurer codecConfigurer,
            RequestedContentTypeResolver resolver,
            Tracer tracer
    ) {
        super(codecConfigurer.getWriters(), resolver);
        this.tracer = tracer;
    }

    @Override
    public boolean supports(HandlerResult result) {
        return super.supports(result);
    }

    @Override
    public Mono<Void> handleResult(ServerWebExchange exchange, HandlerResult result) {

        Object body = result.getReturnValue();

        // =====================================
        // 1. NON JSON → SKIP
        // =====================================
        if (!ResponseWrapperSupport.isJsonResponse(exchange.getRequest())) {
            return super.handleResult(exchange, result);
        }

        // =====================================
        // 2. ALREADY WRAPPED → SKIP
        // =====================================
        if (ResponseWrapperSupport.isAlreadyWrapped(body)) {
            return super.handleResult(exchange, result);
        }

        // =====================================
        // 3. FILE DOWNLOAD → SKIP
        // =====================================
        if (body instanceof Resource) {
            return super.handleResult(exchange, result);
        }

        // =====================================
        // 4. ResponseEntity → WRAP BODY ONLY
        // =====================================
        if (body instanceof ResponseEntity<?> entity) {

            Object wrappedBody = wrapIfNeeded(entity.getBody(), exchange);

            ResponseEntity<?> newEntity = ResponseEntity
                    .status(entity.getStatusCode())
                    .headers(entity.getHeaders())
                    .body(wrappedBody);

            return super.handleResult(exchange, new HandlerResult(
                    result.getHandler(),
                    newEntity,
                    result.getReturnTypeSource()
            ));
        }

        // =====================================
        // 5. MONO → WRAP (SAFE)
        // =====================================
        if (body instanceof Mono<?> mono) {

            return mono
                    .map(value -> wrapIfNeeded(value, exchange))
                    .flatMap(wrapped ->
                            super.handleResult(exchange, new HandlerResult(
                                    result.getHandler(),
                                    wrapped,
                                    result.getReturnTypeSource()
                            ))
                    );
        }

        // =====================================
        // 6. FLUX → DO NOT WRAP (CRITICAL FIX)
        // =====================================
        if (body instanceof Publisher<?>) {
            return super.handleResult(exchange, result);
        }

        // =====================================
        // 7. NORMAL OBJECT
        // =====================================
        Object wrapped = wrapIfNeeded(body, exchange);

        return super.handleResult(exchange, new HandlerResult(
                result.getHandler(),
                wrapped,
                result.getReturnTypeSource()
        ));
    }

    private Object wrapIfNeeded(Object body, ServerWebExchange exchange) {

        if (ResponseWrapperSupport.isAlreadyWrapped(body)) {
            return body;
        }

        return ResponseWrapperSupport.wrapSuccess(
                body,
                tracer,
                exchange.getRequest()
        );
    }
}