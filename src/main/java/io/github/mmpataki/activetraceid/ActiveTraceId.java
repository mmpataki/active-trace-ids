package io.github.mmpataki.activetraceid;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Trace-id wrapper that can carry optional flag suffixes, for example: uuid-LD.
 */
public final class ActiveTraceId {
    private static final Pattern FLAG_SUFFIX_PATTERN = Pattern.compile("[A-Z]+$");

    private final String baseTraceId;
    private final String rawFlagSuffix;
    private final EnumSet<TraceFlag> knownFlags;

    private ActiveTraceId(String baseTraceId, String rawFlagSuffix, EnumSet<TraceFlag> knownFlags) {
        this.baseTraceId = baseTraceId;
        this.rawFlagSuffix = rawFlagSuffix;
        this.knownFlags = knownFlags.clone();
    }

    public static ActiveTraceId parse(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            throw new IllegalArgumentException("trace-id header must not be blank");
        }

        String value = headerValue.trim();
        int separator = value.lastIndexOf('-');
        if (separator > 0 && separator < value.length() - 1) {
            String candidateSuffix = value.substring(separator + 1);
            if (FLAG_SUFFIX_PATTERN.matcher(candidateSuffix).matches()) {
                String baseId = value.substring(0, separator);
                if (baseId.isBlank()) {
                    throw new IllegalArgumentException("trace-id base id must not be blank");
                }

                EnumSet<TraceFlag> parsedFlags = EnumSet.noneOf(TraceFlag.class);
                for (char c : candidateSuffix.toCharArray()) {
                    TraceFlag.fromSymbol(c).ifPresent(parsedFlags::add);
                }

                return new ActiveTraceId(baseId, candidateSuffix, parsedFlags);
            }
        }

        return new ActiveTraceId(value, null, EnumSet.noneOf(TraceFlag.class));
    }

    public static ActiveTraceId withoutFlags(String baseTraceId) {
        if (baseTraceId == null || baseTraceId.isBlank()) {
            throw new IllegalArgumentException("base trace-id must not be blank");
        }
        return new ActiveTraceId(baseTraceId.trim(), null, EnumSet.noneOf(TraceFlag.class));
    }

    public String baseTraceId() {
        return baseTraceId;
    }

    public String rawFlagSuffix() {
        return rawFlagSuffix;
    }

    public boolean hasAnyFlagSuffix() {
        return rawFlagSuffix != null;
    }

    public boolean hasFlag(TraceFlag flag) {
        Objects.requireNonNull(flag, "flag");
        return knownFlags.contains(flag);
    }

    public Set<TraceFlag> knownFlags() {
        return Collections.unmodifiableSet(knownFlags);
    }

    public String asHeaderValue() {
        if (rawFlagSuffix == null) {
            return baseTraceId;
        }
        return baseTraceId + "-" + rawFlagSuffix;
    }
}
