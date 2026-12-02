package com.benjaminwong.portfolio.common.web.config;

import com.benjaminwong.portfolio.common.web.response.ApiResponseBodyResultHandler;
import io.micrometer.tracing.Tracer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.web.reactive.accept.RequestedContentTypeResolver;

@AutoConfiguration
@ComponentScan(basePackages = "com.benjaminwong.portfolio.common.web")
public class WebConfiguration {

    @Bean
    public ApiResponseBodyResultHandler apiResponseBodyResultHandler(
            ServerCodecConfigurer codecConfigurer,
            RequestedContentTypeResolver resolver,
            Tracer tracer
    ) {
        return new ApiResponseBodyResultHandler(codecConfigurer, resolver, tracer);
    }
}