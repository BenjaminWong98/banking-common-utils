package com.benjaminwong.portfolio.common.webflux;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.http.client.autoconfigure.reactive.ClientHttpConnectorBuilderCustomizer;
import org.springframework.boot.http.client.reactive.ReactorClientHttpConnectorBuilder;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class WebFluxClientAutoConfiguration {
    @Bean
    ClientHttpConnectorBuilderCustomizer<ReactorClientHttpConnectorBuilder> bankingTransportRetry(
            @Value("${banking.webflux.transport-retry-enabled}") boolean enabled) {
        return builder -> builder.withHttpClientCustomizer(client -> client.disableRetry(!enabled));
    }
}
