package com.benjaminwong.portfolio.common.resilience.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.PropertySource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import com.benjaminwong.portfolio.common.resilience.ResiliencePolicies;

@AutoConfiguration
@EnableConfigurationProperties(ResiliencePolicies.Settings.class)
@PropertySource(value = "classpath:banking-resilience.yaml", factory = ResilienceYamlSource.class)
public class ResilienceConfiguration {
    @Bean
    ResiliencePolicies resiliencePolicies(ResiliencePolicies.Settings settings) {
        return new ResiliencePolicies(settings);
    }
}
