package io.github.mmpataki.activetraceid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActiveTraceIdTest {

    @Test
    void parseTreatsUppercaseSuffixAsFlags() {
        ActiveTraceId parsed = ActiveTraceId.parse("50f18657-2181-4be9-b9f1-20554895ee36-LD");

        assertEquals("50f18657-2181-4be9-b9f1-20554895ee36", parsed.baseTraceId());
        assertEquals("LD", parsed.rawFlagSuffix());
        assertTrue(parsed.hasFlag(TraceFlag.DEBUG_LOGGING));
        assertTrue(parsed.hasFlag(TraceFlag.DEBUG_BINARY_ROUTING));
        assertEquals("50f18657-2181-4be9-b9f1-20554895ee36-LD", parsed.asHeaderValue());
    }

    @Test
    void parseIgnoresLowercaseSuffix() {
        ActiveTraceId parsed = ActiveTraceId.parse("trace-id-l");

        assertEquals("trace-id-l", parsed.baseTraceId());
        assertFalse(parsed.hasAnyFlagSuffix());
        assertFalse(parsed.hasFlag(TraceFlag.DEBUG_LOGGING));
    }

    @Test
    void parseSupportsUnknownFutureFlagsWithoutBreakingKnownOnes() {
        ActiveTraceId parsed = ActiveTraceId.parse("abc123-LXZ");

        assertTrue(parsed.hasAnyFlagSuffix());
        assertTrue(parsed.hasFlag(TraceFlag.DEBUG_LOGGING));
        assertFalse(parsed.hasFlag(TraceFlag.DEBUG_BINARY_ROUTING));
        assertEquals("LXZ", parsed.rawFlagSuffix());
    }

    @Test
    void parseRejectsBlankValues() {
        assertThrows(IllegalArgumentException.class, () -> ActiveTraceId.parse(" "));
    }
}
