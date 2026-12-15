package dev.darkblade.croppy.platform.paper.config;

import dev.darkblade.croppy.api.glyph.GlyphDisplayMode;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.VanillaInteractionType;
import dev.darkblade.croppy.api.sound.SoundPlaybackMode;
import dev.darkblade.croppy.api.i18n.ItemLocaleMode;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.logging.LogLevel;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.core.addon.AddonExtractionPolicy;
import dev.darkblade.croppy.core.addon.AddonResourceCategory;
import dev.darkblade.croppy.core.item.VanillaInteractionPolicy;
import dev.darkblade.croppy.platform.paper.logging.LogStyle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import java.util.Objects;

/**
 * Accessor for core configurable plugin settings (growth parameters, storage backend, default locale).
 */
public class PluginConfig {

    private long growthTickInterval = 20L;
    private double growthBaseProgress = 1.0;
    private int growthWaterSearchRadius = 4;
    private String storageType = "pdc";
    private String defaultLocale = "en-US";
    private ItemLocaleMode itemLocaleMode = ItemLocaleMode.SERVER_DEFAULT;
    private Map<String, LocaleRef> localeFallbacks = Collections.emptyMap();
    private boolean resourcePackVariantsEnabled = true;
    private Map<String, List<LocaleRef>> resourcePackVariantOverrides = Collections.emptyMap();
    private AddonExtractionPolicy addonExtractionPolicy = AddonExtractionPolicy.defaults();
    private VanillaInteractionPolicy vanillaInteractionPolicy = VanillaInteractionPolicy.defaults();

    // Integrations
    private boolean worldGuardEnabled = true;
    private boolean worldGuardUseCustomFlags = true;
    private boolean papiEnabled = true;
    private int papiRaycastDistance = 5;
    private boolean vaultEnabled = true;
    private boolean decorAteEnabled = true;

    // Resource Pack Pipeline
    private boolean resourcePackServerEnabled = true;
    private String resourcePackServerHost = "0.0.0.0";
    private int resourcePackServerPort = 8085;
    private String resourcePackPublicUrl = "";
    private boolean resourcePackAutoSendOnJoin = true;
    private boolean resourcePackRequired = false;
    private String resourcePackPrompt = "<gradient:#70e000:#38b000><bold>Croppy</bold></gradient> <dark_gray>» <gray>Please download the 3D companion pack to see custom crops and stations.</gray>";
    private GlyphDisplayMode resourcePackGlyphMode = GlyphDisplayMode.AUTO;
    private SoundPlaybackMode resourcePackSoundMode = SoundPlaybackMode.AUTO;

    // Update Checker & Stager
    private boolean updatesEnabled = true;
    private boolean updatesCheckOnStartup = true;
    private dev.darkblade.croppy.api.update.UpdateChannel updatesChannel = dev.darkblade.croppy.api.update.UpdateChannel.STABLE;

    // Culinary Compendium Settings
    private boolean compendiumShowUnknownRecipes = true;
    private boolean compendiumEnableDetailView = true;
    private int compendiumStationProximityDistance = 5;

    // Crafting Settings
    private boolean craftingAutoDiscoverRecipes = true;

    // Consumables & Status Effect Settings
    private boolean consumablesAutoLore = false;
    private long consumablesEffectTickInterval = 20L;
    private boolean consumablesHudEnabled = false;
    private double alcoholDecayPerSecond = 0.25;
    private double alcoholMilkReduction = 0.5;
    private double alcoholTipsyThreshold = 20.0;
    private double alcoholDrunkThreshold = 45.0;
    private double alcoholHeavilyDrunkThreshold = 70.0;
    private double alcoholBlackoutThreshold = 90.0;
    private int alcoholNauseaPulseIntervalSeconds = 12;
    private boolean alcoholChatSlurring = false;
    private boolean alcoholSwayEnabled = false;
    private boolean alcoholHangoverEnabled = true;
    private double alcoholHangoverTriggerThreshold = 70.0;
    private int alcoholHangoverDurationSeconds = 60;

    // Logging Settings
    private LogLevel loggingLevel = LogLevel.INFO;
    private LogStyle loggingStyle = LogStyle.RICH;
    private Set<LogChannel> loggingDebugChannels = Set.of();

    public void load(FileConfiguration config) {
        load(config, NoOpCroppyLogger.INSTANCE);
    }

    public void load(FileConfiguration config, CroppyLogger logger) {
        if (config == null) {
            return;
        }
        CroppyLogger log = logger != null ? logger : NoOpCroppyLogger.INSTANCE;

        this.growthTickInterval = Math.max(1L, config.getLong("growth.tick-interval", 20L));
        this.growthBaseProgress = Math.max(0.01, config.getDouble("growth.base-progress", 1.0));
        this.growthWaterSearchRadius = Math.max(0, config.getInt("growth.water-search-radius", 4));
        this.storageType = config.getString("storage.type", "pdc").trim().toLowerCase();

        // Dual fallback: locale.default -> messages.default-locale -> en-US
        String rawLocale = config.getString("locale.default");
        if (rawLocale == null || rawLocale.isBlank()) {
            rawLocale = config.getString("messages.default-locale", "en-US");
        }
        this.defaultLocale = (rawLocale != null && !rawLocale.isBlank()) ? rawLocale.trim() : "en-US";
        this.itemLocaleMode = ItemLocaleMode.parse(config.getString("locale.item-mode", "SERVER_DEFAULT"));
        this.localeFallbacks = parseLocaleFallbacks(config.getConfigurationSection("locale.fallbacks"), log);
        this.resourcePackVariantsEnabled = config.getBoolean("locale.resource-pack-variants.enabled", true);
        this.resourcePackVariantOverrides = parseResourcePackVariantOverrides(
                config.getConfigurationSection("locale.resource-pack-variants.overrides"), log);
        this.addonExtractionPolicy = parseAddonExtractionPolicy(config.getConfigurationSection("addons.extraction"));
        this.vanillaInteractionPolicy = parseVanillaInteractionPolicy(
                config.getConfigurationSection("items.vanilla-interactions"), log);

        // Integrations configuration
        this.worldGuardEnabled = config.getBoolean("integrations.worldguard.enabled", true);
        this.worldGuardUseCustomFlags = config.getBoolean("integrations.worldguard.use-custom-flags", true);
        this.papiEnabled = config.getBoolean("integrations.papi.enabled", true);
        this.papiRaycastDistance = Math.max(1, Math.min(config.getInt("integrations.papi.raycast-distance", 5), 32));
        this.vaultEnabled = config.getBoolean("integrations.vault.enabled", true);
        this.decorAteEnabled = config.getBoolean("integrations.decorate.enabled", true);

        // Resource pack configuration
        this.resourcePackServerEnabled = config.getBoolean("resource-pack.embedded-server.enabled", true);
        this.resourcePackServerHost = config.getString("resource-pack.embedded-server.host", "0.0.0.0");
        this.resourcePackServerPort = config.getInt("resource-pack.embedded-server.port", 8085);
        this.resourcePackPublicUrl = config.getString("resource-pack.embedded-server.public-url", "");
        this.resourcePackAutoSendOnJoin = config.getBoolean("resource-pack.delivery.auto-send-on-join", true);
        this.resourcePackRequired = config.getBoolean("resource-pack.delivery.required", false);
        this.resourcePackPrompt = config.getString("resource-pack.delivery.prompt", "<gradient:#70e000:#38b000><bold>Croppy</bold></gradient> <dark_gray>» <gray>Please download the 3D companion pack to see custom crops and stations.</gray>");
        this.resourcePackGlyphMode = GlyphDisplayMode.parse(config.getString("resource-pack.glyph-mode", "AUTO"));
        this.resourcePackSoundMode = SoundPlaybackMode.parse(config.getString("resource-pack.sound-mode", "AUTO"));

        // Updates configuration
        this.updatesEnabled = config.getBoolean("updates.enabled", true);
        this.updatesCheckOnStartup = config.getBoolean("updates.check-on-startup", true);
        this.updatesChannel = dev.darkblade.croppy.api.update.UpdateChannel.fromString(config.getString("updates.channel", "STABLE"));

        // Compendium configuration
        this.compendiumShowUnknownRecipes = config.getBoolean("compendium.show-unknown-recipes", true);
        this.compendiumEnableDetailView = config.getBoolean("compendium.enable-detail-view", true);
        this.compendiumStationProximityDistance = Math.max(1, config.getInt("compendium.station-proximity-distance", 5));

        // Crafting configuration
        this.craftingAutoDiscoverRecipes = config.getBoolean("crafting.auto-discover-recipes", true);

        // Consumables & Alcohol configuration
        this.consumablesAutoLore = config.getBoolean("consumables.auto-lore", false);
        this.consumablesEffectTickInterval = Math.max(1L, config.getLong("consumables.effect-tick-interval", 20L));
        this.consumablesHudEnabled = config.getBoolean("consumables.hud.enabled", false);
        this.alcoholDecayPerSecond = Math.max(0.01, config.getDouble("consumables.alcohol.decay-per-second", 0.25));
        this.alcoholMilkReduction = Math.max(0.0, Math.min(1.0, config.getDouble("consumables.alcohol.milk-reduction", 0.5)));
        this.alcoholTipsyThreshold = Math.max(1.0, config.getDouble("consumables.alcohol.stages.tipsy", 20.0));
        this.alcoholDrunkThreshold = Math.max(this.alcoholTipsyThreshold, config.getDouble("consumables.alcohol.stages.drunk", 45.0));
        this.alcoholHeavilyDrunkThreshold = Math.max(this.alcoholDrunkThreshold, config.getDouble("consumables.alcohol.stages.heavily-drunk", 70.0));
        this.alcoholBlackoutThreshold = Math.max(this.alcoholHeavilyDrunkThreshold, config.getDouble("consumables.alcohol.stages.blackout", 90.0));
        this.alcoholNauseaPulseIntervalSeconds = Math.max(2, config.getInt("consumables.alcohol.nausea-pulse-interval-seconds", 12));
        this.alcoholChatSlurring = config.getBoolean("consumables.alcohol.chat-slurring", false);
        this.alcoholSwayEnabled = config.getBoolean("consumables.alcohol.sway-enabled", false);
        this.alcoholHangoverEnabled = config.getBoolean("consumables.alcohol.hangover.enabled", true);
        this.alcoholHangoverTriggerThreshold = Math.max(1.0, config.getDouble("consumables.alcohol.hangover.trigger-threshold", 70.0));
        this.alcoholHangoverDurationSeconds = Math.max(5, config.getInt("consumables.alcohol.hangover.duration-seconds", 60));

        // Logging configuration
        String rawLevel = config.getString("logging.level", "INFO");
        this.loggingLevel = LogLevel.fromString(rawLevel).orElseGet(() -> {
            log.warn(LogChannel.CORE, "Invalid logging.level '" + rawLevel + "' in config.yml; falling back to INFO.");
            return LogLevel.INFO;
        });

        String rawStyle = config.getString("logging.style", "RICH");
        this.loggingStyle = LogStyle.fromString(rawStyle).orElseGet(() -> {
            log.warn(LogChannel.CORE, "Invalid logging.style '" + rawStyle + "' in config.yml; falling back to RICH.");
            return LogStyle.RICH;
        });

        List<String> rawChannels = config.getStringList("logging.debug-channels");
        EnumSet<LogChannel> parsedChannels = EnumSet.noneOf(LogChannel.class);
        if (rawChannels != null) {
            for (String entry : rawChannels) {
                if (entry == null || entry.isBlank()) {
                    continue;
                }
                LogChannel.fromString(entry).ifPresentOrElse(
                        parsedChannels::add,
                        () -> log.warn(LogChannel.CORE, "Unknown logging.debug-channels entry '" + entry + "' ignored.")
                );
            }
        }
        this.loggingDebugChannels = parsedChannels.isEmpty()
                ? Set.of()
                : Collections.unmodifiableSet(parsedChannels);
    }

    public boolean isCraftingAutoDiscoverRecipes() {
        return craftingAutoDiscoverRecipes;
    }

    public boolean isUpdatesEnabled() {
        return updatesEnabled;
    }

    public boolean isUpdatesCheckOnStartup() {
        return updatesCheckOnStartup;
    }

    public dev.darkblade.croppy.api.update.UpdateChannel getUpdatesChannel() {
        return updatesChannel;
    }

    public boolean isCompendiumShowUnknownRecipes() {
        return compendiumShowUnknownRecipes;
    }

    public boolean isCompendiumEnableDetailView() {
        return compendiumEnableDetailView;
    }

    public int getCompendiumStationProximityDistance() {
        return compendiumStationProximityDistance;
    }

    public long getGrowthTickInterval() {
        return growthTickInterval;
    }

    public double getGrowthBaseProgress() {
        return growthBaseProgress;
    }

    public int getGrowthWaterSearchRadius() {
        return growthWaterSearchRadius;
    }

    public String getStorageType() {
        return storageType;
    }

    public String getDefaultLocale() {
        return defaultLocale;
    }

    public ItemLocaleMode getItemLocaleMode() {
        return itemLocaleMode;
    }

    public AddonExtractionPolicy getAddonExtractionPolicy() {
        return addonExtractionPolicy;
    }

    public VanillaInteractionPolicy getVanillaInteractionPolicy() {
        return vanillaInteractionPolicy;
    }

    private static VanillaInteractionPolicy parseVanillaInteractionPolicy(
            ConfigurationSection section,
            CroppyLogger log
    ) {
        if (section == null) {
            return VanillaInteractionPolicy.defaults();
        }
        Map<VanillaInteractionType, Boolean> globals = new EnumMap<>(VanillaInteractionType.class);
        for (VanillaInteractionType type : VanillaInteractionType.values()) {
            globals.put(type, section.getBoolean(type.configKey(), true));
        }

        Map<Key, Map<VanillaInteractionType, Boolean>> overrides = new HashMap<>();
        ConfigurationSection overridesSec = section.getConfigurationSection("overrides");
        if (overridesSec != null) {
            for (String rawItemId : overridesSec.getKeys(false)) {
                ConfigurationSection itemSec = overridesSec.getConfigurationSection(rawItemId);
                if (itemSec == null) {
                    continue;
                }
                Key itemKey;
                try {
                    String trimmed = rawItemId.trim();
                    itemKey = trimmed.contains(":") ? Key.parse(trimmed) : Key.of(Key.DEFAULT_NAMESPACE, trimmed);
                } catch (IllegalArgumentException e) {
                    log.warn(LogChannel.CORE,
                            "Invalid item key '" + rawItemId + "' under items.vanilla-interactions.overrides; ignored.");
                    continue;
                }
                Map<VanillaInteractionType, Boolean> perItem = new EnumMap<>(VanillaInteractionType.class);
                for (String rawKey : itemSec.getKeys(false)) {
                    VanillaInteractionType.fromConfigKey(rawKey).ifPresentOrElse(
                            type -> perItem.put(type, itemSec.getBoolean(rawKey)),
                            () -> log.warn(LogChannel.CORE,
                                    "Unknown items.vanilla-interactions override key '" + rawKey
                                            + "' for item '" + rawItemId + "'; ignored.")
                    );
                }
                if (!perItem.isEmpty()) {
                    overrides.put(itemKey, perItem);
                }
            }
        }
        return new VanillaInteractionPolicy(globals, overrides);
    }

    private static AddonExtractionPolicy parseAddonExtractionPolicy(ConfigurationSection section) {
        if (section == null) {
            return AddonExtractionPolicy.defaults();
        }
        Map<AddonResourceCategory, Boolean> globals = new EnumMap<>(AddonResourceCategory.class);
        for (AddonResourceCategory category : AddonResourceCategory.values()) {
            boolean defaultVal = (category == AddonResourceCategory.CONFIG);
            globals.put(category, section.getBoolean(category.configKey(), defaultVal));
        }

        Map<String, Map<AddonResourceCategory, Boolean>> overrides = new HashMap<>();
        ConfigurationSection overridesSec = section.getConfigurationSection("overrides");
        if (overridesSec != null) {
            for (String addonId : overridesSec.getKeys(false)) {
                ConfigurationSection addonSec = overridesSec.getConfigurationSection(addonId);
                if (addonSec == null) {
                    continue;
                }
                Map<AddonResourceCategory, Boolean> perAddon = new EnumMap<>(AddonResourceCategory.class);
                for (String key : addonSec.getKeys(false)) {
                    AddonResourceCategory.fromConfigKey(key)
                            .ifPresent(cat -> perAddon.put(cat, addonSec.getBoolean(key)));
                }
                if (!perAddon.isEmpty()) {
                    overrides.put(addonId, perAddon);
                }
            }
        }
        return new AddonExtractionPolicy(globals, overrides);
    }

    private static Map<String, LocaleRef> parseLocaleFallbacks(ConfigurationSection section, CroppyLogger log) {
        if (section == null) {
            return Collections.emptyMap();
        }
        Map<String, LocaleRef> fallbacks = new HashMap<>();
        for (String rawLang : section.getKeys(false)) {
            String rawTarget = section.getString(rawLang);
            if (rawLang == null || rawLang.isBlank() || rawTarget == null || rawTarget.isBlank()) {
                continue;
            }
            try {
                fallbacks.put(rawLang.trim().toLowerCase(java.util.Locale.ROOT), LocaleRef.parse(rawTarget));
            } catch (IllegalArgumentException e) {
                log.warn(LogChannel.I18N,
                        "Invalid locale fallback '" + rawLang + " -> " + rawTarget + "' under locale.fallbacks; ignored.");
            }
        }
        return Collections.unmodifiableMap(fallbacks);
    }

    private static Map<String, List<LocaleRef>> parseResourcePackVariantOverrides(
            ConfigurationSection section,
            CroppyLogger log
    ) {
        if (section == null) {
            return Collections.emptyMap();
        }
        Map<String, List<LocaleRef>> overrides = new HashMap<>();
        for (String rawLang : section.getKeys(false)) {
            if (rawLang == null || rawLang.isBlank()) {
                continue;
            }
            List<String> rawTargets = section.getStringList(rawLang);
            List<LocaleRef> parsed = new java.util.ArrayList<>();
            for (String rawTarget : rawTargets) {
                if (rawTarget == null || rawTarget.isBlank()) {
                    continue;
                }
                try {
                    parsed.add(LocaleRef.parse(rawTarget));
                } catch (IllegalArgumentException e) {
                    log.warn(LogChannel.I18N,
                            "Invalid resource pack locale variant '" + rawTarget + "' for '" + rawLang
                                    + "' under locale.resource-pack-variants.overrides; ignored.");
                }
            }
            overrides.put(rawLang.trim().toLowerCase(java.util.Locale.ROOT), List.copyOf(parsed));
        }
        return Collections.unmodifiableMap(overrides);
    }

    public boolean isWorldGuardEnabled() {
        return worldGuardEnabled;
    }

    public boolean isWorldGuardUseCustomFlags() {
        return worldGuardUseCustomFlags;
    }

    public boolean isPapiEnabled() {
        return papiEnabled;
    }

    public int getPapiRaycastDistance() {
        return papiRaycastDistance;
    }

    public boolean isVaultEnabled() {
        return vaultEnabled;
    }

    public boolean isDecorAteEnabled() {
        return decorAteEnabled;
    }

    public boolean isResourcePackServerEnabled() {
        return resourcePackServerEnabled;
    }

    public String getResourcePackServerHost() {
        return resourcePackServerHost;
    }

    public int getResourcePackServerPort() {
        return resourcePackServerPort;
    }

    public String getResourcePackPublicUrl() {
        return resourcePackPublicUrl;
    }

    public boolean isResourcePackAutoSendOnJoin() {
        return resourcePackAutoSendOnJoin;
    }

    public boolean isResourcePackRequired() {
        return resourcePackRequired;
    }

    public String getResourcePackPrompt() {
        return resourcePackPrompt;
    }

    public GlyphDisplayMode getResourcePackGlyphMode() {
        return resourcePackGlyphMode;
    }

    public SoundPlaybackMode getResourcePackSoundMode() {
        return resourcePackSoundMode;
    }

    public Map<String, LocaleRef> getLocaleFallbacks() {
        return localeFallbacks;
    }

    public boolean isResourcePackVariantsEnabled() {
        return resourcePackVariantsEnabled;
    }

    public Map<String, List<LocaleRef>> getResourcePackVariantOverrides() {
        return resourcePackVariantOverrides;
    }

    public LogLevel getLoggingLevel() {
        return loggingLevel;
    }

    public LogStyle getLoggingStyle() {
        return loggingStyle;
    }

    public Set<LogChannel> getLoggingDebugChannels() {
        return loggingDebugChannels;
    }

    public boolean isConsumablesAutoLore() { return consumablesAutoLore; }
    public long getConsumablesEffectTickInterval() { return consumablesEffectTickInterval; }
    public boolean isConsumablesHudEnabled() { return consumablesHudEnabled; }
    public double getAlcoholDecayPerSecond() { return alcoholDecayPerSecond; }
    public double getAlcoholMilkReduction() { return alcoholMilkReduction; }
    public double getAlcoholTipsyThreshold() { return alcoholTipsyThreshold; }
    public double getAlcoholDrunkThreshold() { return alcoholDrunkThreshold; }
    public double getAlcoholHeavilyDrunkThreshold() { return alcoholHeavilyDrunkThreshold; }
    public double getAlcoholBlackoutThreshold() { return alcoholBlackoutThreshold; }
    public int getAlcoholNauseaPulseIntervalSeconds() { return alcoholNauseaPulseIntervalSeconds; }
    public boolean isAlcoholChatSlurring() { return alcoholChatSlurring; }
    public boolean isAlcoholSwayEnabled() { return alcoholSwayEnabled; }
    public boolean isAlcoholHangoverEnabled() { return alcoholHangoverEnabled; }
    public double getAlcoholHangoverTriggerThreshold() { return alcoholHangoverTriggerThreshold; }
    public int getAlcoholHangoverDurationSeconds() { return alcoholHangoverDurationSeconds; }
}
