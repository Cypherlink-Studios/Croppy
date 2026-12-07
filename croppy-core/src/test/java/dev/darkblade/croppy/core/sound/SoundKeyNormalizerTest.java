package dev.darkblade.croppy.core.sound;

import dev.darkblade.croppy.api.identifier.Key;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SoundKeyNormalizerTest {

    @Test
    void preservesCustomAndNamespacedVanillaKeys() {
        assertEquals(Key.of("croppy", "station.skillet.sizzle"),
                SoundKeyNormalizer.normalize("croppy:station.skillet.sizzle").orElseThrow());
        assertEquals(Key.of("croppy_cuisine", "station.parrilla.sizzle"),
                SoundKeyNormalizer.normalize("CROPPY_CUISINE:Station.Parrilla.Sizzle").orElseThrow());
        assertEquals(Key.of("minecraft", "block.fire.extinguish"),
                SoundKeyNormalizer.normalize("minecraft:block.fire.extinguish").orElseThrow());
    }

    @Test
    void normalizesUnnamespacedDotDelimitedVanillaKeys() {
        assertEquals(Key.of("minecraft", "block.grass.break"),
                SoundKeyNormalizer.normalize("block.grass.break").orElseThrow());
        assertEquals(Key.of("croppy", "station.place"),
                SoundKeyNormalizer.normalize("station.place", "croppy").orElseThrow());
    }

    @Test
    void normalizesLegacyUppercaseBukkitEnumNames() {
        assertEquals(Key.of("minecraft", "block.fire.extinguish"),
                SoundKeyNormalizer.normalize("BLOCK_FIRE_EXTINGUISH").orElseThrow());
        assertEquals(Key.of("minecraft", "block.bubble_column.upwards_inside"),
                SoundKeyNormalizer.normalize("BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE").orElseThrow());
        assertEquals(Key.of("minecraft", "entity.generic.burn"),
                SoundKeyNormalizer.normalize("ENTITY_GENERIC_BURN").orElseThrow());
        assertEquals(Key.of("minecraft", "entity.player.hurt_on_fire"),
                SoundKeyNormalizer.normalize("ENTITY_PLAYER_HURT_ON_FIRE").orElseThrow());
        assertEquals(Key.of("minecraft", "block.sweet_berry_bush.pick_berries"),
                SoundKeyNormalizer.normalize("BLOCK_SWEET_BERRY_BUSH_PICK_BERRIES").orElseThrow());
        assertEquals(Key.of("minecraft", "block.campfire.crackle"),
                SoundKeyNormalizer.normalize("BLOCK_CAMPFIRE_CRACKLE").orElseThrow());
        assertEquals(Key.of("minecraft", "block.barrel.open"),
                SoundKeyNormalizer.normalize("BLOCK_BARREL_OPEN").orElseThrow());
    }

    @Test
    void returnsEmptyOnBlankOrNull() {
        assertTrue(SoundKeyNormalizer.normalize(null).isEmpty());
        assertTrue(SoundKeyNormalizer.normalize("   ").isEmpty());
    }
}
