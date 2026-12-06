package dev.darkblade.croppy.core.glyph;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.identifier.Key;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YamlGlyphLoaderTest {

    private final YamlGlyphLoader loader = new YamlGlyphLoader();

    private List<GlyphDefinition> parse(String yaml, String filename, String defaultNamespace) {
        return loader.load(new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8)), filename, defaultNamespace);
    }

    @Test
    void loadsMultiGlyphDocumentWithDefaultsAndPngNormalization() {
        String yaml = """
                glyphs:
                  guide/watering:
                    texture: "gui/guides/watering_diagram.png"
                    height: 48
                    ascent: 40
                    fallback: "<aqua>[Watering Diagram]</aqua>"
                  croppy:badge/star:
                    texture: "croppy:gui/badge/star"
                """;

        List<GlyphDefinition> defs = parse(yaml, "guides.yml", "winery");
        assertEquals(2, defs.size());

        GlyphDefinition first = defs.get(0);
        assertEquals(Key.of("winery", "guide/watering"), first.key());
        assertEquals(Key.of("winery", "gui/guides/watering_diagram"), first.texture());
        assertEquals(48, first.height());
        assertEquals(40, first.ascent());
        assertEquals("<aqua>[Watering Diagram]</aqua>", first.fallback());

        GlyphDefinition second = defs.get(1);
        assertEquals(Key.of("croppy", "badge/star"), second.key());
        assertEquals(Key.of("croppy", "gui/badge/star"), second.texture());
        assertEquals(GlyphDefinition.DEFAULT_HEIGHT, second.height());
        assertEquals(7, second.ascent());
        assertEquals("", second.fallback());
    }

    @Test
    void loadsSingleGlyphDocumentInferringIdFromFilename() {
        String yaml = """
                texture: "gui/oven_icon"
                height: 16
                ascent: 12
                fallback: "[Oven]"
                """;

        List<GlyphDefinition> defs = parse(yaml, "oven_icon.yml", "croppy_cuisine");
        assertEquals(1, defs.size());
        GlyphDefinition def = defs.get(0);
        assertEquals(Key.of("croppy_cuisine", "oven_icon"), def.key());
        assertEquals(Key.of("croppy_cuisine", "gui/oven_icon"), def.texture());
        assertEquals(16, def.height());
        assertEquals(12, def.ascent());
        assertEquals("[Oven]", def.fallback());
    }

    @Test
    void returnsEmptyListForBlankYamlFile() {
        assertTrue(parse("# just comments\n", "empty.yml", "croppy").isEmpty());
    }

    @Test
    void rejectsAscentExceedingHeight() {
        String yaml = """
                id: "broken"
                texture: "gui/broken"
                height: 16
                ascent: 20
                """;

        assertThrows(IllegalArgumentException.class, () -> parse(yaml, "broken.yml", "croppy"));
    }

    @Test
    void rejectsMissingTextureField() {
        String yaml = """
                glyphs:
                  missing_tex:
                    height: 16
                    ascent: 12
                """;

        assertThrows(IllegalArgumentException.class, () -> parse(yaml, "missing.yml", "croppy"));
    }
}
