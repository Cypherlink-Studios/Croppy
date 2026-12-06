package dev.darkblade.croppy.core.glyph;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.identifier.Key;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlyphFontCompilerTest {

    @Test
    void compilesSpaceAndBitmapProvidersToStrictJson(@TempDir Path tempDir) throws Exception {
        DefaultGlyphRegistry registry = new DefaultGlyphRegistry();
        registry.register(new GlyphDefinition(
                Key.of("croppy", "guide/watering"),
                Key.of("croppy", "gui/guides/watering"),
                48,
                40,
                "[Watering]"
        ));
        registry.register(new GlyphDefinition(
                Key.of("alpha", "icon"),
                Key.of("alpha", "gui/icon"),
                12,
                9,
                "[Icon]"
        ));

        int count = GlyphFontCompiler.compile(registry, tempDir);
        assertEquals(2, count);

        Path output = tempDir.resolve(GlyphFontCompiler.FONT_ASSET_PATH);
        assertTrue(Files.exists(output));
        String json = Files.readString(output, StandardCharsets.UTF_8);

        assertTrue(json.contains("\"type\": \"space\""));
        assertTrue(json.contains("\"\\uF700\": -1"));
        assertTrue(json.contains("\"\\uF707\": -128"));
        assertTrue(json.contains("\"\\uF708\": 1"));
        assertTrue(json.contains("\"\\uF70F\": 128"));

        // alpha:icon -> U+E000, croppy:guide/watering -> U+E001
        assertTrue(json.contains("\"file\": \"alpha:gui/icon.png\""));
        assertTrue(json.contains("\"chars\": [\"\\uE000\"]"));
        assertTrue(json.contains("\"file\": \"croppy:gui/guides/watering.png\""));
        assertTrue(json.contains("\"ascent\": 40"));
        assertTrue(json.contains("\"height\": 48"));
        assertTrue(json.contains("\"chars\": [\"\\uE001\"]"));

        // Verify no trailing commas before } or ]
        assertFalse(json.matches("(?s).*,\\s*[}\\]].*"));
    }

    @Test
    void compilesSpaceProviderEvenWhenRegistryIsEmpty(@TempDir Path tempDir) throws Exception {
        DefaultGlyphRegistry empty = new DefaultGlyphRegistry();
        int count = GlyphFontCompiler.compile(empty, tempDir);
        assertEquals(0, count);

        String json = Files.readString(tempDir.resolve(GlyphFontCompiler.FONT_ASSET_PATH), StandardCharsets.UTF_8);
        assertTrue(json.contains("\"type\": \"space\""));
        assertFalse(json.contains("\"type\": \"bitmap\""));
        assertFalse(json.matches("(?s).*,\\s*[}\\]].*"));
    }

    @Test
    void encodesPositiveNegativeAndZeroPixelShifts() {
        assertEquals("", GlyphFontCompiler.encodeShift(0));
        // +24 = +16 (U+F70C) + +8 (U+F70B)
        assertEquals("\uF70C\uF70B", GlyphFontCompiler.encodeShift(24));
        // -13 = -8 (U+F703) + -4 (U+F702) + -1 (U+F700)
        assertEquals("\uF703\uF702\uF700", GlyphFontCompiler.encodeShift(-13));
        // +128 = U+F70F
        assertEquals("\uF70F", GlyphFontCompiler.encodeShift(128));
        // -256 = -128 - 128
        assertEquals("\uF707\uF707", GlyphFontCompiler.encodeShift(-256));
    }
}
