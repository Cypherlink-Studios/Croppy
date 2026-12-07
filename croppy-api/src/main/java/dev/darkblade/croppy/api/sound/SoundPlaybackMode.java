package dev.darkblade.croppy.api.sound;

import java.util.Locale;

/**
 * Controls when Croppy dispatches custom resource pack sound keys versus vanilla fallbacks.
 */
public enum SoundPlaybackMode {

    /**
     * Dispatches custom resource pack sounds only to players who have loaded the companion
     * resource pack AND when the target custom sound is verified available in the compiled pack,
     * falling back to vanilla sounds otherwise.
     */
    AUTO,

    /**
     * Always dispatches custom sound keys regardless of Paper's per-player resource pack status
     * or local ZIP availability (intended for externally hosted packs via proxy or pack managers).
     */
    ALWAYS_CUSTOM,

    /**
     * Always dispatches vanilla fallback sounds (or the sound itself if already in the
     * {@code minecraft} namespace).
     */
    ALWAYS_FALLBACK;

    /**
     * Parses a configuration string into a {@link SoundPlaybackMode}, defaulting to {@link #AUTO}
     * when blank or unrecognized.
     *
     * @param raw configuration string
     * @return resolved playback mode
     */
    public static SoundPlaybackMode parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return AUTO;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        return switch (normalized) {
            case "ALWAYS_CUSTOM", "ALWAYS", "FORCE", "FORCE_CUSTOM" -> ALWAYS_CUSTOM;
            case "ALWAYS_FALLBACK", "FALLBACK", "VANILLA", "OFF", "DISABLED" -> ALWAYS_FALLBACK;
            default -> AUTO;
        };
    }
}
