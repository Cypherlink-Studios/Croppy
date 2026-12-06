package dev.darkblade.croppy.api.glyph;

import dev.darkblade.croppy.api.identifier.Key;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GlyphDefinitionTest {

    @Test
    void constructsValidGlyphAndComputesResourcePaths() {
        GlyphDefinition def = new GlyphDefinition(
                Key.of("croppy", "guide/watering"),
                Key.of("croppy", "gui/guides/watering_diagram"),
                48,
                40,
                "<aqua>[Watering]</aqua>"
        );

        assertEquals(Key.of("croppy", "guide/watering"), def.getKey());
        assertEquals("croppy:gui/guides/watering_diagram.png", def.fontFileReference());
        assertEquals("assets/croppy/textures/gui/guides/watering_diagram.png", def.textureResourcePath());
        assertEquals("<aqua>[Watering]</aqua>", def.fallback());
    }

    @Test
    void allowsNegativeAscentAndNormalizesNullFallback() {
        GlyphDefinition def = new GlyphDefinition(
                Key.of("winery", "barrel_icon"),
                Key.of("winery", "gui/barrel"),
                16,
                -4,
                null
        );

        assertEquals(-4, def.ascent());
        assertEquals("", def.fallback());
    }

    @Test
    void rejectsAscentExceedingHeight() {
        assertThrows(IllegalArgumentException.class, () -> new GlyphDefinition(
                Key.of("croppy", "bad"),
                Key.of("croppy", "gui/bad"),
                16,
                17,
                ""
        ));
    }

    @Test
    void rejectsOutOfBoundsHeight() {
        assertThrows(IllegalArgumentException.class, () -> new GlyphDefinition(
                Key.of("croppy", "zero"),
                Key.of("croppy", "gui/zero"),
                0,
                0,
                ""
        ));
        assertThrows(IllegalArgumentException.class, () -> new GlyphDefinition(
                Key.of("croppy", "huge"),
                Key.of("croppy", "gui/huge"),
                257,
                16,
                ""
        ));
    }

    @Test
    void rejectsPathTraversalInTexture() {
        assertThrows(IllegalArgumentException.class, () -> new GlyphDefinition(
                Key.of("croppy", "bad_tex"),
                Key.of("croppy", "gui/../secret"),
                16,
                8,
                ""
        ));
    }

    @Test
    void parsesGlyphDisplayModeSafely() {
        assertEquals(GlyphDisplayMode.AUTO, GlyphDisplayMode.parse(null));
        assertEquals(GlyphDisplayMode.AUTO, GlyphDisplayMode.parse(" "));
        assertEquals(GlyphDisplayMode.AUTO, GlyphDisplayMode.parse("auto"));
        assertEquals(GlyphDisplayMode.ALWAYS_GLYPH, GlyphDisplayMode.parse("always-glyph"));
        assertEquals(GlyphDisplayMode.ALWAYS_GLYPH, GlyphDisplayMode.parse("ALWAYS_GLYPH"));
        assertEquals(GlyphDisplayMode.ALWAYS_FALLBACK, GlyphDisplayMode.parse("always_fallback"));
        assertEquals(GlyphDisplayMode.ALWAYS_FALLBACK, GlyphDisplayMode.parse("disabled"));
        assertEquals(GlyphDisplayMode.AUTO, GlyphDisplayMode.parse("unknown_value"));
    }
}
