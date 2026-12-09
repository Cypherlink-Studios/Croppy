package dev.darkblade.croppy.platform.paper.config;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.item.VanillaInteractionType;
import dev.darkblade.croppy.core.item.VanillaInteractionPolicy;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginConfigVanillaInteractionTest {

    @Test
    void bundledDefaultConfigBlocksAllVanillaInteractionCategories() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        try (var in = getClass().getClassLoader().getResourceAsStream("config.yml")) {
            assertNotNull(in);
            yaml.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }

        PluginConfig cfg = new PluginConfig();
        cfg.load(yaml);

        VanillaInteractionPolicy policy = cfg.getVanillaInteractionPolicy();
        Key grapeKey = Key.of("brewery", "grape");
        for (VanillaInteractionType type : VanillaInteractionType.values()) {
            assertTrue(policy.isBlocked(grapeKey, null, type), "Expected default blocked for " + type);
        }
    }

    @Test
    void customConfigTogglesAndPerItemOverridesAreParsedWithPrecedence() throws Exception {
        String raw = """
                items:
                  vanilla-interactions:
                    block-place: true
                    block-throw: false
                    block-tool-use: true
                    block-entity-interact: false
                    block-undeclared-consume: true
                    overrides:
                      brewery:grape:
                        block-place: false
                        block-throw: true
                """;
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(raw);

        PluginConfig cfg = new PluginConfig();
        cfg.load(yaml);

        VanillaInteractionPolicy policy = cfg.getVanillaInteractionPolicy();
        Key other = Key.of("croppy", "other");
        Key grape = Key.of("brewery", "grape");
        ItemDefinition grapeDef = new ItemDefinition(
                grape, "ingredients", "minecraft:sweet_berries", 0, null, null,
                "Grape", List.of(), Map.of(), null, null,
                Map.of(VanillaInteractionType.PLACE, true)
        );

        assertTrue(policy.isBlocked(other, null, VanillaInteractionType.PLACE));
        assertFalse(policy.isBlocked(other, null, VanillaInteractionType.THROW));
        assertFalse(policy.isBlocked(other, null, VanillaInteractionType.ENTITY_INTERACT));

        // config.yml override beats item YAML override
        assertFalse(policy.isBlocked(grape, grapeDef, VanillaInteractionType.PLACE));
        assertTrue(policy.isBlocked(grape, grapeDef, VanillaInteractionType.THROW));
    }
}
