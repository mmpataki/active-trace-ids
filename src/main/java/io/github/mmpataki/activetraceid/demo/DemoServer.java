package io.github.mmpataki.activetraceid.demo;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.mmpataki.activetraceid.ActiveTraceId;
import io.github.mmpataki.activetraceid.TraceFlag;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.logging.ConsoleHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DemoServer {
    private static final String TRACE_HEADER = "X-Trace-Id";
    private static final Logger LOGGER = Logger.getLogger(DemoServer.class.getName());
    private static final String INDEX_HTML = loadResource("/static/index.html");
    private static final String STYLES_CSS = loadResource("/static/styles.css");
    private static final String APP_JS = loadResource("/static/app.js");
    private static final Pattern LEFT_PATTERN = Pattern.compile("\\\"left\\\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)");
    private static final Pattern RIGHT_PATTERN = Pattern.compile("\\\"right\\\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)");
    private static final Pattern OPERATOR_PATTERN = Pattern.compile("\\\"operator\\\"\\s*:\\s*\\\"([+\\-*/])\\\"");

    private DemoServer() {
    }

    public static void main(String[] args) throws IOException {
        configureLogging();

        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", DemoServer::handleRoute);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();

        LOGGER.info("Demo server started on http://localhost:" + port);
    }

    private static void handleRoute(HttpExchange exchange) throws IOException {
        ActiveTraceId traceId = ensureTraceId(exchange);
        TraceLogContext.set(traceId);
        try {
            String path = exchange.getRequestURI().getPath();
            if ("/".equals(path)) {
                respondText(exchange, 200, "text/html; charset=utf-8", INDEX_HTML);
                return;
            }
            if ("/styles.css".equals(path)) {
                respondText(exchange, 200, "text/css; charset=utf-8", STYLES_CSS);
                return;
            }
            if ("/app.js".equals(path)) {
                respondText(exchange, 200, "application/javascript; charset=utf-8", APP_JS);
                return;
            }
            if ("/api/calculate".equals(path)) {
                handleCalculate(exchange, traceId);
                return;
            }

            respondText(exchange, 404, "application/json; charset=utf-8", errorJson("Not Found", traceId));
        } finally {
            TraceLogContext.clear();
            exchange.close();
        }
    }

    private static void handleCalculate(HttpExchange exchange, ActiveTraceId traceId) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            respondText(exchange, 405, "application/json; charset=utf-8", errorJson("Method Not Allowed", traceId));
            return;
        }

        String body = readBody(exchange);
        try {
            double left = parseDouble(LEFT_PATTERN, body, "left");
            double right = parseDouble(RIGHT_PATTERN, body, "right");
            String operator = parseOperator(body);

            double result = calculate(left, right, operator);
            String expression = formatNumber(left) + " " + operator + " " + formatNumber(right);
            String responseJson = successJson(expression, result, traceId);

            LOGGER.info("Incoming /api/calculate with flags="
                    + (traceId.rawFlagSuffix() == null ? "-" : traceId.rawFlagSuffix()));
            LOGGER.info("Calculated expression=" + expression + " result=" + formatNumber(result));
            LOGGER.fine("Debug details: trace=" + traceId.asHeaderValue() + " requestBody=" + body);
            LOGGER.fine("Debug flags resolved: L=" + traceId.hasFlag(TraceFlag.DEBUG_LOGGING)
                    + " D=" + traceId.hasFlag(TraceFlag.DEBUG_BINARY_ROUTING));

            respondText(exchange, 200, "application/json; charset=utf-8", responseJson);
        } catch (IllegalArgumentException ex) {
            LOGGER.info("Rejected request: " + ex.getMessage());
            respondText(exchange, 400, "application/json; charset=utf-8", errorJson(ex.getMessage(), traceId));
        }
    }

    private static ActiveTraceId ensureTraceId(HttpExchange exchange) {
        String headerValue = exchange.getRequestHeaders().getFirst(TRACE_HEADER);
        ActiveTraceId traceId;
        if (headerValue == null || headerValue.isBlank()) {
            traceId = ActiveTraceId.withoutFlags(UUID.randomUUID().toString());
        } else {
            traceId = ActiveTraceId.parse(headerValue);
        }

        exchange.getResponseHeaders().set(TRACE_HEADER, traceId.asHeaderValue());
        return traceId;
    }

    private static double calculate(double left, double right, String operator) {
        return switch (operator) {
            case "+" -> left + right;
            case "-" -> left - right;
            case "*" -> left * right;
            case "/" -> {
                if (right == 0) {
                    throw new IllegalArgumentException("Division by zero is not allowed.");
                }
                yield left / right;
            }
            default -> throw new IllegalArgumentException("Unsupported operator: " + operator);
        };
    }

    private static double parseDouble(Pattern pattern, String body, String fieldName) {
        Matcher matcher = pattern.matcher(body);
        if (!matcher.find()) {
            throw new IllegalArgumentException("Missing field: " + fieldName);
        }
        try {
            return Double.parseDouble(matcher.group(1));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid number in field: " + fieldName);
        }
    }

    private static String parseOperator(String body) {
        Matcher matcher = OPERATOR_PATTERN.matcher(body);
        if (!matcher.find()) {
            throw new IllegalArgumentException("Missing or invalid operator field.");
        }
        return matcher.group(1);
    }

    private static String successJson(String expression, double result, ActiveTraceId traceId) {
        String flagsJson = traceId.knownFlags().stream()
                .sorted(Comparator.comparingInt(flag -> flag.symbol()))
                .map(flag -> "\"" + flag.symbol() + "\"")
                .reduce((a, b) -> a + "," + b)
                .orElse("");

        String rawFlagSuffix = traceId.rawFlagSuffix() == null ? "null" : "\"" + escapeJson(traceId.rawFlagSuffix()) + "\"";

        return "{"
                + "\"timestamp\":\"" + Instant.now() + "\"," 
                + "\"expression\":\"" + escapeJson(expression) + "\"," 
                + "\"result\":" + formatNumber(result) + ","
                + "\"traceId\":\"" + escapeJson(traceId.asHeaderValue()) + "\"," 
                + "\"baseTraceId\":\"" + escapeJson(traceId.baseTraceId()) + "\"," 
                + "\"rawFlagSuffix\":" + rawFlagSuffix + ","
                + "\"knownFlags\":[" + flagsJson + "],"
                + "\"debugLoggingEnabled\":" + traceId.hasFlag(TraceFlag.DEBUG_LOGGING) + ","
                + "\"debugBinaryRoutingEnabled\":" + traceId.hasFlag(TraceFlag.DEBUG_BINARY_ROUTING)
                + "}";
    }

    private static String errorJson(String message, ActiveTraceId traceId) {
        return "{"
                + "\"timestamp\":\"" + Instant.now() + "\"," 
                + "\"error\":\"" + escapeJson(message) + "\"," 
                + "\"traceId\":\"" + escapeJson(traceId.asHeaderValue()) + "\""
                + "}";
    }

    private static void respondText(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream input = exchange.getRequestBody()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String loadResource(String path) {
        try (InputStream stream = DemoServer.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new IllegalStateException("Resource not found: " + path);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read resource: " + path, ex);
        }
    }

    private static String formatNumber(double value) {
        if (value == Math.rint(value)) {
            return String.valueOf((long) value);
        }
        return String.valueOf(value);
    }

    private static String escapeJson(String input) {
        return Objects.requireNonNullElse(input, "")
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
    }

    private static void configureLogging() {
        Logger root = Logger.getLogger("");
        for (Handler handler : root.getHandlers()) {
            root.removeHandler(handler);
        }

        ConsoleHandler handler = new ConsoleHandler();
        handler.setLevel(Level.FINE);
        handler.setFilter(record -> {
            if (record.getLevel().intValue() >= Level.INFO.intValue()) {
                return true;
            }
            return TraceLogContext.debugEnabled();
        });
        handler.setFormatter(new Formatter() {
            @Override
            public String format(LogRecord record) {
                return String.format(
                        "%1$tF %1$tT %2$-7s [trace=%3$s] %4$s%n",
                        new Date(record.getMillis()),
                        toDisplayLevel(record.getLevel()),
                        TraceLogContext.traceId(),
                        formatMessage(record)
                );
            }
        });

        root.addHandler(handler);
        root.setLevel(Level.FINE);
    }

    private static String toDisplayLevel(Level level) {
        if (Level.FINE.equals(level)) {
            return "DEBUG";
        }
        if (Level.INFO.equals(level)) {
            return "INFO";
        }
        if (Level.WARNING.equals(level)) {
            return "WARN";
        }
        if (Level.SEVERE.equals(level)) {
            return "ERROR";
        }
        return level.getName();
    }
}
