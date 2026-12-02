package com.benjaminwong.portfolio.common.observability.mdc;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import reactor.core.CoreSubscriber;
import reactor.core.publisher.Hooks;
import reactor.core.publisher.Operators;

import jakarta.annotation.PostConstruct;

@Component
@RequiredArgsConstructor
public class MdcContextLifter {

    private final Tracer tracer;

    private static final String TRACE_ID = "traceId";
    private static final String SPAN_ID = "spanId";

    @PostConstruct
    public void init() {

        Hooks.onEachOperator(
                "mdc-lifter",
                Operators.lift((scannable, coreSubscriber) ->
                        new MdcLiftingSubscriber(coreSubscriber, tracer)
                )
        );
    }

    static class MdcLiftingSubscriber<T> implements CoreSubscriber<T> {

        private final CoreSubscriber<? super T> actual;
        private final Tracer tracer;

        MdcLiftingSubscriber(CoreSubscriber<? super T> actual, Tracer tracer) {
            this.actual = actual;
            this.tracer = tracer;
        }

        @Override
        public void onSubscribe(org.reactivestreams.Subscription s) {
            actual.onSubscribe(s);
        }

        @Override
        public void onNext(T t) {
            setMdcFromTracer();
            actual.onNext(t);
            clearMdc();
        }

        @Override
        public void onError(Throwable t) {
            setMdcFromTracer();
            try {
                actual.onError(t);
            } finally {
                clearMdc();
            }
        }

        @Override
        public void onComplete() {
            setMdcFromTracer();
            try {
                actual.onComplete();
            } finally {
                clearMdc();
            }
        }

        private void setMdcFromTracer() {
            Span span = tracer.currentSpan();

            if (span != null) {
                MDC.put(TRACE_ID, span.context().traceId());
                MDC.put(SPAN_ID, span.context().spanId());
            }
        }

        private void clearMdc() {
            MDC.remove(TRACE_ID);
            MDC.remove(SPAN_ID);
        }
    }
}