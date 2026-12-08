package com.benjaminwong.portfolio.common.logging;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Properties;

public final class LoggingDefaults implements EnvironmentPostProcessor, Ordered {
    @Override
    public int getOrder() {
        return ConfigDataEnvironmentPostProcessor.ORDER + 1;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        // Service config and active profiles are known; Logback has yet to initialize.
        if (environment.acceptsProfiles(Profiles.of("container"))) {
            addDefaults(environment, "banking-logging-container");
        }
        addDefaults(environment, "banking-logging");
        if (!"classpath:banking-logback-spring.xml".equals(environment.getProperty("logging.config"))) {
            return;
        }
        var routes = Binder.get(environment).bind("banking.logging.routes", Bindable.mapOf(String.class, String.class))
                .orElseGet(Map::of);
        var settings = new Properties();
        var categories = new LinkedHashSet<String>();
        categories.add("application");
        routes.forEach((logger, category) -> {
            if (!category.matches("[a-z][a-z0-9-]*")) {
                throw new IllegalArgumentException("Invalid log category for " + logger + ": " + category);
            }
            settings.setProperty("route." + logger, category);
            categories.add(category);
        });
        String directory = environment.getRequiredProperty("banking.logging.directory");
        String service = environment.getProperty("spring.application.name", "application");
        for (String category : categories) {
            boolean applicationCategory = "application".equals(category);
            String prefix = "banking.logging.categories." + category + ".";
            String legacy = "banking.logging." + category + ".";
            String file = setting(environment, prefix, legacy, "file-name", applicationCategory
                    ? environment.getRequiredProperty("logging.file.name") : directory + "/" + service + "-" + category + ".log");
            String rolling = "logging.logback.rollingpolicy.";
            var defaults = Map.of(
                    "file-name", file,
                    "file-name-pattern", applicationCategory ? environment.getProperty(rolling + "file-name-pattern", archive(file)) : archive(file),
                    "file-enabled", "true", "console-enabled", "true",
                    "pattern", environment.getRequiredProperty("logging.pattern.file"),
                    "threshold", environment.getProperty("logging.threshold.file", "TRACE"),
                    "max-file-size", environment.getRequiredProperty(rolling + "max-file-size"),
                    "max-history", environment.getRequiredProperty(rolling + "max-history"),
                    "total-size-cap", environment.getRequiredProperty(rolling + "total-size-cap"),
                    "clean-history-on-start", environment.getProperty(rolling + "clean-history-on-start", "false"));
            defaults.forEach((key, value) -> settings.setProperty("category." + category + "." + key,
                    setting(environment, prefix, legacy, key, value)));
        }
        // Pack the resolved settings for early Logback initialization without global state or temporary files.
        var serialized = new StringWriter();
        try {
            settings.store(serialized, null);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        environment.getPropertySources().addFirst(new MapPropertySource("banking-logging-resolved-settings",
                Map.of("banking.logging.internal.settings", Base64.getEncoder().encodeToString(
                        serialized.toString().getBytes(StandardCharsets.UTF_8)))));
    }

    private String archive(String file) {
        return file + ".%d{yyyy-MM-dd}.%i.gz";
    }

    private String setting(ConfigurableEnvironment environment, String prefix, String legacy, String key, String fallback) {
        return environment.getProperty(prefix + key, environment.getProperty(legacy + key, fallback));
    }

    private void addDefaults(ConfigurableEnvironment environment, String name) {
        try {
            new YamlPropertySourceLoader().load(name, new ClassPathResource(name + ".yaml"))
                    .forEach(environment.getPropertySources()::addLast);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
