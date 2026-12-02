package dev.darkblade.croppy.platform.paper.config;

import dev.darkblade.croppy.api.i18n.ItemLocaleMode;
import dev.darkblade.croppy.core.addon.AddonExtractionPolicy;
import dev.darkblade.croppy.core.addon.AddonResourceCategory;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class PluginConfigExtractionTest {

    @Test
    void testBundledDefaultConfigHasExpectedLocaleAndExtractionDefaults() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        try (var in = getClass().getClassLoader().getResourceAsStream("config.yml")) {
            assertNotNull(in);
            yaml.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }

        PluginConfig cfg = new PluginConfig();
        cfg.load(yaml);

        assertEquals("en-US", cfg.getDefaultLocale());
        assertEquals(ItemLocaleMode.SERVER_DEFAULT, cfg.getItemLocaleMode());

        AddonExtractionPolicy policy = cfg.getAddonExtractionPolicy();
        assertTrue(policy.shouldExtract("croppy-cuisine", AddonResourceCategory.CONFIG));
        for (AddonResourceCategory category : AddonResourceCategory.values()) {
            if (category != AddonResourceCategory.CONFIG) {
                assertFalse(policy.shouldExtract("croppy-cuisine", category));
            }
        }
    }

    @Test
    void testCustomItemModeAndPerAddonExtractionOverrides() throws Exception {
        String raw = """
                locale:
                  default: "es-ES"
                  item-mode: "HYBRID_RESOURCE_PACK"
                addons:
                  extraction:
                    config: false
                    locales: true
                    items: false
                    overrides:
                      croppy-cuisine:
                        items: true
                        locales: false
                """;
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(raw);

        PluginConfig cfg = new PluginConfig();
        cfg.load(yaml);

        assertEquals("es-ES", cfg.getDefaultLocale());
        assertEquals(ItemLocaleMode.HYBRID_RESOURCE_PACK, cfg.getItemLocaleMode());

        AddonExtractionPolicy policy = cfg.getAddonExtractionPolicy();
        assertFalse(policy.shouldExtract("croppy-brewery", AddonResourceCategory.CONFIG));
        assertTrue(policy.shouldExtract("croppy-brewery", AddonResourceCategory.LOCALES));
        assertFalse(policy.shouldExtract("croppy-brewery", AddonResourceCategory.ITEMS));

        assertTrue(policy.shouldExtract("croppy-cuisine", AddonResourceCategory.ITEMS));
        assertFalse(policy.shouldExtract("croppy-cuisine", AddonResourceCategory.LOCALES));
        assertFalse(policy.shouldExtract("croppy-cuisine", AddonResourceCategory.CONFIG));
    }
}
