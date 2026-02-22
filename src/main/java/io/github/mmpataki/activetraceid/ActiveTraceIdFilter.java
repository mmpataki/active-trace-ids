package io.github.mmpataki.activetraceid;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;

import java.io.IOException;
import java.util.UUID;

/**
 * Servlet filter that parses trace-id suffix flags and exposes them via MDC and request attributes.
 */
public class ActiveTraceIdFilter implements Filter {
    public static final String DEFAULT_TRACE_HEADER = "X-Trace-Id";
    public static final String DEFAULT_REQUEST_ATTRIBUTE = "activeTraceId";
    public static final String DEFAULT_MDC_TRACE_ID_KEY = "traceId";
    public static final String DEFAULT_MDC_TRACE_DEBUG_KEY = "traceDebugEnabled";
    public static final String DEFAULT_MDC_TRACE_DEBUG_ROUTE_KEY = "traceRouteDebugBinary";

    private String traceHeaderName = DEFAULT_TRACE_HEADER;
    private String requestAttributeName = DEFAULT_REQUEST_ATTRIBUTE;
    private String mdcTraceIdKey = DEFAULT_MDC_TRACE_ID_KEY;
    private String mdcTraceDebugKey = DEFAULT_MDC_TRACE_DEBUG_KEY;
    private String mdcTraceDebugRouteKey = DEFAULT_MDC_TRACE_DEBUG_ROUTE_KEY;
    private boolean generateTraceIdWhenMissing = true;

    @Override
    public void init(FilterConfig filterConfig) {
        if (filterConfig == null) {
            return;
        }

        traceHeaderName = getParam(filterConfig, "trace-header", traceHeaderName);
        requestAttributeName = getParam(filterConfig, "request-attribute", requestAttributeName);
        mdcTraceIdKey = getParam(filterConfig, "mdc-trace-id-key", mdcTraceIdKey);
        mdcTraceDebugKey = getParam(filterConfig, "mdc-debug-key", mdcTraceDebugKey);
        mdcTraceDebugRouteKey = getParam(filterConfig, "mdc-debug-route-key", mdcTraceDebugRouteKey);
        generateTraceIdWhenMissing = Boolean.parseBoolean(
                getParam(filterConfig, "generate-when-missing", String.valueOf(generateTraceIdWhenMissing))
        );
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (!(request instanceof HttpServletRequest httpRequest) || !(response instanceof HttpServletResponse httpResponse)) {
            chain.doFilter(request, response);
            return;
        }

        String incomingTraceHeader = httpRequest.getHeader(traceHeaderName);
        ActiveTraceId traceId = resolveTraceId(incomingTraceHeader);

        if (traceId != null) {
            httpRequest.setAttribute(requestAttributeName, traceId);
            if (!httpResponse.containsHeader(traceHeaderName)) {
                httpResponse.setHeader(traceHeaderName, traceId.asHeaderValue());
            }
        }

        try {
            if (traceId != null) {
                MDC.put(mdcTraceIdKey, traceId.asHeaderValue());
                if (traceId.hasFlag(TraceFlag.DEBUG_LOGGING)) {
                    MDC.put(mdcTraceDebugKey, "true");
                }
                if (traceId.hasFlag(TraceFlag.DEBUG_BINARY_ROUTING)) {
                    MDC.put(mdcTraceDebugRouteKey, "true");
                }
            }

            chain.doFilter(request, response);
        } finally {
            MDC.remove(mdcTraceIdKey);
            MDC.remove(mdcTraceDebugKey);
            MDC.remove(mdcTraceDebugRouteKey);
        }
    }

    private ActiveTraceId resolveTraceId(String incomingTraceHeader) {
        if (incomingTraceHeader == null || incomingTraceHeader.isBlank()) {
            if (!generateTraceIdWhenMissing) {
                return null;
            }
            return ActiveTraceId.withoutFlags(UUID.randomUUID().toString());
        }

        return ActiveTraceId.parse(incomingTraceHeader);
    }

    private static String getParam(FilterConfig filterConfig, String parameterName, String fallback) {
        String value = filterConfig.getInitParameter(parameterName);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim();
    }
}
