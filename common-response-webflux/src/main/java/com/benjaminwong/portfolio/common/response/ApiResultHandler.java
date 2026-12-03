package com.benjaminwong.portfolio.common.response;

import com.benjaminwong.portfolio.common.core.base.ApiResponse;
import org.springframework.core.ResolvableType;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.io.Resource;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.reactive.HandlerResult;
import org.springframework.web.reactive.accept.RequestedContentTypeResolver;
import org.springframework.web.reactive.result.method.annotation.ResponseBodyResultHandler;
import org.springframework.web.reactive.result.method.annotation.ResponseEntityResultHandler;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.lang.reflect.Method;
import java.util.List;

final class ApiResultHandler extends ResponseBodyResultHandler {
    private final ApiEnvelope envelope;
    private final RequestedContentTypeResolver contentTypes;
    private final ResponseEntityResultHandler entities;

    ApiResultHandler(ApiEnvelope envelope, ServerCodecConfigurer codecs, RequestedContentTypeResolver contentTypes) {
        super(codecs.getWriters(), contentTypes);
        setOrder(-1);
        this.envelope = envelope;
        this.contentTypes = contentTypes;
        this.entities = new ResponseEntityResultHandler(codecs.getWriters(), contentTypes);
    }

    @Override
    public boolean supports(HandlerResult result) {
        return result.getHandler() instanceof HandlerMethod method
                && (AnnotatedElementUtils.hasAnnotation(method.getBeanType(), ResponseBody.class)
                    || AnnotatedElementUtils.hasAnnotation(method.getMethod(), ResponseBody.class))
                && (super.supports(result) || entities.supports(result));
    }

    @Override
    public Mono<Void> handleResult(ServerWebExchange exchange, HandlerResult result) {
        var type = result.getReturnType();
        var adapter = getAdapterRegistry().getAdapter(type.resolve());
        if (adapter != null && adapter.isMultiValue()) {
            return super.handleResult(exchange, result);
        }
        var bodyType = adapter == null ? type : type.getGeneric();
        boolean entity = ResponseEntity.class.isAssignableFrom(bodyType.toClass());
        Object value = result.getReturnValue();
        if (value == null) {
            var status = exchange.getResponse().getStatusCode();
            if (status != null && status.isError()) return Mono.error(new ResponseStatusException(status));
            return delegate(exchange, result, entity);
        }
        Mono<?> single = adapter == null ? Mono.just(value) : Mono.from(adapter.toPublisher(value));
        return single.flatMap(body -> {
            if (body instanceof ProblemDetail problem && problem.getStatus() >= 400) {
                return Mono.error(new ResponseStatusException(org.springframework.http.HttpStatusCode.valueOf(problem.getStatus())));
            }
            if (body instanceof ResponseEntity<?> response) {
                if (response.getStatusCode().isError() && !(response.getBody() instanceof ApiResponse<?>)) {
                    return Mono.error(new ResponseStatusException(response.getStatusCode(), null) {
                        @Override public HttpHeaders getHeaders() { return response.getHeaders(); }
                    });
                }
                var mediaType = response.getHeaders().getContentType();
                if (!response.getStatusCode().is2xxSuccessful() || response.getStatusCode().value() == 204
                        || response.getStatusCode().value() == 205 || response.getBody() == null
                        || response.getHeaders().containsHeader(HttpHeaders.CONTENT_DISPOSITION)
                        || (mediaType != null && !json(mediaType))
                        || !wrap(exchange, result, bodyType.getGeneric()) || special(response.getBody().getClass())) {
                    return delegate(exchange, resolved(result, body), true);
                }
                exchange.getResponse().setStatusCode(response.getStatusCode());
                exchange.getResponse().getHeaders().putAll(response.getHeaders());
                exchange.getResponse().getHeaders().remove(HttpHeaders.CONTENT_LENGTH);
                return writeEnvelope(exchange, response.getBody());
            }
            var status = exchange.getResponse().getStatusCode();
            if (status != null && status.isError() && !(body instanceof ApiResponse<?>)) {
                return Mono.error(new ResponseStatusException(status));
            }
            if ((status != null && (!status.is2xxSuccessful() || status.value() == 204 || status.value() == 205))
                    || special(body.getClass()) || !wrap(exchange, result, bodyType)) {
                return delegate(exchange, resolved(result, body), false);
            }
            return writeEnvelope(exchange, body);
        }).then(Mono.defer(() -> {
            var status = exchange.getResponse().getStatusCode();
            if (status != null && status.isError() && !exchange.getResponse().isCommitted()) {
                return Mono.error(new ResponseStatusException(status));
            }
            return Mono.empty();
        }));
    }

    private HandlerResult resolved(HandlerResult result, Object body) {
        boolean reactive = getAdapterRegistry().getAdapter(result.getReturnType().resolve()) != null;
        return new HandlerResult(result.getHandler(), reactive ? Mono.just(body) : body,
                result.getReturnTypeSource(), result.getBindingContext());
    }

    private Mono<Void> delegate(ServerWebExchange exchange, HandlerResult result, boolean entity) {
        return entity ? entities.handleResult(exchange, result) : super.handleResult(exchange, result);
    }

    private Mono<Void> writeEnvelope(ServerWebExchange exchange, Object body) {
        return writeBody(envelope.success(exchange, body), new MethodParameter(ENVELOPE_TYPE, -1), exchange);
    }

    private boolean wrap(ServerWebExchange exchange, HandlerResult result, ResolvableType type) {
        var method = (HandlerMethod) result.getHandler();
        var headers = exchange.getResponse().getHeaders();
        if (AnnotatedElementUtils.hasAnnotation(method.getMethod(), RawResponse.class)
                || AnnotatedElementUtils.hasAnnotation(method.getBeanType(), RawResponse.class)
                || HttpMethod.HEAD.equals(exchange.getRequest().getMethod())
                || headers.containsHeader(HttpHeaders.CONTENT_DISPOSITION) || special(type.toClass())) {
            return false;
        }
        if (headers.getContentType() != null && !json(headers.getContentType())) {
            return false;
        }
        Object producible = exchange.getAttribute(org.springframework.web.reactive.HandlerMapping.PRODUCIBLE_MEDIA_TYPES_ATTRIBUTE);
        if (producible instanceof java.util.Set<?> types && types.stream().noneMatch(it -> json((MediaType) it))) {
            return false;
        }
        List<MediaType> requested = contentTypes.resolveMediaTypes(exchange);
        return requested.isEmpty() || requested.stream().anyMatch(typeRequested -> typeRequested.getQualityValue() > 0 && json(typeRequested));
    }

    private static boolean json(MediaType type) {
        return type.isCompatibleWith(MediaType.APPLICATION_JSON)
                || ("application".equals(type.getType()) && type.getSubtype().endsWith("+json"));
    }

    private static boolean special(Class<?> type) {
        return ApiResponse.class.isAssignableFrom(type) || Resource.class.isAssignableFrom(type)
                || DataBuffer.class.isAssignableFrom(type) || ServerSentEvent.class.isAssignableFrom(type)
                || org.reactivestreams.Publisher.class.isAssignableFrom(type)
                || HttpEntity.class.isAssignableFrom(type) || ProblemDetail.class.isAssignableFrom(type)
                || type == byte[].class || type == Void.class || type == void.class;
    }

    private static final Method ENVELOPE_TYPE;
    static {
        try {
            ENVELOPE_TYPE = ApiResultHandler.class.getDeclaredMethod("envelopeType");
        } catch (NoSuchMethodException ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    @SuppressWarnings("unused")
    private ApiResponse<?> envelopeType() { return null; }
}
