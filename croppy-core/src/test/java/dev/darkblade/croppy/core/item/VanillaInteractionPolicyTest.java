package dev.darkblade.croppy.core.item;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.item.VanillaInteractionType;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanillaInteractionPolicyTest {

    @Test
    void enumParsesKebabSnakeAndConstantNames() {
        assertEquals(VanillaInteractionType.PLACE, VanillaInteractionType.fromConfigKey("block-place").orElseThrow());
        assertEquals(VanillaInteractionType.PLACE, VanillaInteractionType.fromConfigKey("block_place").orElseThrow());
        assertEquals(VanillaInteractionType.PLACE, VanillaInteractionType.fromConfigKey("PLACE").orElseThrow());
        assertEquals(VanillaInteractionType.THROW, VanillaInteractionType.fromConfigKey("block-throw").orElseThrow());
        assertEquals(VanillaInteractionType.TOOL_USE, VanillaInteractionType.fromConfigKey("block_tool_use").orElseThrow());
        assertEquals(VanillaInteractionType.ENTITY_INTERACT, VanillaInteractionType.fromConfigKey("block-entity-interact").orElseThrow());
        assertEquals(VanillaInteractionType.UNDECLARED_CONSUME, VanillaInteractionType.fromConfigKey("block-undeclared-consume").orElseThrow());
        assertTrue(VanillaInteractionType.fromConfigKey("unknown-flag").isEmpty());
        assertTrue(VanillaInteractionType.fromConfigKey(" ").isEmpty());
        assertTrue(VanillaInteractionType.fromConfigKey(null).isEmpty());
    }

    @Test
    void defaultsBlockAllCategories() {
        VanillaInteractionPolicy policy = VanillaInteractionPolicy.defaults();
        Key grapeKey = Key.of("brewery", "grape");
        for (VanillaInteractionType type : VanillaInteractionType.values()) {
            assertTrue(policy.isBlocked(grapeKey, null, type), "Expected default blocked for " + type);
        }
    }

    @Test
    void globalToggleCanDisableSingleCategory() {
        VanillaInteractionPolicy policy = new VanillaInteractionPolicy(
                Map.of(VanillaInteractionType.ENTITY_INTERACT, false),
                Map.of()
        );
        Key key = Key.of("brewery", "barley");

        assertFalse(policy.isBlocked(key, null, VanillaInteractionType.ENTITY_INTERACT));
        assertTrue(policy.isBlocked(key, null, VanillaInteractionType.PLACE));
        assertTrue(policy.isBlocked(key, null, VanillaInteractionType.THROW));
        assertTrue(policy.isBlocked(key, null, VanillaInteractionType.TOOL_USE));
        assertTrue(policy.isBlocked(key, null, VanillaInteractionType.UNDECLARED_CONSUME));
    }

    @Test
    void itemYamlOverrideBeatsGlobalDefault() {
        VanillaInteractionPolicy policy = VanillaInteractionPolicy.defaults();
        Key key = Key.of("myaddon", "decorative_pot");
        ItemDefinition def = new ItemDefinition(
                key, "decor", "minecraft:flower_pot", 0, null, null,
                "Decorative Pot", List.of(), Map.of(), null, null,
                Map.of(VanillaInteractionType.PLACE, false)
        );

        assertFalse(policy.isBlocked(key, def, VanillaInteractionType.PLACE));
        assertTrue(policy.isBlocked(key, def, VanillaInteractionType.TOOL_USE));
    }

    @Test
    void configOverrideBeatsItemYamlOverride() {
        Key key = Key.of("myaddon", "decorative_pot");
        ItemDefinition def = new ItemDefinition(
                key, "decor", "minecraft:flower_pot", 0, null, null,
                "Decorative Pot", List.of(), Map.of(), null, null,
                Map.of(VanillaInteractionType.PLACE, false)
        );
        VanillaInteractionPolicy policy = new VanillaInteractionPolicy(
                Map.of(),
                Map.of(key, Map.of(VanillaInteractionType.PLACE, true))
        );

        assertTrue(policy.isBlocked(key, def, VanillaInteractionType.PLACE));
    }

    @Test
    void itemDefinitionOverridesMapIsImmutable() {
        EnumMap<VanillaInteractionType, Boolean> mutable = new EnumMap<>(VanillaInteractionType.class);
        mutable.put(VanillaInteractionType.PLACE, false);
        ItemDefinition def = new ItemDefinition(
                Key.of("croppy", "test_item"), "misc", "minecraft:paper", 0, null, null,
                "Test", List.of(), Map.of(), null, null, mutable
        );

        mutable.put(VanillaInteractionType.THROW, false);
        assertEquals(1, def.vanillaInteractionOverrides().size());
        assertThrows(UnsupportedOperationException.class,
                () -> def.vanillaInteractionOverrides().put(VanillaInteractionType.TOOL_USE, false));
    }
}
