package com.benjaminwong.portfolio.common.web.observation;

import com.benjaminwong.portfolio.common.core.base.ServiceId;
import io.github.resilience4j.circuitbreaker.event.CircuitBreakerEvent;
import io.github.resilience4j.retry.event.RetryEvent;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ResilienceObservationHandler {

    private final ObservationRegistry observationRegistry;

    public void handleCircuitBreakerEvent(ServiceId targetService, CircuitBreakerEvent event) {

        Observation observation = Observation.createNotStarted(
                ObservationKeys.RESILIENCE_CIRCUIT_BREAKER,
                observationRegistry
        ).start();

        observation.lowCardinalityKeyValue(ObservationKeys.SERVICE, targetService.name());
        observation.lowCardinalityKeyValue(ObservationKeys.DEPENDENCY_SERVICE, targetService.name());
        observation.lowCardinalityKeyValue("event.type", event.getEventType().name());

        observation.stop();
    }

    public void handleRetryEvent(ServiceId targetService, RetryEvent event) {

        Observation observation = Observation.createNotStarted(
                ObservationKeys.RESILIENCE_RETRY,
                observationRegistry
        ).start();

        observation.lowCardinalityKeyValue(ObservationKeys.SERVICE, targetService.name());
        observation.lowCardinalityKeyValue(ObservationKeys.DEPENDENCY_SERVICE, targetService.name());
        observation.lowCardinalityKeyValue("event.type", event.getEventType().name());
        observation.lowCardinalityKeyValue("retry.attempt", String.valueOf(event.getNumberOfRetryAttempts()));

        observation.stop();
    }
}