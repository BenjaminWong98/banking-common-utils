package com.benjaminwong.portfolio.common.logging;

import org.slf4j.LoggerFactory;

import java.util.concurrent.TimeUnit;

public final class DownstreamLog {
    public static final String TARGET_ATTRIBUTE = "banking.logging.target";
    public static final String ROUTE_ATTRIBUTE = "banking.logging.route";

    private DownstreamLog() {}

    public static void completed(String logger, String target, String method, String route,
                                 Integer status, Throwable failure, boolean cancelled, long startedAt) {
        var log = LoggerFactory.getLogger(logger);
        var event = failure != null || cancelled || status != null && status >= 400 ? log.atWarn() : log.atInfo();
        event.addKeyValue("target", target)
                .addKeyValue("method", method)
                .addKeyValue("durationMs", TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt));
        if (route != null) event.addKeyValue("route", route);
        if (status != null) event.addKeyValue("status", status);
        if (failure != null) event.addKeyValue("failure", failure.getClass().getSimpleName());
        if (cancelled) event.addKeyValue("outcome", "cancelled");
        event.log("Downstream HTTP attempt completed");
    }
}
