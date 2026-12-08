package dev.darkblade.croppy.api.item;

import java.util.Objects;

/**
 * Immutable, platform-independent typed PersistentDataContainer (PDC) value.
 *
 * @param type  declared tag primitive type
 * @param value non-null value matching {@code type}
 */
public record PdcTagValue(PdcTagType type, Object value) {

    public PdcTagValue {
        Objects.requireNonNull(type, "type cannot be null");
        Objects.requireNonNull(value, "value cannot be null");
        validateType(type, value);
    }

    private static void validateType(PdcTagType type, Object value) {
        boolean valid = switch (type) {
            case STRING -> value instanceof String;
            case INTEGER -> value instanceof Integer;
            case LONG -> value instanceof Long;
            case DOUBLE -> value instanceof Double;
            case FLOAT -> value instanceof Float;
            case BYTE -> value instanceof Byte;
            case BOOLEAN -> value instanceof Boolean;
        };
        if (!valid) {
            throw new IllegalArgumentException(
                    "Value of type " + value.getClass().getSimpleName() + " does not match PdcTagType." + type
            );
        }
    }

    public static PdcTagValue ofString(String value) {
        return new PdcTagValue(PdcTagType.STRING, Objects.requireNonNull(value, "value cannot be null"));
    }

    public static PdcTagValue ofInt(int value) {
        return new PdcTagValue(PdcTagType.INTEGER, value);
    }

    public static PdcTagValue ofLong(long value) {
        return new PdcTagValue(PdcTagType.LONG, value);
    }

    public static PdcTagValue ofDouble(double value) {
        return new PdcTagValue(PdcTagType.DOUBLE, value);
    }

    public static PdcTagValue ofFloat(float value) {
        return new PdcTagValue(PdcTagType.FLOAT, value);
    }

    public static PdcTagValue ofByte(byte value) {
        return new PdcTagValue(PdcTagType.BYTE, value);
    }

    public static PdcTagValue ofBoolean(boolean value) {
        return new PdcTagValue(PdcTagType.BOOLEAN, value);
    }

    /**
     * Parses a raw string representation into a {@link PdcTagValue} of the requested {@link PdcTagType}.
     *
     * @throws IllegalArgumentException if {@code raw} cannot be parsed as {@code type}
     */
    public static PdcTagValue parse(PdcTagType type, String raw) {
        Objects.requireNonNull(type, "type cannot be null");
        Objects.requireNonNull(raw, "raw cannot be null");
        String trimmed = raw.trim();
        try {
            return switch (type) {
                case STRING -> ofString(raw);
                case INTEGER -> ofInt(Integer.parseInt(trimmed));
                case LONG -> ofLong(Long.parseLong(trimmed));
                case DOUBLE -> ofDouble(Double.parseDouble(trimmed));
                case FLOAT -> ofFloat(Float.parseFloat(trimmed));
                case BYTE -> ofByte(Byte.parseByte(trimmed));
                case BOOLEAN -> {
                    if ("true".equalsIgnoreCase(trimmed) || "1".equals(trimmed)) {
                        yield ofBoolean(true);
                    }
                    if ("false".equalsIgnoreCase(trimmed) || "0".equals(trimmed)) {
                        yield ofBoolean(false);
                    }
                    throw new IllegalArgumentException("Invalid boolean value: '" + raw + "'");
                }
            };
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid " + type + " value: '" + raw + "'", e);
        }
    }

    public String asString() {
        return String.valueOf(value);
    }

    public int asInt() {
        if (value instanceof Number n) {
            return n.intValue();
        }
        return Integer.parseInt(String.valueOf(value));
    }

    public long asLong() {
        if (value instanceof Number n) {
            return n.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }

    public double asDouble() {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        return Double.parseDouble(String.valueOf(value));
    }

    public boolean asBoolean() {
        if (value instanceof Boolean b) {
            return b;
        }
        return Boolean.parseBoolean(String.valueOf(value));
    }
}
