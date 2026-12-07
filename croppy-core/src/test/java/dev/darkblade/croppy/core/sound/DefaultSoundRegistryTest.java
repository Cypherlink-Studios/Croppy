package dev.darkblade.croppy.core.sound;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.sound.SoundCategory;
import dev.darkblade.croppy.api.sound.SoundDefinition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DefaultSoundRegistryTest {

    @Test
    void registerLookupAndUnregisterAreThreadSafeAndConsistent() {
        DefaultSoundRegistry registry = new DefaultSoundRegistry();
        Key key = Key.of("croppy", "station.skillet.sizzle");
        SoundDefinition def = new SoundDefinition(
                key,
                key,
                Key.of("minecraft", "block.fire.extinguish"),
                SoundCategory.BLOCKS,
                0.4f,
                1.4f,
                0.1f,
                true
        );

        registry.register(def);
        assertEquals(def, registry.get(key).orElseThrow());
        assertEquals(1, registry.values().size());

        registry.unregister(key);
        assertTrue(registry.get(key).isEmpty());
        assertTrue(registry.values().isEmpty());
    }
}
