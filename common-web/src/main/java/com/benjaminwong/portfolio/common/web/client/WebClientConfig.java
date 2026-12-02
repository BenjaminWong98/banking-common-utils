package com.benjaminwong.portfolio.common.web.client;

import com.benjaminwong.portfolio.common.core.base.ServiceId;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

    @Bean
    public WebClient.Builder webClientBuilder(
            ServiceId currentServiceId,
            ObservationRegistry observationRegistry
    ) {

        return WebClient.builder()
                .observationRegistry(observationRegistry)
                .defaultHeader("X-Origin-Service", currentServiceId.name())
                .filter(WebClientLoggingCustomizer.logRequestAndResponse());
    }
}