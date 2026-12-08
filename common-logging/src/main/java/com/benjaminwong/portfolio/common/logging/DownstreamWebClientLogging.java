package com.benjaminwong.portfolio.common.logging;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Mono;

@AutoConfiguration
@ConditionalOnClass(name = {"org.springframework.boot.webclient.WebClientCustomizer",
        "org.springframework.web.reactive.function.client.WebClient"})
@ConditionalOnProperty(name = "banking.logging.downstream.enabled", havingValue = "true", matchIfMissing = true)
public class DownstreamWebClientLogging {
    @Bean
    WebClientCustomizer downstreamLoggingCustomizer(
            @Value("${banking.logging.downstream.web-client-logger:banking.http.downstream.webclient}") String logger) {
        return builder -> builder.filter((request, next) -> Mono.defer(() -> {
            long start = System.nanoTime();
            String target = request.attribute(DownstreamLog.TARGET_ATTRIBUTE).map(Object::toString)
                    .orElse(request.url().getHost());
            String route = request.attribute(DownstreamLog.ROUTE_ATTRIBUTE).map(Object::toString).orElse(null);
            String method = request.method().name();
            return Mono.defer(() -> next.exchange(request))
                    .doOnSuccess(response -> DownstreamLog.completed(logger, target, method, route,
                            response == null ? null : response.statusCode().value(), null, false, start))
                    .doOnError(error -> DownstreamLog.completed(logger, target, method, route, null, error, false, start))
                    .doOnCancel(() -> DownstreamLog.completed(logger, target, method, route, null, null, true, start));
        }));
    }
}
