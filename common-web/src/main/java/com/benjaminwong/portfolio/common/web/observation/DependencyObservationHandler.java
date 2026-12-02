package com.benjaminwong.portfolio.common.web.observation;

import io.micrometer.observation.Observation;

public class DependencyObservationHandler {

    public static void tagSuccess(
            Observation obs,
            String service,
            String method,
            String uri,
            int status,
            long latencyMs
    ) {
        obs.lowCardinalityKeyValue(ObservationKeys.DEPENDENCY_SERVICE, service);
        obs.lowCardinalityKeyValue(ObservationKeys.METHOD, method);
        obs.lowCardinalityKeyValue(ObservationKeys.URI, uri);
        obs.lowCardinalityKeyValue(ObservationKeys.STATUS, String.valueOf(status));
        obs.lowCardinalityKeyValue(ObservationKeys.OUTCOME, "SUCCESS");
        obs.lowCardinalityKeyValue(ObservationKeys.LATENCY, String.valueOf(latencyMs));
    }

    public static void tagFailure(
            Observation obs,
            String service,
            String method,
            String uri,
            Throwable ex,
            long latencyMs
    ) {
        obs.lowCardinalityKeyValue(ObservationKeys.DEPENDENCY_SERVICE, service);
        obs.lowCardinalityKeyValue(ObservationKeys.METHOD, method);
        obs.lowCardinalityKeyValue(ObservationKeys.URI, uri);
        obs.lowCardinalityKeyValue(ObservationKeys.OUTCOME, "FAILURE");
        obs.lowCardinalityKeyValue(ObservationKeys.LATENCY, String.valueOf(latencyMs));
        obs.error(ex);
    }
}