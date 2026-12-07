package dev.darkblade.croppy.core.sound;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.sound.SoundCategory;
import dev.darkblade.croppy.api.sound.SoundDefinition;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class YamlSoundLoaderTest {

    private final YamlSoundLoader loader = new YamlSoundLoader();

    @Test
    void loadsMultiSoundCatalogWithDefaultsAndOverrides() {
        String yaml = """
                sounds:
                  station.skillet.sizzle:
                    sound: "croppy:station.skillet.sizzle"
                    fallback: "BLOCK_FIRE_EXTINGUISH"
                    category: "BLOCKS"
                    volume: 0.4
                    pitch: 1.4
                    pitch_variance: 0.1
                    spatial: true
                  ui.recipe_book.open:
                    sound: "ui.recipe_book.open"
                    fallback: "minecraft:item.book.page_turn"
                    category: "UI"
                    spatial: false
                """;

        List<SoundDefinition> defs = loader.load(
                new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8)),
                "stations.yml",
                "croppy"
        );

        assertEquals(2, defs.size());

        SoundDefinition sizzle = defs.get(0);
        assertEquals(Key.of("croppy", "station.skillet.sizzle"), sizzle.key());
        assertEquals(Key.of("croppy", "station.skillet.sizzle"), sizzle.sound());
        assertEquals(Key.of("minecraft", "block.fire.extinguish"), sizzle.getFallback().orElseThrow());
        assertEquals(SoundCategory.BLOCKS, sizzle.category());
        assertEquals(0.4f, sizzle.volume(), 0.0001f);
        assertEquals(1.4f, sizzle.pitch(), 0.0001f);
        assertEquals(0.1f, sizzle.pitchVariance(), 0.0001f);
        assertTrue(sizzle.spatial());

        SoundDefinition book = defs.get(1);
        assertEquals(Key.of("croppy", "ui.recipe_book.open"), book.key());
        assertEquals(Key.of("croppy", "ui.recipe_book.open"), book.sound());
        assertEquals(Key.of("minecraft", "item.book.page_turn"), book.getFallback().orElseThrow());
        assertEquals(SoundCategory.UI, book.category());
        assertEquals(1.0f, book.volume(), 0.0001f);
        assertEquals(1.0f, book.pitch(), 0.0001f);
        assertFalse(book.spatial());
    }

    @Test
    void loadsSingleSoundDocumentWithDefaultNamespace() {
        String yaml = """
                id: "barrel.creak"
                sound: "winery:barrel.creak"
                fallback: "minecraft:block.barrel.open"
                """;

        List<SoundDefinition> defs = loader.load(
                new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8)),
                "barrel.yml",
                "winery"
        );

        assertEquals(1, defs.size());
        assertEquals(Key.of("winery", "barrel.creak"), defs.get(0).key());
        assertEquals(SoundCategory.BLOCKS, defs.get(0).category());
        assertTrue(defs.get(0).spatial());
    }

    @Test
    void rejectsMissingSoundOrOutOfRangeBounds() {
        String missingSound = """
                sounds:
                  broken:
                    fallback: "minecraft:ui.button.click"
                """;
        assertThrows(IllegalArgumentException.class, () -> loader.load(
                new ByteArrayInputStream(missingSound.getBytes(StandardCharsets.UTF_8)),
                "broken.yml",
                "croppy"
        ));

        String badPitch = """
                sounds:
                  too_high:
                    sound: "croppy:test"
                    pitch: 3.0
                """;
        assertThrows(IllegalArgumentException.class, () -> loader.load(
                new ByteArrayInputStream(badPitch.getBytes(StandardCharsets.UTF_8)),
                "bad.yml",
                "croppy"
        ));
    }
}
