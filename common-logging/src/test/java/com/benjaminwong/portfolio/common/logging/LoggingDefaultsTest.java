package com.benjaminwong.portfolio.common.logging;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.logging.LoggingSystemProperty;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class LoggingDefaultsTest {
    @TempDir Path logs;
    private final Map<String, String> originalLoggingProperties = new HashMap<>();

    @BeforeEach
    void rememberLoggingProperties() {
        for (var property : LoggingSystemProperty.values()) {
            String name = property.getEnvironmentVariableName();
            originalLoggingProperties.put(name, System.getProperty(name));
        }
        for (String setting : List.of("FILE_NAME_PATTERN", "MAX_FILE_SIZE", "MAX_HISTORY", "TOTAL_SIZE_CAP")) {
            String name = "LOGBACK_ROLLINGPOLICY_" + setting;
            originalLoggingProperties.put(name, System.getProperty(name));
        }
    }

    @Test
    void logsEachWebClientAttemptOnceWithoutLoggingTheRequestUri(CapturedOutput output) throws IOException {
        try (var context = start("container", "application.log")) {
            var builder = WebClient.builder().exchangeFunction(request -> request.url().getPath().endsWith("failure")
                    ? Mono.error(new IllegalStateException("private failure detail"))
                    : Mono.just(ClientResponse.create(HttpStatus.OK).build()));
            new DownstreamWebClientLogging().downstreamLoggingCustomizer("banking.http.downstream.webclient").customize(builder);
            var client = builder.build();
            client.get().uri("https://example.test/items/private-value?secret=hidden")
                    .attribute(DownstreamLog.TARGET_ATTRIBUTE, "payment-service")
                    .attribute(DownstreamLog.ROUTE_ATTRIBUTE, "/items/{id}")
                    .retrieve().toBodilessEntity().block();
            client.get().uri("https://example.test/failure")
                    .retrieve().toBodilessEntity().onErrorResume(error -> Mono.empty()).block();

            String application = Files.readString(logs.resolve("application.log"));
            assertThat(application.lines().filter(line -> line.contains("Downstream HTTP attempt completed"))).hasSize(2);
            assertThat(application).contains("status=\"200\"", "/items/{id}", "payment-service", "failure=")
                    .doesNotContain("private-value", "secret=hidden", "private failure detail");
            assertThat(Files.readString(logs.resolve("downstream.log"))).doesNotContain("Downstream HTTP attempt completed");
            var events = output.getOut().lines().filter(line -> line.contains("Downstream HTTP attempt completed")).toList();
            assertThat(events).hasSize(2).allSatisfy(line ->
                    assertThat(JsonPath.parse(line).<String>read("$.category")).isEqualTo("application"));
        }
    }

    @AfterEach
    void releaseLogFiles() {
        LoggingSystem.get(getClass().getClassLoader()).cleanUp();
        ((LoggerContext) LoggerFactory.getILoggerFactory()).reset();
        originalLoggingProperties.forEach((name, value) -> {
            if (value == null) System.clearProperty(name);
            else System.setProperty(name, value);
        });
    }

    @Test
    void defaultProfileWritesReadableConsoleAndServiceNamedFile(CapturedOutput output) throws IOException {
        try (var context = start("default", "logging-test.log")) {
            LoggerFactory.getLogger(getClass()).info("readable-default-event");

            assertThat(output.getOut()).contains("INFO", "readable-default-event").doesNotContain("\"@timestamp\"");
            assertThat(Files.readString(logs.resolve("logging-test.log")))
                    .contains("INFO", "readable-default-event").doesNotContain("\"@timestamp\"");
            var loggerContext = (LoggerContext) LoggerFactory.getILoggerFactory();
            var routing = (CategoryAppender) loggerContext.getLogger("ROOT").getAppender("ROUTING");
            var fileAppender = (RollingFileAppender<?>) routing.getAppender("APPLICATION_FILE");
            var policy = (SizeAndTimeBasedRollingPolicy<?>) fileAppender.getRollingPolicy();
            assertThat(policy.getFileNamePattern().replace('\\', '/'))
                    .endsWith("/logging-test.log.%d{yyyy-MM-dd}.%i.gz");
            assertThat(context.getEnvironment().getProperty("logging.logback.rollingpolicy.max-history")).isEqualTo("14");
            assertThat(context.getEnvironment().getProperty("logging.logback.rollingpolicy.max-file-size")).isEqualTo("25MB");
            assertThat(context.getEnvironment().getProperty("logging.logback.rollingpolicy.total-size-cap")).isEqualTo("1GB");
        }
    }

    @Test
    void containerWritesLogstashConsoleAndTextFileWithServiceOverrides(CapturedOutput output) throws IOException {
        try (var context = start("container", "custom.log");
             var trace = MDC.putCloseable("traceId", "example-trace");
             var span = MDC.putCloseable("spanId", "example-span")) {
            LoggerFactory.getLogger(getClass()).debug("container-debug-event");
            LoggerFactory.getLogger("other.package").info("hidden-root-event");
            LoggerFactory.getLogger("banking.http.downstream.webclient").warn("rerouted-event");
            LoggerFactory.getLogger("banking.http.downstream.gateway").warn("default-route-event");
            LoggerFactory.getLogger("banking.redis.client").warn("redis-category-event");

            String json = output.getOut().lines().filter(line -> line.contains("container-debug-event"))
                    .findFirst().orElseThrow();
            var event = JsonPath.parse(json);
            assertThat(event.<String>read("$.level")).isEqualTo("DEBUG");
            assertThat(event.<String>read("$.service")).isEqualTo("logging-test");
            assertThat(event.<String>read("$.traceId")).isEqualTo("example-trace");
            assertThat(event.<String>read("$.spanId")).isEqualTo("example-span");
            assertThat(output.getOut()).doesNotContain("hidden-root-event");
            assertThat(Files.readString(logs.resolve("custom.log"))).contains("DEBUG", "container-debug-event")
                    .doesNotContain("\"@timestamp\"", "hidden-root-event");
            String application = Files.readString(logs.resolve("custom.log"));
            String downstream = Files.readString(logs.resolve("downstream.log"));
            assertThat(application).contains("rerouted-event").doesNotContain("default-route-event", "redis-category-event");
            assertThat(downstream).contains("default-route-event").doesNotContain("rerouted-event", "redis-category-event");
            assertThat(Files.readString(logs.resolve("logging-test-redis.log")))
                    .contains("redis-category-event").doesNotContain("\"@timestamp\"");
            assertCategory(output, "rerouted-event", "application");
            assertCategory(output, "default-route-event", "downstream");
            assertCategory(output, "redis-category-event", "redis");
            assertThat(context.getEnvironment().getProperty("logging.logback.rollingpolicy.max-history")).isEqualTo("7");
        }
    }

    private void assertCategory(CapturedOutput output, String message, String category) {
        var matches = output.getOut().lines().filter(line -> line.contains(message)).toList();
        assertThat(matches).hasSize(1);
        assertThat(JsonPath.parse(matches.getFirst()).<String>read("$.category")).isEqualTo(category);
    }

    private ConfigurableApplicationContext start(String profile, String filename) {
        var application = new SpringApplication(TestApplication.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        return application.run("--spring.config.name=logging-test",
                "--spring.profiles.active=" + profile,
                "--banking.logging.directory=" + logs.toString().replace('\\', '/'),
                "--logging.file.name=" + logs.resolve(filename).toString().replace('\\', '/'),
                "--banking.logging.downstream.file-name=" + logs.resolve("downstream.log").toString().replace('\\', '/'));
    }

    @Configuration(proxyBeanMethods = false)
    static class TestApplication {}
}
