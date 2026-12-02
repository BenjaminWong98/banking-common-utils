package com.benjaminwong.portfolio.common.bootstrap;

import org.springframework.boot.context.config.ConfigDataLocation;
import org.springframework.boot.context.config.ConfigDataLocationResolver;
import org.springframework.boot.context.config.ConfigDataLocationResolverContext;
import java.util.Arrays;
import java.util.List;

public class BankingConfigDataResolver implements ConfigDataLocationResolver<BankingConfigResource> {

    private static final String PREFIX = "banking-platform:";

    @Override
    public boolean isResolvable(ConfigDataLocationResolverContext context, ConfigDataLocation location) {
        return location.hasPrefix(PREFIX);
    }

    @Override
    public List<BankingConfigResource> resolve(ConfigDataLocationResolverContext context, ConfigDataLocation location) {
        return Arrays.asList(
                new BankingConfigResource("banking-defaults.yml"),
                new BankingConfigResource("common-observability.yml")
        );
    }
}