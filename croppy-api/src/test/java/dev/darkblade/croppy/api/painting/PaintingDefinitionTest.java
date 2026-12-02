package dev.darkblade.croppy.api.painting;

import dev.darkblade.croppy.api.identifier.Key;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PaintingDefinitionTest {

    @Test
    @DisplayName("Canonical constructor preserves fields and optional metadata")
    void testValidPaintingDefinition() {
        Key key = Key.of("winery", "vineyard_harvest");
        Key assetId = Key.of("winery", "harvest_art");
        PaintingDefinition def = new PaintingDefinition(
                key, assetId, 2, 3, "<gold>Harvest</gold>", "<gray>Winery</gray>", true);

        assertEquals(key, def.key());
        assertEquals(key, def.getKey());
        assertEquals(assetId, def.assetId());
        assertEquals(2, def.width());
        assertEquals(3, def.height());
        assertEquals("<gold>Harvest</gold>", def.getTitle().orElseThrow());
        assertEquals("<gray>Winery</gray>", def.getAuthor().orElseThrow());
        assertTrue(def.placeable());
    }

    @Test
    @DisplayName("Null assetId defaults to key and blank title/author normalize to empty")
    void testDefaults() {
        Key key = Key.of("croppy", "barn");
        PaintingDefinition def = new PaintingDefinition(key, null, 1, 16, "  ", "", false);

        assertEquals(key, def.assetId());
        assertTrue(def.getTitle().isEmpty());
        assertTrue(def.getAuthor().isEmpty());
        assertFalse(def.placeable());
    }

    @Test
    @DisplayName("Out-of-range dimensions and null key throw exceptions")
    void testValidation() {
        Key key = Key.of("croppy", "invalid");
        assertThrows(NullPointerException.class, () -> new PaintingDefinition(null, key, 1, 1, null, null, false));
        assertThrows(IllegalArgumentException.class, () -> new PaintingDefinition(key, key, 0, 1, null, null, false));
        assertThrows(IllegalArgumentException.class, () -> new PaintingDefinition(key, key, 17, 1, null, null, false));
        assertThrows(IllegalArgumentException.class, () -> new PaintingDefinition(key, key, 1, 0, null, null, false));
        assertThrows(IllegalArgumentException.class, () -> new PaintingDefinition(key, key, 1, 17, null, null, false));
    }
}
