package com.benjaminwong.portfolio.common.bootstrap;

import org.springframework.boot.context.config.ConfigData;
import org.springframework.boot.context.config.ConfigDataLoader;
import org.springframework.boot.context.config.ConfigDataLoaderContext;
import org.springframework.boot.context.config.ConfigDataResourceNotFoundException;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.List;

public class BankingConfigDataLoader implements ConfigDataLoader<BankingConfigResource> {

    private final YamlPropertySourceLoader yamlLoader = new YamlPropertySourceLoader();

    @Override
    public ConfigData load(ConfigDataLoaderContext context, BankingConfigResource resource)
            throws IOException, ConfigDataResourceNotFoundException {

        ClassPathResource path = new ClassPathResource(resource.getLocation());

        if (!path.exists()) {
            throw new ConfigDataResourceNotFoundException(resource);
        }

        try {
            List<PropertySource<?>> propertySources = yamlLoader.load(resource.getLocation(), path);
            return new ConfigData(propertySources);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load config from " + resource.getLocation(), e);
        }
    }
}