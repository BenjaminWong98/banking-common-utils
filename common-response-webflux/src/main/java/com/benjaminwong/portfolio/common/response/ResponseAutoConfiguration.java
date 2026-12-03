package com.benjaminwong.portfolio.common.response;

import io.micrometer.tracing.Tracer;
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
import org.springframework.web.reactive.accept.RequestedContentTypeResolver;

import java.io.IOException;
import java.util.function.Supplier;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@PropertySource(value = "classpath:banking-response.yaml", factory = ResponseAutoConfiguration.YamlSource.class)
public class ResponseAutoConfiguration {
    @Bean
    ApiEnvelope apiEnvelope(Environment environment, ObjectProvider<SpanIdsProvider> tracing) {
        return new ApiEnvelope(environment, tracing.getIfAvailable(() -> () -> new SpanIds(null, null)));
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
    interface SpanIdsProvider extends Supplier<SpanIds> {}

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "io.micrometer.tracing.Tracer")
    static class TracingConfiguration {
        @Bean
        SpanIdsProvider responseSpanIds(ObjectProvider<Tracer> tracers) {
            return () -> {
                Tracer tracer = tracers.getIfAvailable();
                var span = tracer == null ? null : tracer.currentSpan();
                return span == null ? new SpanIds(null, null)
                        : new SpanIds(span.context().traceId(), span.context().spanId());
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
