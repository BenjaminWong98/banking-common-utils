package com.benjaminwong.portfolio.common.observability.context;

import io.micrometer.tracing.Tracer;
import jakarta.annotation.PostConstruct;
import org.slf4j.MDC;
import reactor.core.publisher.Hooks;
import reactor.core.publisher.Operators;
import reactor.core.CoreSubscriber;

public class ReactorContextConfig {

    private final Tracer tracer;

    public ReactorContextConfig(Tracer tracer) {
        this.tracer = tracer;
    }

    @PostConstruct
    public void init() {

        // 🔥 FIX: ensures Reactor Context is propagated across async boundaries
        Hooks.enableAutomaticContextPropagation();

        // 🔥 EXTRA SAFETY: MDC bridge for every operator
        Hooks.onEachOperator("mdc-context-lifter",
                Operators.lift((scannable, subscriber) ->
                        new MdcAwareSubscriber(subscriber, tracer)
                )
        );
    }

    static class MdcAwareSubscriber<T> implements CoreSubscriber<T> {

        private final CoreSubscriber<? super T> actual;
        private final Tracer tracer;

        MdcAwareSubscriber(CoreSubscriber<? super T> actual, Tracer tracer) {
            this.actual = actual;
            this.tracer = tracer;
        }

        @Override
        public void onSubscribe(org.reactivestreams.Subscription s) {
            actual.onSubscribe(s);
        }

        @Override
        public void onNext(T t) {
            before();
            actual.onNext(t);
            after();
        }

        @Override
        public void onError(Throwable t) {
            before();
            try {
                actual.onError(t);
            } finally {
                after();
            }
        }

        @Override
        public void onComplete() {
            before();
            try {
                actual.onComplete();
            } finally {
                after();
            }
        }

        private void before() {
            var span = tracer.currentSpan();
            if (span != null) {
                MDC.put("traceId", span.context().traceId());
                MDC.put("spanId", span.context().spanId());
            }
        }

        private void after() {
            MDC.remove("traceId");
            MDC.remove("spanId");
        }
    }
}