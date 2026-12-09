package dev.darkblade.croppy.api.item;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.identifier.Keyed;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable definition representing a custom item in Croppy.
 *
 * @param key unique namespaced identifier
 * @param category the category folder/name (e.g., seeds, fertilizers, watering_cans, tools)
 * @param materialKey Minecraft material identifier (e.g., "minecraft:wheat_seeds")
 * @param customModelData custom model data integer, or 0 if unassigned
 * @param itemModel optional native Minecraft 1.21.4+ item model identifier (e.g., "croppy:copper_can")
 * @param skullTexture optional base64 string or Mojang URL texture for player_head items
 * @param displayName MiniMessage formatted display name
 * @param lore MiniMessage formatted lore lines
 * @param pdcProperties arbitrary persistent data key-value properties configured in YAML
 * @param consumableProperties optional food, consumption behavior, and effect properties
 * @param paintingVariant optional custom painting variant key bound to {@code minecraft:painting} items
 * @param vanillaInteractionOverrides optional per-item vanilla interaction blocking overrides
 */
public record ItemDefinition(
        Key key,
        String category,
        String materialKey,
        int customModelData,
        Key itemModel,
        String skullTexture,
        String displayName,
        List<String> lore,
        Map<String, String> pdcProperties,
        ConsumableProperties consumableProperties,
        Key paintingVariant,
        Map<VanillaInteractionType, Boolean> vanillaInteractionOverrides
) implements Keyed {

    public ItemDefinition {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(category, "category cannot be null");
        Objects.requireNonNull(materialKey, "materialKey cannot be null");
        lore = (lore == null) ? List.of() : List.copyOf(lore);
        pdcProperties = (pdcProperties == null) ? Map.of() : Map.copyOf(pdcProperties);
        if (vanillaInteractionOverrides == null || vanillaInteractionOverrides.isEmpty()) {
            vanillaInteractionOverrides = Map.of();
        } else {
            EnumMap<VanillaInteractionType, Boolean> copy = new EnumMap<>(VanillaInteractionType.class);
            for (Map.Entry<VanillaInteractionType, Boolean> entry : vanillaInteractionOverrides.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    copy.put(entry.getKey(), entry.getValue());
                }
            }
            vanillaInteractionOverrides = copy.isEmpty() ? Map.of() : Collections.unmodifiableMap(copy);
        }
    }

    /**
     * Backward-compatible constructor without {@code vanillaInteractionOverrides}.
     */
    public ItemDefinition(
            Key key,
            String category,
            String materialKey,
            int customModelData,
            Key itemModel,
            String skullTexture,
            String displayName,
            List<String> lore,
            Map<String, String> pdcProperties,
            ConsumableProperties consumableProperties,
            Key paintingVariant
    ) {
        this(key, category, materialKey, customModelData, itemModel, skullTexture, displayName, lore, pdcProperties, consumableProperties, paintingVariant, Map.of());
    }

    /**
     * Backward-compatible constructor without {@code paintingVariant}.
     */
    public ItemDefinition(
            Key key,
            String category,
            String materialKey,
            int customModelData,
            Key itemModel,
            String skullTexture,
            String displayName,
            List<String> lore,
            Map<String, String> pdcProperties,
            ConsumableProperties consumableProperties
    ) {
        this(key, category, materialKey, customModelData, itemModel, skullTexture, displayName, lore, pdcProperties, consumableProperties, null);
    }

    /**
     * Backward-compatible constructor without {@code consumableProperties}.
     */
    public ItemDefinition(
            Key key,
            String category,
            String materialKey,
            int customModelData,
            Key itemModel,
            String skullTexture,
            String displayName,
            List<String> lore,
            Map<String, String> pdcProperties
    ) {
        this(key, category, materialKey, customModelData, itemModel, skullTexture, displayName, lore, pdcProperties, null);
    }

    /**
     * Backward-compatible constructor without {@code skullTexture} and {@code consumableProperties}.
     */
    public ItemDefinition(
            Key key,
            String category,
            String materialKey,
            int customModelData,
            Key itemModel,
            String displayName,
            List<String> lore,
            Map<String, String> pdcProperties
    ) {
        this(key, category, materialKey, customModelData, itemModel, null, displayName, lore, pdcProperties, null);
    }

    /**
     * Backward-compatible constructor without native {@code itemModel}, {@code skullTexture}, and {@code consumableProperties}.
     */
    public ItemDefinition(
            Key key,
            String category,
            String materialKey,
            int customModelData,
            String displayName,
            List<String> lore,
            Map<String, String> pdcProperties
    ) {
        this(key, category, materialKey, customModelData, null, null, displayName, lore, pdcProperties, null);
    }

    /**
     * Gets the optional native 1.21.4+ item model key.
     *
     * @return Optional containing the item model Key, or empty if not configured
     */
    public Optional<Key> getItemModel() {
        return Optional.ofNullable(itemModel);
    }

    /**
     * Gets the optional skull texture base64 string or Mojang URL.
     *
     * @return Optional containing the skull texture, or empty if not configured
     */
    public Optional<String> getSkullTexture() {
        return Optional.ofNullable(skullTexture);
    }

    /**
     * Gets the optional food, consumption behavior, and effect properties.
     *
     * @return Optional containing the consumable properties, or empty if not consumable
     */
    public Optional<ConsumableProperties> getConsumableProperties() {
        return Optional.ofNullable(consumableProperties);
    }

    /**
     * Gets the optional custom painting variant key bound to this item.
     *
     * @return Optional containing the painting variant Key, or empty if not configured
     */
    public Optional<Key> getPaintingVariant() {
        return Optional.ofNullable(paintingVariant);
    }

    @Override
    public Key getKey() {
        return key;
    }
}
