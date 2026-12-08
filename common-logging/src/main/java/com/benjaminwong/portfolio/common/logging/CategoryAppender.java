package com.benjaminwong.portfolio.common.logging;

import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.filter.ThresholdFilter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.LoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.UnsynchronizedAppenderBase;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy;
import ch.qos.logback.core.spi.AppenderAttachable;
import ch.qos.logback.core.spi.AppenderAttachableImpl;
import ch.qos.logback.core.util.FileSize;
import org.slf4j.event.KeyValuePair;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;

/** Selects one category using the nearest configured logger name, then fans out to its outputs. */
public final class CategoryAppender extends UnsynchronizedAppenderBase<ILoggingEvent>
        implements AppenderAttachable<ILoggingEvent> {
    private final AppenderAttachableImpl<ILoggingEvent> outputs = new AppenderAttachableImpl<>();
    private Map<String, String> routes = Map.of();
    private Map<String, Boolean> console = Map.of();
    private final Properties settings = new Properties();
    private Charset charset = StandardCharsets.UTF_8;

    public void setSettings(String encoded) {
        try {
            settings.load(new StringReader(new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8)));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    public void setCharset(Charset charset) { this.charset = charset; }

    @Override
    public void start() {
        routes = settings.stringPropertyNames().stream().filter(key -> key.startsWith("route."))
                .collect(Collectors.toUnmodifiableMap(key -> key.substring("route.".length()), settings::getProperty));
        var consoleSettings = new HashMap<String, Boolean>();
        var categories = new HashSet<>(routes.values());
        categories.add("application");
        for (String category : categories) {
            String prefix = "category." + category + ".";
            consoleSettings.put(category, enabled(prefix + "console-enabled"));
            if (enabled(prefix + "file-enabled")) addAppender(rollingFile(category, prefix));
        }
        console = Map.copyOf(consoleSettings);
        super.start();
    }

    private boolean enabled(String key) { return Boolean.parseBoolean(settings.getProperty(key)); }

    private RollingFileAppender<ILoggingEvent> rollingFile(String category, String prefix) {
        var file = new RollingFileAppender<ILoggingEvent>();
        file.setContext(getContext());
        file.setName(fileAppenderName(category));
        file.setFile(settings.getProperty(prefix + "file-name"));
        file.setImmediateFlush(true);
        var threshold = new ThresholdFilter();
        threshold.setLevel(settings.getProperty(prefix + "threshold"));
        threshold.start();
        file.addFilter(threshold);

        var encoder = new PatternLayoutEncoder();
        encoder.setContext(getContext());
        encoder.setCharset(charset);
        encoder.setPattern(settings.getProperty(prefix + "pattern"));
        encoder.start();
        file.setEncoder(encoder);

        var policy = new SizeAndTimeBasedRollingPolicy<ILoggingEvent>();
        policy.setContext(getContext());
        policy.setParent(file);
        policy.setFileNamePattern(settings.getProperty(prefix + "file-name-pattern"));
        policy.setMaxFileSize(FileSize.valueOf(settings.getProperty(prefix + "max-file-size")));
        policy.setMaxHistory(Integer.parseInt(settings.getProperty(prefix + "max-history")));
        policy.setTotalSizeCap(FileSize.valueOf(settings.getProperty(prefix + "total-size-cap")));
        policy.setCleanHistoryOnStart(enabled(prefix + "clean-history-on-start"));
        file.setRollingPolicy(policy);
        policy.start();
        file.start();
        return file;
    }

    private String fileAppenderName(String category) {
        return category.toUpperCase(Locale.ROOT) + "_FILE";
    }

    @Override
    protected void append(ILoggingEvent event) {
        String category = category(event.getLoggerName());
        if (event instanceof LoggingEvent loggingEvent) {
            var fields = event.getKeyValuePairs() == null ? new ArrayList<KeyValuePair>()
                    : new ArrayList<>(event.getKeyValuePairs());
            fields.removeIf(field -> "category".equals(field.key));
            fields.add(new KeyValuePair("category", category));
            loggingEvent.setKeyValuePairs(fields);
        }
        write(fileAppenderName(category), event);
        if (Boolean.TRUE.equals(console.get(category))) {
            write("CONSOLE", event);
        }
    }

    private String category(String logger) {
        while (true) {
            String route = routes.get(logger);
            if (route != null) return route;
            int dot = logger.lastIndexOf('.');
            if (dot < 0) return "application";
            logger = logger.substring(0, dot);
        }
    }

    private void write(String name, ILoggingEvent event) {
        var appender = getAppender(name);
        if (appender != null) appender.doAppend(event);
    }

    @Override public void addAppender(Appender<ILoggingEvent> appender) { outputs.addAppender(appender); }
    @Override public Iterator<Appender<ILoggingEvent>> iteratorForAppenders() { return outputs.iteratorForAppenders(); }
    @Override public Appender<ILoggingEvent> getAppender(String name) { return outputs.getAppender(name); }
    @Override public boolean isAttached(Appender<ILoggingEvent> appender) { return outputs.isAttached(appender); }
    @Override public void detachAndStopAllAppenders() { outputs.detachAndStopAllAppenders(); }
    @Override public boolean detachAppender(Appender<ILoggingEvent> appender) { return outputs.detachAppender(appender); }
    @Override public boolean detachAppender(String name) { return outputs.detachAppender(name); }
    @Override public void stop() { detachAndStopAllAppenders(); super.stop(); }
}
