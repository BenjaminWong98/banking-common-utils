package com.benjaminwong.portfolio.common.observability.context;

import reactor.core.publisher.Mono;
import reactor.util.context.Context;

public final class ReactorContextUtil {

    private ReactorContextUtil() {}

    public static <T> Mono<T> withContext(Mono<T> mono) {
        return Mono.deferContextual(ctx ->
                mono.contextWrite(Context.of(ctx))
        );
    }
}