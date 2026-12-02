package com.benjaminwong.portfolio.common.bootstrap;

import com.benjaminwong.portfolio.common.core.base.ServiceId;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

@Slf4j
@AutoConfiguration
public class BankingBootstrapConfiguration {

    @Bean
    public ServiceId currentServiceId(Environment env) {
        String appName = env.getProperty("spring.application.name");
        ServiceId id = ServiceId.fromValue(appName);

        if (id == ServiceId.UNKNOWN_SERVICE) {
            log.warn("Identity Warning: Service name '{}' not recognized. Identity set to UNKNOWN.", appName);
        }

        return id;
    }
}