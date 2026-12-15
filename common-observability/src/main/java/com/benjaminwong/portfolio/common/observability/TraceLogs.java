package com.benjaminwong.portfolio.common.observability;

import io.micrometer.observation.Observation;
import io.micrometer.observation.contextpropagation.ObservationThreadLocalAccessor;
import org.slf4j.Logger;
import org.slf4j.event.Level;
import reactor.core.publisher.Mono;

/**
 * Emits log statements with the tracing observation restored from the current
 * Reactor context.
 *
 * <p>Reactor automatic context propagation does not always restore the
 * observation scope (and therefore the trace/span MDC entries) on every thread,
 * for example on {@code reactor-http-nio-*} when a {@code WebClient} response is
 * delivered. Logging through this helper opens the observation scope explicitly
 * for the duration of the log statement.</p>
 */
public final class TraceLogs {

    private TraceLogs() {
    }

    public static Mono<Void> info(Logger logger, String message, Object... args) {
        return log(logger, Level.INFO, message, args);
    }

    public static Mono<Void> warn(Logger logger, String message, Object... args) {
        return log(logger, Level.WARN, message, args);
    }

    public static Mono<Void> error(Logger logger, String message, Object... args) {
        return log(logger, Level.ERROR, message, args);
    }

    public static Mono<Void> debug(Logger logger, String message, Object... args) {
        return log(logger, Level.DEBUG, message, args);
    }

    public static Mono<Void> log(Logger logger, Level level, String message, Object... args) {
        return Mono.deferContextual(context -> {
            Observation observation = context.getOrDefault(ObservationThreadLocalAccessor.KEY, null);
            if (observation == null) {
                emit(logger, level, message, args);
                return Mono.empty();
            }
            try (Observation.Scope ignored = observation.openScope()) {
                emit(logger, level, message, args);
            }
            return Mono.empty();
        });
    }

    private static void emit(Logger logger, Level level, String message, Object... args) {
        switch (level) {
            case TRACE -> logger.trace(message, args);
            case DEBUG -> logger.debug(message, args);
            case WARN -> logger.warn(message, args);
            case ERROR -> logger.error(message, args);
            default -> logger.info(message, args);
        }
    }
}
