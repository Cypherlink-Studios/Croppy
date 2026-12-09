package dev.darkblade.croppy.api.item;

import java.util.Locale;
import java.util.Optional;

/**
 * Granular categories of vanilla Minecraft item interactions that can be blocked
 * or overridden for custom Croppy items.
 */
public enum VanillaInteractionType {

    /**
     * Placing a block, crop, plant, or hanging entity using a custom item.
     */
    PLACE("block-place"),

    /**
     * Launching a projectile using a throwable base material (e.g., snowball, egg, ender pearl).
     */
    THROW("block-throw"),

    /**
     * Triggering vanilla tool or block-use side effects (e.g., bone meal, hoe tilling,
     * shears, filling glass bottles/buckets, or inserting into a composter).
     */
    TOOL_USE("block-tool-use"),

    /**
     * Right-clicking entities with a custom item (e.g., feeding, breeding, taming, or shearing mobs).
     */
    ENTITY_INTERACT("block-entity-interact"),

    /**
     * Consuming (eating or drinking) a custom item backed by a vanilla edible material
     * that declares neither static nor dynamic consumable properties.
     */
    UNDECLARED_CONSUME("block-undeclared-consume");

    private final String configKey;

    VanillaInteractionType(String configKey) {
        this.configKey = configKey;
    }

    /**
     * Returns the canonical kebab-case YAML configuration key for this interaction type.
     */
    public String configKey() {
        return configKey;
    }

    /**
     * Parses a configuration key (supporting both kebab-case and snake_case, with or without
     * the {@code block-} / {@code block_} prefix, as well as enum constant names).
     *
     * @param raw raw configuration key
     * @return matching {@link VanillaInteractionType}, or empty if unrecognized
     */
    public static Optional<VanillaInteractionType> fromConfigKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        for (VanillaInteractionType type : values()) {
            if (type.configKey.equals(normalized)
                    || type.name().toLowerCase(Locale.ROOT).replace('_', '-').equals(normalized)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
