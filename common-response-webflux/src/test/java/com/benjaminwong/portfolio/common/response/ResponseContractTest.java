package com.benjaminwong.portfolio.common.response;

import com.benjaminwong.portfolio.common.core.base.ApiResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = ResponseContractTest.App.class, properties = {
        "spring.application.name=auth-service", "banking.response.success-code=OK"})
class ResponseContractTest {
    @Autowired ApplicationContext context;
    @Autowired Endpoints endpoints;
    WebTestClient client;

    @BeforeEach void bind() { client = WebTestClient.bindToApplicationContext(context).build(); }

    @Test void wrapsSuccessWithoutOtherFeaturesAndHonorsOverrides() {
        client.get().uri("/success").exchange().expectStatus().isCreated().expectHeader().valueEquals("X-Test", "preserved")
                .expectBody().jsonPath("$.code").isEqualTo("OK").jsonPath("$.serviceId").isEqualTo("auth-service")
                .jsonPath("$.traceId").hasJsonPath().jsonPath("$.traceId").doesNotExist()
                .jsonPath("$.data.value").isEqualTo("wrapped");
    }

    @Test void rawSuccessSubscribesOnlyOnceAndRawErrorsAreWrapped() {
        client.get().uri("/raw").exchange().expectStatus().isOk().expectBody().jsonPath("$.value").isEqualTo("raw");
        assertThat(endpoints.rawSubscriptions.get()).isEqualTo(1);
        client.get().uri("/raw-error").exchange().expectStatus().isBadRequest()
                .expectBody().jsonPath("$.code").isEqualTo("HTTP-400");
    }

    @Test void preservesFrameworkHeadersAndForwardedOrigin() {
        client.post().uri("/success").exchange().expectStatus().isEqualTo(405)
                .expectHeader().exists("Allow").expectBody().jsonPath("$.code").isEqualTo("HTTP-405");
        client.get().uri("/missing").exchange().expectStatus().isNotFound()
                .expectBody().jsonPath("$.code").isEqualTo("HTTP-404");
        client.get().uri("/forward").exchange().expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.serviceId").isEqualTo("payment-service")
                .jsonPath("$.spanId").isEqualTo("downstream-span").jsonPath("$.path").isEqualTo("/payment");
        client.get().uri("/empty").exchange().expectStatus().isNoContent().expectBody().isEmpty();
    }

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import(Endpoints.class)
    static class App {}

    @RestController
    static class Endpoints {
        final AtomicInteger rawSubscriptions = new AtomicInteger();

        @GetMapping("/success") Mono<ResponseEntity<Map<String, String>>> success() {
            return Mono.just(ResponseEntity.status(HttpStatus.CREATED).header("X-Test", "preserved").body(Map.of("value", "wrapped")));
        }

        @RawResponse @GetMapping("/raw") Mono<Map<String, String>> raw() {
            return Mono.fromSupplier(() -> { rawSubscriptions.incrementAndGet(); return Map.of("value", "raw"); });
        }

        @RawResponse @GetMapping("/raw-error") Mono<String> rawError() {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST));
        }

        @GetMapping("/forward") Mono<String> forward() {
            return Mono.error(new ForwardedApiException(HttpStatus.CONFLICT,
                    new ApiResponse<>(Instant.EPOCH, "payment-service", "trace", "downstream-span", "P-1", "Conflict", "/payment", null)));
        }

        @GetMapping("/empty") ResponseEntity<Void> empty() { return ResponseEntity.noContent().build(); }
    }
}
