# Banking Common Utils

Banking Common Utils is a collection of reusable Spring Boot libraries for the banking microservices. It gives the gateway and backend services a consistent API response format, correlated logs, and shared defaults for reactive HTTP calls. It is a library repository; it does not run as a service on its own.

Each feature is opt-in. A service can use the response format without enabling tracing or resilience, or use tracing without changing its API responses. Feature defaults are shipped as YAML and can be overridden in the consuming service's `application.yml` or a profile-specific YAML file.

## Modules

| Maven artifact | What it provides |
| --- | --- |
| `common-core` | The `ApiResponse<T>` record, `ServiceId`, and shared error contracts. Use this alone if you want the response contract without automatic wrapping. |
| `common-response-webflux` | Wraps ordinary JSON success responses and standardizes API errors. The service that creates the envelope sets `serviceId`. Add `@RawResponse` to a controller method or class to leave its success body unchanged; its errors still use the standard format. |
| `common-observability` | Adds trace and span IDs to WebFlux logs and propagates W3C trace context across service calls. The trace ID stays the same across services; each span has its own ID. |
| `common-logging` | Sets overridable Logback defaults for levels, readable rolling files, and Logstash-format console output in containers. See the [logging guide](docs/logging.md). |
| `common-resilience` | Provides named timeouts, circuit breakers, and opt-in retries for outbound calls. |
| `common-webflux` | Provides shared WebFlux codec and HTTP client settings through Spring Boot's configured `WebClient.Builder`. |

## Use in a service

Add the dependencies for the features you need. For example, to enable the standard API response format:

```xml
<dependency>
    <groupId>com.benjaminwong.portfolio</groupId>
    <artifactId>common-response-webflux</artifactId>
</dependency>
```

The banking parent POM imports the banking BOM, which manages the module versions. To identify the service in responses, set `spring.application.name` to a value from `ServiceId`, such as `auth-service` or `payment-service`.

## Build

The libraries target **Java 21** and **Spring Boot 4.0.5**. Install the banking BOM first, then the banking parent POM, or resolve both from your Maven repository. Run `mvn clean install` from this repository to build, test, and install the shared modules locally. No database or running backend service is required for this library build.

See [WebFlux shared features: implementation and rollout](docs/webflux-feature-rollout.md) for what changed, migration notes, configuration examples, and verification details.
