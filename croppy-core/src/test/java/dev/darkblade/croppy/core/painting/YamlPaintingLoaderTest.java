package dev.darkblade.croppy.core.painting;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.painting.PaintingDefinition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class YamlPaintingLoaderTest {

    private final YamlPaintingLoader loader = new YamlPaintingLoader();

    @Test
    @DisplayName("Parses painting definition with explicit namespace, asset-id, title, author, and placeable")
    void testFullYamlParsing() {
        String yaml = """
                id: "vineyard_harvest"
                asset-id: "harvest_banner"
                width: 2
                height: 3
                title: "<gold>Vineyard Harvest</gold>"
                author: "<gray>Winery</gray>"
                placeable: true
                """;

        PaintingDefinition def = loader.load(
                new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8)),
                "winery",
                "vineyard_harvest.yml"
        );

        assertEquals(Key.of("winery", "vineyard_harvest"), def.key());
        assertEquals(Key.of("winery", "harvest_banner"), def.assetId());
        assertEquals(2, def.width());
        assertEquals(3, def.height());
        assertEquals("<gold>Vineyard Harvest</gold>", def.getTitle().orElseThrow());
        assertEquals("<gray>Winery</gray>", def.getAuthor().orElseThrow());
        assertTrue(def.placeable());
    }

    @Test
    @DisplayName("Applies defaults for asset-id, optional metadata, and placeable=false")
    void testDefaultFields() {
        String yaml = """
                id: "croppy:barn_sunset"
                width: 1
                height: 1
                """;

        PaintingDefinition def = loader.load(
                new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8)),
                "winery",
                "barn_sunset.yml"
        );

        assertEquals(Key.of("croppy", "barn_sunset"), def.key());
        assertEquals(Key.of("croppy", "barn_sunset"), def.assetId());
        assertTrue(def.getTitle().isEmpty());
        assertTrue(def.getAuthor().isEmpty());
        assertFalse(def.placeable());
    }

    @Test
    @DisplayName("Rejects missing fields and out-of-range dimensions")
    void testValidationErrors() {
        String badWidth = """
                id: "bad_art"
                width: 17
                height: 2
                """;
        assertThrows(IllegalArgumentException.class, () -> loader.load(
                new ByteArrayInputStream(badWidth.getBytes(StandardCharsets.UTF_8)), "croppy", "bad.yml"));

        String missingHeight = """
                id: "no_height"
                width: 2
                """;
        assertThrows(IllegalArgumentException.class, () -> loader.load(
                new ByteArrayInputStream(missingHeight.getBytes(StandardCharsets.UTF_8)), "croppy", "missing.yml"));
    }

    @Test
    @DisplayName("Loads directory recursively into DefaultPaintingRegistry and skips duplicates cleanly")
    void testLoadDirectoryAndDuplicateHandling(@TempDir Path tempDir) throws IOException {
        Path nested = tempDir.resolve("nested");
        Files.createDirectories(nested);

        Files.writeString(tempDir.resolve("a.yml"), """
                id: "first"
                width: 1
                height: 1
                """);
        Files.writeString(nested.resolve("b.yml"), """
                id: "second"
                width: 2
                height: 2
                placeable: true
                """);
        Files.writeString(nested.resolve("dup.yml"), """
                id: "first"
                width: 4
                height: 4
                """);

        DefaultPaintingRegistry registry = new DefaultPaintingRegistry();
        int loaded = loader.loadDirectory(tempDir, "coffee", null, registry);

        assertEquals(2, loaded);
        assertEquals(2, registry.size());
        assertTrue(registry.get(Key.of("coffee", "first")).isPresent());
        assertTrue(registry.get(Key.of("coffee", "second")).orElseThrow().placeable());
    }
}
