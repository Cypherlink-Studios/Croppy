package dev.darkblade.croppy.api.sound;

import java.util.Locale;

/**
 * Pure Java representation of Minecraft sound mixer categories without platform coupling.
 */
public enum SoundCategory {
    MASTER,
    MUSIC,
    RECORDS,
    WEATHER,
    BLOCKS,
    HOSTILE,
    NEUTRAL,
    PLAYERS,
    AMBIENT,
    VOICE,
    UI;

    /**
     * Parses a configuration string into a {@link SoundCategory}, throwing
     * {@link IllegalArgumentException} for unrecognized non-blank values and defaulting
     * blank/null inputs to {@link #BLOCKS}.
     *
     * @param raw configuration string
     * @return resolved category
     */
    public static SoundCategory parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return BLOCKS;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        if ("BLOCK".equals(normalized)) {
            return BLOCKS;
        }
        if ("PLAYER".equals(normalized)) {
            return PLAYERS;
        }
        if ("RECORD".equals(normalized)) {
            return RECORDS;
        }
        try {
            return SoundCategory.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unknown sound category: '" + raw + "'", ex);
        }
    }
}
