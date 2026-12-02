package com.benjaminwong.portfolio.common.bootstrap;

import org.springframework.boot.context.config.ConfigDataResource;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

@Getter
@ToString
@EqualsAndHashCode(callSuper = false)
public class BankingConfigResource extends ConfigDataResource {
    private final String location;

    public BankingConfigResource(String location) {
        this.location = location;
    }
}