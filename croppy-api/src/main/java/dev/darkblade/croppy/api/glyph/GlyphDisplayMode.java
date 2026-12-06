package dev.darkblade.croppy.api.glyph;

import java.util.Locale;

/**
 * Controls when MiniMessage {@code <glyph:...>} and {@code <shift:N>} tags render custom
 * resource pack font characters versus text fallbacks.
 */
public enum GlyphDisplayMode {

    /**
     * Renders custom glyphs for players who have successfully loaded the companion resource pack,
     * falling back to text for console audiences and players without the pack.
     */
    AUTO,

    /**
     * Always renders custom glyphs regardless of Paper's per-player resource pack status events.
     * Intended for servers delivering the compiled pack via an external host, proxy, or third-party manager.
     */
    ALWAYS_GLYPH,

    /**
     * Always renders the glyph's fallback text and omits pixel shifts.
     */
    ALWAYS_FALLBACK;

    /**
     * Parses a configuration string into a {@link GlyphDisplayMode}, defaulting to {@link #AUTO}
     * when blank or unrecognized.
     *
     * @param raw configuration string
     * @return resolved display mode
     */
    public static GlyphDisplayMode parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return AUTO;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        return switch (normalized) {
            case "ALWAYS_GLYPH", "ALWAYS", "FORCE", "FORCE_GLYPH" -> ALWAYS_GLYPH;
            case "ALWAYS_FALLBACK", "FALLBACK", "DISABLED", "OFF" -> ALWAYS_FALLBACK;
            default -> AUTO;
        };
    }
}
