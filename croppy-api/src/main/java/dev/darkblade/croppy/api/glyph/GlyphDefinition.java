package dev.darkblade.croppy.api.glyph;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.identifier.Keyed;

import java.util.Objects;

/**
 * Immutable definition of a declarative bitmap glyph compiled into the companion resource pack font
 * ({@code croppy:glyphs}) and rendered via MiniMessage {@code <glyph:...>} tags.
 *
 * @param key      unique namespaced glyph identifier (e.g., {@code croppy:guide/watering})
 * @param texture  namespaced texture key relative to {@code assets/<ns>/textures/} without {@code .png} suffix
 * @param height   rendered glyph height in pixels ({@code 1..256})
 * @param ascent   vertical baseline shift in pixels (MUST satisfy {@code ascent <= height})
 * @param fallback MiniMessage text rendered when glyphs are disabled or the player lacks the resource pack
 */
public record GlyphDefinition(
        Key key,
        Key texture,
        int height,
        int ascent,
        String fallback
) implements Keyed {

    /**
     * Default glyph height in pixels matching standard Minecraft font metrics.
     */
    public static final int DEFAULT_HEIGHT = 8;

    /**
     * Maximum supported glyph height in pixels for bitmap font providers.
     */
    public static final int MAX_HEIGHT = 256;

    public GlyphDefinition {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(texture, "texture cannot be null");
        if (height < 1 || height > MAX_HEIGHT) {
            throw new IllegalArgumentException(
                    "Glyph '" + key + "' height must be between 1 and " + MAX_HEIGHT + ", got " + height);
        }
        if (ascent > height) {
            throw new IllegalArgumentException(
                    "Glyph '" + key + "' ascent (" + ascent + ") cannot exceed height (" + height + ")");
        }
        String texVal = texture.value();
        if (texVal.contains("..") || texVal.startsWith("/") || texVal.endsWith("/")) {
            throw new IllegalArgumentException(
                    "Glyph '" + key + "' has invalid texture path: '" + texture + "'");
        }
        fallback = (fallback == null) ? "" : fallback;
    }

    @Override
    public Key getKey() {
        return key;
    }

    /**
     * Returns the Minecraft bitmap font provider {@code file} reference
     * (e.g., {@code croppy:gui/guides/watering.png}).
     *
     * @return namespaced PNG reference for {@code assets/croppy/font/glyphs.json}
     */
    public String fontFileReference() {
        return texture.namespace() + ":" + texture.value() + ".png";
    }

    /**
     * Returns the expected archive path inside the compiled resource pack ZIP
     * (e.g., {@code assets/croppy/textures/gui/guides/watering.png}).
     *
     * @return relative ZIP entry path to the PNG texture
     */
    public String textureResourcePath() {
        return "assets/" + texture.namespace() + "/textures/" + texture.value() + ".png";
    }
}
