package io.github.mmpataki.activetraceid;

import java.util.Arrays;
import java.util.Optional;

/**
 * Well-known trace-id flags supported by this library.
 */
public enum TraceFlag {
    DEBUG_LOGGING('L'),
    DEBUG_BINARY_ROUTING('D');

    private final char symbol;

    TraceFlag(char symbol) {
        this.symbol = symbol;
    }

    public char symbol() {
        return symbol;
    }

    public static Optional<TraceFlag> fromSymbol(char symbol) {
        return Arrays.stream(values())
                .filter(value -> value.symbol == symbol)
                .findFirst();
    }
}
