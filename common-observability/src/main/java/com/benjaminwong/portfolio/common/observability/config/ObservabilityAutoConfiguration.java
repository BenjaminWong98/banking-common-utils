package com.benjaminwong.portfolio.common.observability.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import reactor.core.publisher.Hooks;

@AutoConfiguration
@ComponentScan(basePackages = "com.benjaminwong.portfolio.common.observability")
public class ObservabilityAutoConfiguration {
    @PostConstruct
    public void init() {
        // Essential 2026 WebFlux logic: Maintains trace IDs across non-blocking threads.
//        Hooks.enableAutomaticContextPropagation();
    }
}