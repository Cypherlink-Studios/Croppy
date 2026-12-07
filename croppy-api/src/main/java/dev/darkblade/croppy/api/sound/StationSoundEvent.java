package dev.darkblade.croppy.api.sound;

import dev.darkblade.croppy.api.identifier.Key;

import java.util.Locale;
import java.util.Objects;

/**
 * Canonical station lifecycle and interaction sound event identifiers used in
 * {@code stations/*.yml} {@code sounds:} override blocks.
 */
public final class StationSoundEvent {

    public static final String PLACE = "place";
    public static final String BREAK = "break";
    public static final String INSERT = "insert";
    public static final String EXTRACT = "extract";
    public static final String SERVE = "serve";
    public static final String MANUAL_STEP = "manual_step";
    public static final String EMPTY = "empty";
    public static final String INSPECT = "inspect";

    private StationSoundEvent() {
    }

    /**
     * Returns the canonical core default sound key for a station event id
     * (e.g., {@code "insert"} -> {@code croppy:station.insert}).
     *
     * @param eventId canonical event identifier
     * @return core default sound key
     */
    public static Key defaultKey(String eventId) {
        Objects.requireNonNull(eventId, "eventId cannot be null");
        String normalized = eventId.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("eventId cannot be blank");
        }
        return Key.of("croppy", "station." + normalized);
    }
}
