package dev.darkblade.croppy.core.addon;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable extraction policy controlling which bundled resource categories are extracted
 * to disk for JAR addons, supporting both global defaults and per-addon overrides.
 */
public final class AddonExtractionPolicy {

    private final Map<AddonResourceCategory, Boolean> globalDefaults;
    private final Map<String, Map<AddonResourceCategory, Boolean>> addonOverrides;

    public AddonExtractionPolicy(
            Map<AddonResourceCategory, Boolean> globalDefaults,
            Map<String, Map<AddonResourceCategory, Boolean>> addonOverrides) {
        EnumMap<AddonResourceCategory, Boolean> defaultsCopy = defaultMap();
        if (globalDefaults != null) {
            defaultsCopy.putAll(globalDefaults);
        }
        this.globalDefaults = Collections.unmodifiableMap(defaultsCopy);

        Map<String, Map<AddonResourceCategory, Boolean>> overridesCopy = new HashMap<>();
        if (addonOverrides != null) {
            for (Map.Entry<String, Map<AddonResourceCategory, Boolean>> entry : addonOverrides.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isBlank() || entry.getValue() == null) {
                    continue;
                }
                EnumMap<AddonResourceCategory, Boolean> catMap = new EnumMap<>(AddonResourceCategory.class);
                catMap.putAll(entry.getValue());
                overridesCopy.put(entry.getKey().trim().toLowerCase(Locale.ROOT), Collections.unmodifiableMap(catMap));
            }
        }
        this.addonOverrides = Collections.unmodifiableMap(overridesCopy);
    }

    /**
     * Returns the default Croppy extraction policy ({@code config: true}, all other categories {@code false}).
     */
    public static AddonExtractionPolicy defaults() {
        return new AddonExtractionPolicy(defaultMap(), Map.of());
    }

    private static EnumMap<AddonResourceCategory, Boolean> defaultMap() {
        EnumMap<AddonResourceCategory, Boolean> map = new EnumMap<>(AddonResourceCategory.class);
        for (AddonResourceCategory category : AddonResourceCategory.values()) {
            map.put(category, category == AddonResourceCategory.CONFIG);
        }
        return map;
    }

    /**
     * Evaluates whether {@code category} should be extracted for {@code addonId}, checking
     * per-addon overrides before falling back to the global default.
     */
    public boolean shouldExtract(String addonId, AddonResourceCategory category) {
        Objects.requireNonNull(category, "category cannot be null");
        if (addonId != null && !addonId.isBlank()) {
            Map<AddonResourceCategory, Boolean> perAddon = addonOverrides.get(addonId.trim().toLowerCase(Locale.ROOT));
            if (perAddon != null && perAddon.containsKey(category)) {
                return Boolean.TRUE.equals(perAddon.get(category));
            }
        }
        return Boolean.TRUE.equals(globalDefaults.getOrDefault(category, false));
    }

    public Map<AddonResourceCategory, Boolean> getGlobalDefaults() {
        return globalDefaults;
    }

    public Map<String, Map<AddonResourceCategory, Boolean>> getAddonOverrides() {
        return addonOverrides;
    }
}
