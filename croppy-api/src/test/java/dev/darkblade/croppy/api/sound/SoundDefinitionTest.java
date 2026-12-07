package dev.darkblade.croppy.api.sound;

import dev.darkblade.croppy.api.identifier.Key;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SoundDefinitionTest {

    @Test
    void validDefinitionAppliesDefaultsAndExposesProperties() {
        SoundDefinition def = new SoundDefinition(
                Key.of("croppy", "station.skillet.sizzle"),
                Key.of("croppy", "station.skillet.sizzle"),
                Key.of("minecraft", "block.fire.extinguish"),
                null,
                0.8f,
                1.2f,
                0.1f,
                true
        );

        assertEquals(Key.of("croppy", "station.skillet.sizzle"), def.getKey());
        assertEquals(SoundCategory.BLOCKS, def.category());
        assertTrue(def.isCustomSound());
        assertEquals(Key.of("minecraft", "block.fire.extinguish"), def.getFallback().orElseThrow());
        assertEquals(0.8f, def.volume());
        assertEquals(1.2f, def.pitch());
        assertEquals(0.1f, def.pitchVariance());
        assertTrue(def.spatial());
    }

    @Test
    void rejectsInvalidVolumePitchAndVariance() {
        Key key = Key.of("croppy", "station.test");

        assertThrows(IllegalArgumentException.class, () ->
                new SoundDefinition(key, key, null, SoundCategory.BLOCKS, 0.0f, 1.0f, 0.0f, true));
        assertThrows(IllegalArgumentException.class, () ->
                new SoundDefinition(key, key, null, SoundCategory.BLOCKS, -1.0f, 1.0f, 0.0f, true));
        assertThrows(IllegalArgumentException.class, () ->
                new SoundDefinition(key, key, null, SoundCategory.BLOCKS, 1.0f, 0.4f, 0.0f, true));
        assertThrows(IllegalArgumentException.class, () ->
                new SoundDefinition(key, key, null, SoundCategory.BLOCKS, 1.0f, 2.5f, 0.0f, true));
        assertThrows(IllegalArgumentException.class, () ->
                new SoundDefinition(key, key, null, SoundCategory.BLOCKS, 1.0f, 1.0f, -0.05f, true));
        assertThrows(IllegalArgumentException.class, () ->
                new SoundDefinition(key, key, null, SoundCategory.BLOCKS, 1.0f, 1.0f, 0.6f, true));
    }

    @Test
    void parsesSoundCategoryAndPlaybackMode() {
        assertEquals(SoundCategory.BLOCKS, SoundCategory.parse(null));
        assertEquals(SoundCategory.BLOCKS, SoundCategory.parse("block"));
        assertEquals(SoundCategory.PLAYERS, SoundCategory.parse("player"));
        assertEquals(SoundCategory.UI, SoundCategory.parse("ui"));
        assertThrows(IllegalArgumentException.class, () -> SoundCategory.parse("not_a_category"));

        assertEquals(SoundPlaybackMode.AUTO, SoundPlaybackMode.parse(null));
        assertEquals(SoundPlaybackMode.AUTO, SoundPlaybackMode.parse("auto"));
        assertEquals(SoundPlaybackMode.ALWAYS_CUSTOM, SoundPlaybackMode.parse("ALWAYS_CUSTOM"));
        assertEquals(SoundPlaybackMode.ALWAYS_FALLBACK, SoundPlaybackMode.parse("always-fallback"));
    }

    @Test
    void resolvesCanonicalStationDefaultKeys() {
        assertEquals(Key.of("croppy", "station.place"), StationSoundEvent.defaultKey(StationSoundEvent.PLACE));
        assertEquals(Key.of("croppy", "station.insert"), StationSoundEvent.defaultKey(StationSoundEvent.INSERT));
        assertEquals(Key.of("croppy", "station.manual_step"), StationSoundEvent.defaultKey(StationSoundEvent.MANUAL_STEP));
    }
}
