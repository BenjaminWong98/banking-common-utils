package com.benjaminwong.portfolio.common.web.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Slf4j
public class WebClientLoggingCustomizer {

    public static ExchangeFilterFunction logRequestAndResponse() {
        return (request, next) -> {
            log.info(">>> [OUTBOUND] {} {}", request.method(), request.url());

            return next.exchange(request)
                    .doOnNext(response -> log.info("<<< [INBOUND] Status: {} for {} {}",
                            response.statusCode(), request.method(), request.url()))
                    .doOnError(error -> log.error("!!! [WEBCLIENT ERROR] {}: {}",
                            request.url(), error.getMessage()));
        };
    }
}