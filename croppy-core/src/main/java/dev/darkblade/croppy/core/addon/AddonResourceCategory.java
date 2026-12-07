package dev.darkblade.croppy.core.addon;

import java.util.Locale;
import java.util.Optional;

/**
 * Granular resource categories that a JAR addon may bundle and optionally extract to disk.
 */
public enum AddonResourceCategory {
    CONFIG("config", "config.yml", false),
    LOCALES("locales", "locales/", true),
    ASSETS("assets", "assets/", true),
    CRAFTING("crafting", "crafting/", true),
    CROPS("crops", "crops/", true),
    GLYPHS("glyphs", "glyphs/", true),
    GUIDES("guides", "guides/", true),
    INTERACTIONS("interactions", "interactions/", true),
    ITEMS("items", "items/", true),
    MENUS("menus", "menus/", true),
    PAINTINGS("paintings", "paintings/", true),
    PROCESSES("processes", "processes/", true),
    RECIPES("recipes", "recipes/", true),
    SOUNDS("sounds", "sounds/", true),
    STATIONS("stations", "stations/", true);

    private final String configKey;
    private final String jarPrefix;
    private final boolean directoryCategory;

    AddonResourceCategory(String configKey, String jarPrefix, boolean directoryCategory) {
        this.configKey = configKey;
        this.jarPrefix = jarPrefix;
        this.directoryCategory = directoryCategory;
    }

    public String configKey() {
        return configKey;
    }

    public String jarPrefix() {
        return jarPrefix;
    }

    public boolean isDirectoryCategory() {
        return directoryCategory;
    }

    public boolean matchesJarEntry(String normalizedEntryName) {
        if (normalizedEntryName == null || normalizedEntryName.isEmpty()) {
            return false;
        }
        return directoryCategory
                ? normalizedEntryName.startsWith(jarPrefix)
                : normalizedEntryName.equals(jarPrefix);
    }

    public static Optional<AddonResourceCategory> fromConfigKey(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        String normalized = key.trim().toLowerCase(Locale.ROOT);
        for (AddonResourceCategory category : values()) {
            if (category.configKey.equals(normalized)) {
                return Optional.of(category);
            }
        }
        return Optional.empty();
    }
}
