package dev.darkblade.croppy.core.item;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.item.VanillaInteractionType;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable, safe-by-default policy controlling which vanilla Minecraft interactions are blocked
 * for custom Croppy items, with deterministic precedence:
 * <ol>
 *   <li>Server-level {@code config.yml} per-item overrides</li>
 *   <li>Item-level {@code items/*.yml} overrides on {@link ItemDefinition}</li>
 *   <li>Global {@code config.yml} category defaults (all {@code true} by default)</li>
 * </ol>
 */
public final class VanillaInteractionPolicy {

    private final Map<VanillaInteractionType, Boolean> globalDefaults;
    private final Map<Key, Map<VanillaInteractionType, Boolean>> configOverrides;

    public VanillaInteractionPolicy(
            Map<VanillaInteractionType, Boolean> globalDefaults,
            Map<Key, Map<VanillaInteractionType, Boolean>> configOverrides
    ) {
        EnumMap<VanillaInteractionType, Boolean> defaultsCopy = defaultMap();
        if (globalDefaults != null) {
            for (Map.Entry<VanillaInteractionType, Boolean> entry : globalDefaults.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    defaultsCopy.put(entry.getKey(), entry.getValue());
                }
            }
        }
        this.globalDefaults = Collections.unmodifiableMap(defaultsCopy);

        Map<Key, Map<VanillaInteractionType, Boolean>> overridesCopy = new HashMap<>();
        if (configOverrides != null) {
            for (Map.Entry<Key, Map<VanillaInteractionType, Boolean>> entry : configOverrides.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null || entry.getValue().isEmpty()) {
                    continue;
                }
                EnumMap<VanillaInteractionType, Boolean> perItem = new EnumMap<>(VanillaInteractionType.class);
                for (Map.Entry<VanillaInteractionType, Boolean> sub : entry.getValue().entrySet()) {
                    if (sub.getKey() != null && sub.getValue() != null) {
                        perItem.put(sub.getKey(), sub.getValue());
                    }
                }
                if (!perItem.isEmpty()) {
                    overridesCopy.put(entry.getKey(), Collections.unmodifiableMap(perItem));
                }
            }
        }
        this.configOverrides = Collections.unmodifiableMap(overridesCopy);
    }

    /**
     * Returns the safe-by-default policy where every {@link VanillaInteractionType} is blocked ({@code true}).
     */
    public static VanillaInteractionPolicy defaults() {
        return new VanillaInteractionPolicy(defaultMap(), Map.of());
    }

    private static EnumMap<VanillaInteractionType, Boolean> defaultMap() {
        EnumMap<VanillaInteractionType, Boolean> map = new EnumMap<>(VanillaInteractionType.class);
        for (VanillaInteractionType type : VanillaInteractionType.values()) {
            map.put(type, Boolean.TRUE);
        }
        return map;
    }

    /**
     * Evaluates whether {@code type} is blocked for the specified item, resolving precedence:
     * {@code configOverrides > definition.vanillaInteractionOverrides() > globalDefaults}.
     *
     * @param itemKey    the custom item's namespaced key (may be null if only evaluating global default)
     * @param definition optional item definition carrying item-level YAML overrides
     * @param type       the vanilla interaction category
     * @return {@code true} if the vanilla interaction should be blocked
     */
    public boolean isBlocked(Key itemKey, ItemDefinition definition, VanillaInteractionType type) {
        Objects.requireNonNull(type, "type cannot be null");

        Key effectiveKey = itemKey != null ? itemKey : (definition != null ? definition.key() : null);

        // 1. config.yml per-item override
        if (effectiveKey != null) {
            Map<VanillaInteractionType, Boolean> perItem = configOverrides.get(effectiveKey);
            if (perItem != null && perItem.containsKey(type)) {
                return Boolean.TRUE.equals(perItem.get(type));
            }
        }

        // 2. items/*.yml item-level override
        if (definition != null && definition.vanillaInteractionOverrides().containsKey(type)) {
            return Boolean.TRUE.equals(definition.vanillaInteractionOverrides().get(type));
        }

        // 3. config.yml global default (safe-by-default: true)
        return Boolean.TRUE.equals(globalDefaults.getOrDefault(type, Boolean.TRUE));
    }

    public boolean isBlocked(ItemDefinition definition, VanillaInteractionType type) {
        Objects.requireNonNull(definition, "definition cannot be null");
        return isBlocked(definition.key(), definition, type);
    }

    public Map<VanillaInteractionType, Boolean> getGlobalDefaults() {
        return globalDefaults;
    }

    public Map<Key, Map<VanillaInteractionType, Boolean>> getConfigOverrides() {
        return configOverrides;
    }
}
