package com.benjaminwong.portfolio.common.resilience.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.ComponentScan;

/**
 * Anchor for Resilience Auto-Configuration.
 * This class triggers a scan of the resilience module.
 * It leaves Registry beans to be auto-created by Spring Boot
 * based on the properties in common-bootstrap.
 */
@AutoConfiguration
@ComponentScan(basePackages = "com.benjaminwong.portfolio.common.resilience")
public class ResilienceConfiguration {
}