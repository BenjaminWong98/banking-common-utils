# WebFlux shared features: implementation and rollout

This document records the shared-feature refactor, how the banking services adopted it, and how to configure and verify the rollout. For a repository overview and dependency example, see the [README](../README.md).

Each feature is opt-in. Add the Maven dependency under `com.benjaminwong.portfolio`; the banking BOM supplies its version. Feature defaults are shipped with the library and can be overridden in the application's `application.yml` or a profile-specific YAML file.

| Artifact | Feature | Defaults |
| --- | --- | --- |
| `common-core` | `ApiResponse<T>`, `ServiceId`, and domain error contracts | None |
| `common-response-webflux` | REST JSON success envelopes and shared error serialization | `banking-response.yaml` |
| `common-observability` | Micrometer/Brave tracing, W3C propagation, log correlation | `banking-observability.yaml` |
| `common-resilience` | Named reactive circuit breakers, timeouts, and opt-in retries | `banking-resilience.yaml` |
| `common-webflux` | Boot-managed WebFlux codecs and `WebClient.Builder` settings | `banking-webflux.yaml` |

`common-response-webflux` replaces the response parts of `common-web`. Remove the old `common-web`/`common-bootstrap` dependencies and the `banking-platform:` configuration import when migrating.

## Responses

Set `spring.application.name` to a value from `ServiceId`, such as `auth-service`. The service that creates the envelope sets `serviceId`. Use `ForwardedApiException` for a deliberately public downstream error to preserve the downstream HTTP status and `ApiResponse`; when translating a dependency failure, the caller creates its own envelope. Gateways pass through already standardized downstream responses. When adding Spring Security to an application, call `ApiErrorWriter.writeStatus` from its authentication entry point and access-denied handler.

```java
@RawResponse
@GetMapping("/legacy/users")
public Mono<List<UserDto>> listLegacyUsers() {
    return userService.listUsers();
}
```

`@RawResponse` also works at controller class level. It skips success wrapping only. Downloads, streams, Actuator responses, and no-content successes are left intact. An error after a body has committed cannot replace that body. Domain error codes can override `ErrorCode.httpStatus()`.

## Tracing and clients

Inject the Boot-managed `WebClient.Builder` (provided by `common-webflux` or Boot's WebClient starter). The server and client share a trace ID; each span has its own ID. Without an active span, envelope trace fields are `null`. Use Boot's log format or include `%X{traceId}` and `%X{spanId}` in a custom format. Override `management.tracing.sampling.probability` as needed.

The gateway, auth, user, and transaction services use Spring Boot's default Logback configuration. Logs go to the console by default, and `common-observability` supplies the trace and span correlation pattern. The old rolling-file and JSON appenders were removed along with the custom request/response body logging. To enable structured console logging in a deployment profile, set `logging.structured.format.console: ecs` in that profile's YAML. For rolling files, configure `logging.file.name` and `logging.logback.rollingpolicy`.

## Outbound resilience

Configure overrides under `banking.resilience.policies.<name>` and use the same name when calling `ResiliencePolicies`. Use `execute` for writes to get the timeout and circuit breaker without retries. `common-webflux` also disables the Reactor Netty client's implicit transport retry by default. Call `executeIdempotent` only for repeatable operations; it retries timeouts and failures accepted by the supplied predicate, up to YAML `max-attempts` (including the first call).

## Service rollout and verification

- **Gateway:** validates bearer JWTs, formats its own security and upstream connection errors, and preserves responses it forwards from the backend services.
- **Auth:** uses the shared envelope for login and registration. Invalid credentials return HTTP `401` with code `B-1001` and `serviceId: auth-service`.
- **User and transaction:** the user service decodes wrapped responses from `payment-service`. It opts payment-history lookups into retries and submits payment writes without retries.

The rollout was verified on JDK 21: all four services packaged and 11 tests passed. The checks covered selecting the response module by itself, the `@RawResponse` opt-out, auth responses, gateway error forwarding, tracing propagation, and payment retry behavior. Live SQL Server flows were not exercised.

## Local build

From the folder containing the repositories, use JDK 21:

```sh
mvn -f banking-dependencies-bom/pom.xml install
mvn -f banking-parent-pom/pom.xml install
mvn -f banking-common-utils/pom.xml clean install
mvn -f banking-models/pom.xml install
```

Then build any consuming service with `mvn -f <service>/pom.xml package`. For running auth and gateway, set the same `JWT_SECRET` (at least 32 UTF-8 bytes) in both environments. The local demo sends internal payment calls directly to `PAYMENT_SERVICE_URL`; backend service ports should be reachable only from the internal network. Running database-backed flows requires the configured SQL Server and tables.
