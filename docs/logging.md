# Shared logging

`common-logging` loads shared YAML defaults before Spring Boot initializes its `banking-logback-spring.xml`. The gateway, auth, user, and transaction services include the module. Logging works independently of `common-observability`; when tracing is enabled, text and JSON logs include trace and span MDC fields when present.

| Setting | Default | `container` profile |
| --- | --- | --- |
| Root log level | `INFO` | `INFO` |
| Console | Readable text | Logstash-format JSON |
| Application file | `logs/<service-name>.log` relative to the working directory | `/var/log/banking/<service-name>.log` |
| Downstream file | `logs/<service-name>-downstream.log` | `/var/log/banking/<service-name>-downstream.log` |
| File format | Readable text | Readable text |
| Archives | Daily or at 25 MB, compressed as `.gz`; up to 14 days of history and a 1 GB archive cap | Same |

Each event is written to one readable file and emitted once on the console by default. File appenders write synchronously and flush immediately, without a background logging queue. Flush makes entries available to readers promptly; it does not force the filesystem to persist them on disk before a sudden node failure.

## Downstream events

Gateway HTTP proxy attempts (`banking.http.downstream.gateway`) and Boot-managed WebClient exchanges (`banking.http.downstream.webclient`) are logged on response headers, transport failure, or cancellation. Timing covers the exchange up to headers, not consumption of the response body. Retries that re-enter these hooks log another event. Gateway requests rejected before routing are not downstream events. Events carry target, method, duration, and status or failure when available. They omit headers, query strings, and bodies. WebClient callers can set the safe target and route template with `DownstreamLog.TARGET_ATTRIBUTE` and `ROUTE_ATTRIBUTE`; otherwise the host is used and the route is omitted.

## Override settings per service

No logging arguments, VM options, or environment variables are required when starting from an IDE or shell. The shared YAML resolves `${spring.application.name:application}` from the name already packaged in the service's `application.yml`, falling back to `application` if no name is configured. The container profile uses the same name for the JSON `service` field.

## Logging recipes

Put a recipe in the service's `application.yml` to apply it everywhere, or in `application-<profile>.yml` to apply it only for that profile. Merge the example keys into any existing `logging` or `banking.logging` blocks. Services that omit these settings still use the shared defaults.

### 1. Give one `@Slf4j` class a Redis file

Add this to the user service's `application.yml`. Replace the example class name with the fully qualified name of your class; Lombok uses that name for its `log` field by default.

```yaml
logging:
  level:
    com.example.user.cache.RedisCacheClient: DEBUG
banking:
  logging:
    routes:
      '[com.example.user.cache.RedisCacheClient]': redis
    categories:
      redis:
        max-history: 7
```

The level enables `DEBUG` for that class. The route sends its logs to `logs/user-service-redis.log`, and the category override keeps seven days of Redis archives. The route alone is enough if you don't need a different log level or retention. With the `container` profile, the readable file is `/var/log/banking/user-service-redis.log`, and the same events appear once on JSON stdout with `"category": "redis"`.

### 2. Give a whole package one file

Use the package name in the service YAML to route its classes and subpackages to the same file:

```yaml
banking:
  logging:
    routes:
      '[com.example.user.cache]': redis
```

All matching loggers share the Redis file. A more specific class rule takes precedence over the package rule. To make a route a default for every consuming service, put it in the shared `banking-logging.yaml` instead. The module opens a file for each configured category at startup.

### 3. Send only selected statements from a class to another file

Keep `@Slf4j` for regular messages and use a dedicated logger for events you want to split out:

```java
private static final Logger CACHE_MISS = LoggerFactory.getLogger("banking.cache.miss");

// Inside your method:
log.debug("Cache lookup started");
CACHE_MISS.info("Cache miss");
```

Then route that logger in the service YAML:

```yaml
banking:
  logging:
    routes:
      '[banking.cache.miss]': cache-miss
```

Only events emitted through `CACHE_MISS` go to `logs/user-service-cache-miss.log`. Messages from the class's ordinary `log` field keep their existing route. Routing uses the logger name, regardless of the message text or level. A route classifies events you already emit; it does not instrument a cache or collect host metrics by itself.

### 4. Replace one inherited route

The [user service's `application-local.yml`](../../banking-user-service/src/main/resources/application-local.yml) is the working example. Start it with `--spring.profiles.active=local` to try this override:

```yaml
banking:
  logging:
    routes:
      '[banking.http.downstream.webclient]': application
logging:
  file:
    name: logs/user-local.log
```

WebClient events now go to `logs/user-local.log` **instead of** the downstream file, and still appear once on stdout under `application`. Other routes stay in place. Use bracketed keys to preserve the exact logger name. Rules merge by logger name, and `application` is the fallback for unmatched loggers.

### 5. Customize one category's file, archives, or outputs

For a `redis` category that already has a route, put the settings you want to change under `categories.redis`. For a local-only file layout, put the override in `application-local.yml`:

```yaml
banking:
  logging:
    categories:
      redis:
        file-name: logs/cache-operations.log
        file-name-pattern: 'logs/archive/cache-%d{yyyy-MM-dd}.%i.log.gz'
        max-history: 7
```

The active file is `logs/cache-operations.log`; an archive could be `logs/archive/cache-2026-12-08.0.log.gz`. `%d` sets the date, `%i` distinguishes multiple rollovers on that date, and `.gz` compresses archives. Keep both `%d` and `%i` for daily-and-size-based rotation. For stdout-only output, set `file-enabled: false`; for file-only output, set `console-enabled: false`. Leave both enabled to keep a readable file and send the same event to Logstash through container stdout.

An explicit path in base YAML also overrides the container defaults. Omit both path settings if you want the file and archives to follow the built-in profile directory automatically. Category names use lowercase letters, digits, and hyphens, starting with a letter.

## Configuration reference

| Setting | Override |
| --- | --- |
| Levels | `logging.level.root` or `logging.level.<logger>` |
| Application filename, text format, retention | `logging.file.name`, `logging.pattern.file`, `logging.logback.rollingpolicy.*` |
| Directory for default file paths | `banking.logging.directory` |
| Category-specific file settings | `banking.logging.categories.<name>` with `file-name`, `pattern`, `file-name-pattern`, `max-file-size`, `max-history`, `total-size-cap`, `clean-history-on-start`, or `threshold` |
| Enable capture or individual outputs | `banking.logging.downstream.enabled` controls HTTP capture; set `file-enabled` or `console-enabled` under `banking.logging.categories.<name>` to control a category's outputs |
| Console format | `logging.pattern.console` for text; `logging.structured.format.console` (`text`, `logstash`, `ecs`, or `gelf`) |

Archive names follow their active files unless overridden. Existing file settings under `banking.logging.application` and `banking.logging.downstream` still work; prefer `banking.logging.categories.<name>` for new overrides. `logging.config` can replace the whole shared layout; a replacement XML is responsible for preserving the required readable files and console output.

## Kubernetes and Logstash

Set `--spring.profiles.active=container` in the workload's startup arguments (or add `container` to its existing profile list). The shared module supplies the file location and JSON format without a service-specific `application-container.yml`. Have the cluster collector ship **stdout only** to avoid ingesting both copies. Logstash-format JSON is an output format; the application does not send logs to Logstash itself.

Use the user service's `local` example only for local runs: its explicit `logs/user-local.log` path takes precedence over the shared container path. To apply a routing override in Docker, put the routing rule in the service's base or container YAML without copying the local file path.

To retain readable logs through Pod replacement, mount a writable persistent volume claim at `/var/log/banking` (or at your configured directory). For multiple replicas, use a StatefulSet with one retained claim per replica so each Pod rotates its own files. Size claims for the active file and retained archives. Pod replacement can reuse the claim; deleting the claim can remove the data, depending on the storage reclaim policy.
