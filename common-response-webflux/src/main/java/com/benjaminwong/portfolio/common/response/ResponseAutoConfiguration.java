package com.benjaminwong.portfolio.common.response;

import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.handler.TracingObservationHandler;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.core.env.CompositePropertySource;
import org.springframework.core.env.Environment;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.core.io.support.PropertySourceFactory;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.http.server.reactive.observation.ServerRequestObservationContext;
import org.springframework.web.reactive.accept.RequestedContentTypeResolver;
import org.springframework.web.server.ServerWebExchange;

import java.io.IOException;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@PropertySource(value = "classpath:banking-response.yaml", factory = ResponseAutoConfiguration.YamlSource.class)
public class ResponseAutoConfiguration {
    @Bean
    ApiEnvelope apiEnvelope(Environment environment, ObjectProvider<SpanIdsProvider> tracing) {
        return new ApiEnvelope(environment, tracing.getIfAvailable(() -> exchange -> new SpanIds(null, null)));
    }

    @Bean
    ApiErrorWriter apiErrorWriter(ApiEnvelope envelope, ServerCodecConfigurer codecs) {
        return new ApiErrorWriter(envelope, codecs);
    }

    @Bean
    ApiResultHandler apiResultHandler(ApiEnvelope envelope, ServerCodecConfigurer codecs,
                                      RequestedContentTypeResolver contentTypes) {
        return new ApiResultHandler(envelope, codecs, contentTypes);
    }

    record SpanIds(String traceId, String spanId) {}
    interface SpanIdsProvider {
        SpanIds get(ServerWebExchange exchange);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "io.micrometer.tracing.Tracer")
    static class TracingConfiguration {
        @Bean
        SpanIdsProvider responseSpanIds(ObjectProvider<Tracer> tracers) {
            return exchange -> {
                // The server observation belongs to the exchange even when its span isn't in thread-local scope.
                var span = ServerRequestObservationContext.findCurrent(exchange.getAttributes())
                        .map(observation -> observation.<TracingObservationHandler.TracingContext>get(TracingObservationHandler.TracingContext.class))
                        .map(TracingObservationHandler.TracingContext::getSpan)
                        .orElseGet(() -> {
                            Tracer tracer = tracers.getIfAvailable();
                            return tracer == null ? null : tracer.currentSpan();
                        });
                return span == null ? new SpanIds(null, null) : new SpanIds(span.context().traceId(), span.context().spanId());
            };
        }
    }

    public static class YamlSource implements PropertySourceFactory {
        @Override
        public org.springframework.core.env.PropertySource<?> createPropertySource(String name, EncodedResource resource)
                throws IOException {
            String sourceName = name == null ? resource.getResource().getDescription() : name;
            var source = new CompositePropertySource(sourceName);
            new YamlPropertySourceLoader().load(sourceName, resource.getResource()).forEach(source::addFirstPropertySource);
            return source;
        }
    }
}
