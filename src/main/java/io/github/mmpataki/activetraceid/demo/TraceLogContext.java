package io.github.mmpataki.activetraceid.demo;

import io.github.mmpataki.activetraceid.ActiveTraceId;
import io.github.mmpataki.activetraceid.TraceFlag;

/**
 * Thread-local request context used by the standalone demo logger.
 */
final class TraceLogContext {
    private static final ThreadLocal<ActiveTraceId> TRACE_CONTEXT = new ThreadLocal<>();

    private TraceLogContext() {
    }

    static void set(ActiveTraceId traceId) {
        TRACE_CONTEXT.set(traceId);
    }

    static void clear() {
        TRACE_CONTEXT.remove();
    }

    static String traceId() {
        ActiveTraceId traceId = TRACE_CONTEXT.get();
        return traceId == null ? "-" : traceId.asHeaderValue();
    }

    static boolean debugEnabled() {
        ActiveTraceId traceId = TRACE_CONTEXT.get();
        return traceId != null && traceId.hasFlag(TraceFlag.DEBUG_LOGGING);
    }
}
