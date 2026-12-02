package com.benjaminwong.portfolio.common.web.observation;

public final class ObservationKeys {

    private ObservationKeys() {}

    // ===== Common =====
    public static final String SERVICE = "service";
    public static final String METHOD = "http.method";
    public static final String PATH = "http.path";

    // ===== HTTP =====
    public static final String STATUS = "http.status";
    public static final String URI = "http.uri";

    // ===== Error =====
    public static final String ERROR_TYPE = "error.type";
    public static final String ERROR_CODE = "error.code";
    public static final String ERROR_SEVERITY = "error.severity";

    // ===== Dependency =====
    public static final String DEPENDENCY_SERVICE = "dependency.service";

    // ===== Outcome =====
    public static final String OUTCOME = "outcome";
    public static final String LATENCY = "latency.ms";

    // ===== Trace =====
    public static final String TRACE_ID = "traceId";
    public static final String SPAN_ID = "spanId";

    // ===== Observation Names =====
    public static final String HTTP_SERVER_REQUEST = "http.server.request";
    public static final String HTTP_CLIENT_REQUEST = "http.client.request";
    public static final String ERROR_EVENT = "error.event";
    public static final String RESILIENCE_RETRY = "resilience.retry";
    public static final String RESILIENCE_CIRCUIT_BREAKER = "resilience.circuitbreaker";
}