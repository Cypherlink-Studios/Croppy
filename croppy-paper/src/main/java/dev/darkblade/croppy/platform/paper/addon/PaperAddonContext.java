package dev.darkblade.croppy.platform.paper.addon;

import dev.darkblade.croppy.api.addon.AddonContext;
import dev.darkblade.croppy.api.addon.AddonDescription;
import dev.darkblade.croppy.api.consumable.ConsumeEffectHandler;
import dev.darkblade.croppy.api.consumable.ConsumeEffectRegistry;
import dev.darkblade.croppy.api.crafting.CraftingRecipeRegistry;
import dev.darkblade.croppy.api.discovery.RecipeDiscoveryEngine;
import dev.darkblade.croppy.api.effect.CustomStatusEffect;
import dev.darkblade.croppy.api.effect.PlayerEffectService;
import dev.darkblade.croppy.api.effect.StatusEffectRegistry;
import dev.darkblade.croppy.api.fertilizer.FertilizerRegistry;
import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.glyph.GlyphRegistry;
import dev.darkblade.croppy.api.guide.GuideDefinition;
import dev.darkblade.croppy.api.guide.GuideRegistry;
import dev.darkblade.croppy.api.growth.GrowthModifier;
import dev.darkblade.croppy.api.i18n.AddonMessenger;
import dev.darkblade.croppy.api.i18n.AddonTranslations;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.interaction.InteractionRegistry;
import dev.darkblade.croppy.api.item.ItemCategoryRegistry;
import dev.darkblade.croppy.api.item.ItemMetadataRegistry;
import dev.darkblade.croppy.api.item.ItemRegistry;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.JulCroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.logging.LogLevel;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.menu.MenuRegistry;
import dev.darkblade.croppy.api.painting.PaintingRegistry;
import dev.darkblade.croppy.api.process.ProcessListener;
import dev.darkblade.croppy.api.process.ProcessRegistry;
import dev.darkblade.croppy.api.recipe.RecipeCategoryRegistry;
import dev.darkblade.croppy.api.recipe.RecipeRegistry;
import dev.darkblade.croppy.api.rule.RuleRegistry;
import dev.darkblade.croppy.api.sound.SoundDefinition;
import dev.darkblade.croppy.api.sound.SoundRegistry;
import dev.darkblade.croppy.api.sound.SoundService;
import dev.darkblade.croppy.api.species.SpeciesRegistry;
import dev.darkblade.croppy.api.station.StationActionRegistry;
import dev.darkblade.croppy.api.station.StationRegistry;
import dev.darkblade.croppy.api.station.StationService;
import dev.darkblade.croppy.api.station.StationTickListener;
import dev.darkblade.croppy.api.storage.DatabaseService;
import dev.darkblade.croppy.api.variable.DataTypeRegistry;
import dev.darkblade.croppy.core.CroppyCore;
import dev.darkblade.croppy.core.addon.AddonExtractionPolicy;
import dev.darkblade.croppy.core.addon.AddonResourceCategory;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.Collections;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/**
 * Paper implementation of {@link AddonContext} tracking Bukkit listeners,
 * scheduled tasks, and registered domain keys for deterministic lifecycle cleanup.
 */
public class PaperAddonContext implements AddonContext {

    private final AddonDescription description;
    private final Path dataFolder;
    private final Path addonSourcePath;
    private ClassLoader addonClassLoader;
    private final Logger logger;
    private final CroppyLogger croppyLogger;
    private final Plugin hostPlugin;
    private final CroppyCore core;
    private final ExecutorService managedExecutor;
    private dev.darkblade.croppy.api.addon.AddonConfig config;
    private volatile AddonExtractionPolicy extractionPolicy = AddonExtractionPolicy.defaults();
    private volatile AddonTranslations translations;
    private volatile AddonMessenger messenger = AddonMessenger.noOp();
    private volatile DefaultMessageCatalog messageCatalog;

    // Tracked resources for leak-proof cleanup
    private final Set<Listener> registeredListeners = ConcurrentHashMap.newKeySet();
    private final Set<BukkitTask> registeredTasks = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredSpecies = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredItems = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredRecipes = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredCraftingRecipes = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredCategories = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredItemCategories = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredProcesses = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredStations = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredMenus = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredPaintings = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredGlyphs = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredGuides = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredSounds = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredInteractions = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredConsumeEffects = ConcurrentHashMap.newKeySet();
    private final Set<Key> registeredStatusEffects = ConcurrentHashMap.newKeySet();
    private final Set<GrowthModifier> registeredGrowthModifiers = ConcurrentHashMap.newKeySet();
    private final Set<ProcessListener> registeredProcessListeners = ConcurrentHashMap.newKeySet();
    private final java.util.Map<Key, Set<StationTickListener>> registeredStationTickListeners = new ConcurrentHashMap<>();

    public PaperAddonContext(AddonDescription description,
                             Path dataFolder,
                             CroppyLogger croppyLogger,
                             Plugin hostPlugin,
                             CroppyCore core) {
        this(description, dataFolder, null, null, croppyLogger, hostPlugin, core);
    }

    public PaperAddonContext(AddonDescription description,
                             Path dataFolder,
                             Path addonSourcePath,
                             ClassLoader addonClassLoader,
                             CroppyLogger croppyLogger,
                             Plugin hostPlugin,
                             CroppyCore core) {
        this.description = Objects.requireNonNull(description, "description cannot be null");
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder cannot be null");
        this.addonSourcePath = addonSourcePath;
        this.addonClassLoader = addonClassLoader;
        CroppyLogger baseLogger = croppyLogger != null ? croppyLogger : NoOpCroppyLogger.INSTANCE;
        this.croppyLogger = baseLogger.scoped("Addon:" + this.description.id());
        this.logger = createBridgedJulLogger(this.description.id(), this.croppyLogger);
        this.hostPlugin = hostPlugin;
        this.core = core;
        this.managedExecutor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "CroppyAddon-" + description.id() + "-Worker");
            t.setDaemon(true);
            return t;
        });
    }

    public PaperAddonContext(AddonDescription description,
                             Path dataFolder,
                             Logger logger,
                             Plugin hostPlugin,
                             CroppyCore core) {
        this(description, dataFolder, null, null, logger, hostPlugin, core);
    }

    public PaperAddonContext(AddonDescription description,
                             Path dataFolder,
                             Path addonSourcePath,
                             ClassLoader addonClassLoader,
                             Logger logger,
                             Plugin hostPlugin,
                             CroppyCore core) {
        this.description = Objects.requireNonNull(description, "description cannot be null");
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder cannot be null");
        this.addonSourcePath = addonSourcePath;
        this.addonClassLoader = addonClassLoader;
        this.logger = logger != null ? logger : Logger.getLogger("Croppy-" + description.id());
        this.croppyLogger = new JulCroppyLogger(this.logger);
        this.hostPlugin = hostPlugin;
        this.core = core;
        this.managedExecutor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "CroppyAddon-" + description.id() + "-Worker");
            t.setDaemon(true);
            return t;
        });
    }

    private static Logger createBridgedJulLogger(String addonId, CroppyLogger scopedLogger) {
        Logger bridged = new Logger("Croppy-" + addonId, null) {};
        bridged.setUseParentHandlers(false);
        bridged.setLevel(Level.ALL);
        bridged.addHandler(new CroppyBridgeHandler(scopedLogger));
        return bridged;
    }

    private static final class CroppyBridgeHandler extends Handler {
        private final CroppyLogger target;

        private CroppyBridgeHandler(CroppyLogger target) {
            this.target = Objects.requireNonNull(target, "target cannot be null");
            setLevel(Level.ALL);
        }

        @Override
        public void publish(LogRecord record) {
            if (record == null || !isLoggable(record)) {
                return;
            }
            LogLevel level = mapLevel(record.getLevel());
            String message = formatRecordMessage(record);
            Throwable thrown = record.getThrown();
            if (thrown != null) {
                target.log(level, LogChannel.ADDON, () -> message, thrown);
            } else {
                target.log(level, LogChannel.ADDON, () -> message);
            }
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() throws SecurityException {
        }

        private static LogLevel mapLevel(Level julLevel) {
            if (julLevel == null) {
                return LogLevel.INFO;
            }
            int value = julLevel.intValue();
            if (value >= Level.SEVERE.intValue()) {
                return LogLevel.ERROR;
            }
            if (value >= Level.WARNING.intValue()) {
                return LogLevel.WARN;
            }
            if (value >= Level.INFO.intValue()) {
                return LogLevel.INFO;
            }
            if (value >= Level.FINE.intValue()) {
                return LogLevel.DEBUG;
            }
            return LogLevel.TRACE;
        }

        private static String formatRecordMessage(LogRecord record) {
            String raw = record.getMessage();
            if (raw == null) {
                return "";
            }
            Object[] params = record.getParameters();
            if (params == null || params.length == 0) {
                return raw;
            }
            try {
                return MessageFormat.format(raw, params);
            } catch (IllegalArgumentException ignored) {
                return raw;
            }
        }
    }

    public void setAddonClassLoader(ClassLoader addonClassLoader) {
        this.addonClassLoader = addonClassLoader;
    }

    public void setExtractionPolicy(AddonExtractionPolicy extractionPolicy) {
        this.extractionPolicy = extractionPolicy != null ? extractionPolicy : AddonExtractionPolicy.defaults();
    }

    public void setLocalization(DefaultMessageCatalog catalog, AddonTranslations translations, AddonMessenger messenger) {
        this.messageCatalog = catalog;
        this.translations = translations;
        this.messenger = messenger != null ? messenger : AddonMessenger.noOp();
    }

    public DefaultMessageCatalog getMessageCatalog() {
        return messageCatalog;
    }

    @Override
    public AddonTranslations getTranslations() {
        return translations != null ? translations : AddonTranslations.empty(description.namespace());
    }

    @Override
    public AddonMessenger getMessenger() {
        return messenger != null ? messenger : AddonMessenger.noOp();
    }

    @Override
    public AddonDescription getDescription() {
        return description;
    }

    @Override
    public Logger getLogger() {
        return logger;
    }

    @Override
    public CroppyLogger getCroppyLogger() {
        return croppyLogger;
    }

    @Override
    public Path getDataFolder() {
        return dataFolder;
    }

    @Override
    public SpeciesRegistry getSpeciesRegistry() {
        return core != null ? core.getSpeciesRegistry() : null;
    }

    @Override
    public ItemRegistry getItemRegistry() {
        return core != null ? core.getItemRegistry() : null;
    }

    @Override
    public ItemCategoryRegistry getItemCategoryRegistry() {
        return core != null ? core.getItemCategoryRegistry() : null;
    }

    @Override
    public FertilizerRegistry getFertilizerRegistry() {
        return null;
    }

    @Override
    public RecipeRegistry getRecipeRegistry() {
        return core != null ? core.getRecipeRegistry() : null;
    }

    @Override
    public CraftingRecipeRegistry getCraftingRecipeRegistry() {
        return core != null ? core.getCraftingRecipeRegistry() : null;
    }

    @Override
    public RecipeCategoryRegistry getRecipeCategoryRegistry() {
        return core != null ? core.getRecipeCategoryRegistry() : null;
    }

    @Override
    public ProcessRegistry getProcessRegistry() {
        return core != null ? core.getProcessRegistry() : null;
    }

    @Override
    public StationRegistry getStationRegistry() {
        return core != null ? core.getStationRegistry() : null;
    }

    @Override
    public InteractionRegistry getInteractionRegistry() {
        return core != null ? core.getInteractionRegistry() : null;
    }

    @Override
    public RuleRegistry getRuleRegistry() {
        return core != null ? core.getRuleRegistry() : null;
    }

    @Override
    public MenuRegistry getMenuRegistry() {
        return core != null ? core.getMenuRegistry() : null;
    }

    @Override
    public DataTypeRegistry getDataTypeRegistry() {
        return core != null ? core.getDataTypeRegistry() : null;
    }

    @Override
    public RecipeDiscoveryEngine getRecipeDiscoveryEngine() {
        return core != null ? core.getRecipeDiscoveryEngine() : null;
    }

    @Override
    public ItemMetadataRegistry getItemMetadataRegistry() {
        return core != null ? core.getItemMetadataRegistry() : null;
    }

    @Override
    public StationActionRegistry getStationActionRegistry() {
        return core != null ? core.getStationActionRegistry() : null;
    }

    @Override
    public ConsumeEffectRegistry getConsumeEffectRegistry() {
        if (core == null || core.getConsumeEffectRegistry() == null) {
            return null;
        }
        ConsumeEffectRegistry delegate = core.getConsumeEffectRegistry();
        return new ConsumeEffectRegistry() {
            @Override
            public void register(ConsumeEffectHandler entry) {
                delegate.register(entry);
                registeredConsumeEffects.add(entry.getKey());
            }

            @Override
            public java.util.Optional<ConsumeEffectHandler> get(Key key) {
                return delegate.get(key);
            }

            @Override
            public boolean contains(Key key) {
                return delegate.contains(key);
            }

            @Override
            public java.util.Collection<ConsumeEffectHandler> values() {
                return delegate.values();
            }

            @Override
            public int size() {
                return delegate.size();
            }

            @Override
            public void clear() {
                for (Key key : registeredConsumeEffects) {
                    delegate.unregister(key);
                }
                registeredConsumeEffects.clear();
            }

            @Override
            public boolean unregister(Key key) {
                boolean removed = delegate.unregister(key);
                registeredConsumeEffects.remove(key);
                return removed;
            }
        };
    }

    @Override
    public StatusEffectRegistry getStatusEffectRegistry() {
        if (core == null || core.getStatusEffectRegistry() == null) {
            return null;
        }
        StatusEffectRegistry delegate = core.getStatusEffectRegistry();
        return new StatusEffectRegistry() {
            @Override
            public void register(CustomStatusEffect entry) {
                delegate.register(entry);
                registeredStatusEffects.add(entry.getKey());
            }

            @Override
            public java.util.Optional<CustomStatusEffect> get(Key key) {
                return delegate.get(key);
            }

            @Override
            public boolean contains(Key key) {
                return delegate.contains(key);
            }

            @Override
            public java.util.Collection<CustomStatusEffect> values() {
                return delegate.values();
            }

            @Override
            public int size() {
                return delegate.size();
            }

            @Override
            public void clear() {
                for (Key key : registeredStatusEffects) {
                    delegate.unregister(key);
                    if (core.getPlayerEffectService() != null) {
                        core.getPlayerEffectService().purgeEffectDefinition(key);
                    }
                }
                registeredStatusEffects.clear();
            }

            @Override
            public boolean unregister(Key key) {
                boolean removed = delegate.unregister(key);
                registeredStatusEffects.remove(key);
                if (removed && core.getPlayerEffectService() != null) {
                    core.getPlayerEffectService().purgeEffectDefinition(key);
                }
                return removed;
            }
        };
    }

    @Override
    public PlayerEffectService getPlayerEffectService() {
        return core != null ? core.getPlayerEffectService() : null;
    }

    @Override
    public PaintingRegistry getPaintingRegistry() {
        return core != null ? core.getPaintingRegistry() : null;
    }

    @Override
    public GlyphRegistry getGlyphRegistry() {
        if (core == null || core.getGlyphRegistry() == null) {
            return null;
        }
        GlyphRegistry delegate = core.getGlyphRegistry();
        return new GlyphRegistry() {
            @Override
            public void register(GlyphDefinition entry) {
                delegate.register(entry);
                registeredGlyphs.add(entry.getKey());
            }

            @Override
            public Optional<GlyphDefinition> get(Key key) {
                return delegate.get(key);
            }

            @Override
            public boolean contains(Key key) {
                return delegate.contains(key);
            }

            @Override
            public java.util.Collection<GlyphDefinition> values() {
                return delegate.values();
            }

            @Override
            public int size() {
                return delegate.size();
            }

            @Override
            public void clear() {
                for (Key key : registeredGlyphs) {
                    delegate.unregister(key);
                }
                registeredGlyphs.clear();
            }

            @Override
            public boolean unregister(Key key) {
                boolean removed = delegate.unregister(key);
                registeredGlyphs.remove(key);
                return removed;
            }

            @Override
            public Optional<Character> getCodepoint(Key key) {
                return delegate.getCodepoint(key);
            }

            @Override
            public java.util.Map<Key, Character> getAssignedCodepoints() {
                return delegate.getAssignedCodepoints();
            }
        };
    }

    @Override
    public GuideRegistry getGuideRegistry() {
        if (core == null || core.getGuideRegistry() == null) {
            return null;
        }
        GuideRegistry delegate = core.getGuideRegistry();
        return new GuideRegistry() {
            @Override
            public void register(GuideDefinition entry) {
                delegate.register(entry);
                registeredGuides.add(entry.getKey());
            }

            @Override
            public Optional<GuideDefinition> get(Key key) {
                return delegate.get(key);
            }

            @Override
            public boolean contains(Key key) {
                return delegate.contains(key);
            }

            @Override
            public java.util.Collection<GuideDefinition> values() {
                return delegate.values();
            }

            @Override
            public int size() {
                return delegate.size();
            }

            @Override
            public void clear() {
                for (Key key : registeredGuides) {
                    delegate.unregister(key);
                }
                registeredGuides.clear();
            }

            @Override
            public boolean unregister(Key key) {
                boolean removed = delegate.unregister(key);
                registeredGuides.remove(key);
                return removed;
            }

            @Override
            public java.util.List<GuideDefinition> getOrdered() {
                return delegate.getOrdered();
            }

            @Override
            public java.util.List<GuideDefinition> getByCategory(Key categoryKey) {
                return delegate.getByCategory(categoryKey);
            }
        };
    }

    @Override
    public SoundRegistry getSoundRegistry() {
        if (core == null || core.getSoundRegistry() == null) {
            return null;
        }
        SoundRegistry delegate = core.getSoundRegistry();
        return new SoundRegistry() {
            @Override
            public void register(SoundDefinition entry) {
                delegate.register(entry);
                registeredSounds.add(entry.getKey());
            }

            @Override
            public Optional<SoundDefinition> get(Key key) {
                return delegate.get(key);
            }

            @Override
            public boolean contains(Key key) {
                return delegate.contains(key);
            }

            @Override
            public java.util.Collection<SoundDefinition> values() {
                return delegate.values();
            }

            @Override
            public int size() {
                return delegate.size();
            }

            @Override
            public void clear() {
                for (Key key : registeredSounds) {
                    delegate.unregister(key);
                }
                registeredSounds.clear();
            }

            @Override
            public boolean unregister(Key key) {
                boolean removed = delegate.unregister(key);
                registeredSounds.remove(key);
                return removed;
            }
        };
    }

    @Override
    public Optional<DatabaseService> getDatabaseService() {
        if (core == null) {
            return Optional.empty();
        }
        return core.getService(DatabaseService.class)
                .map(db -> db.scoped("addon_" + DatabaseService.sanitizeIdentifier(description.id()) + "_"));
    }

    @Override
    public void registerProcessListener(ProcessListener listener) {
        Objects.requireNonNull(listener, "listener cannot be null");
        if (core != null) {
            core.getProcessEngine().addListener(listener);
            registeredProcessListeners.add(listener);
        }
    }

    @Override
    public void registerStationTickListener(Key stationKey, StationTickListener listener) {
        Objects.requireNonNull(stationKey, "stationKey cannot be null");
        Objects.requireNonNull(listener, "listener cannot be null");
        if (core != null) {
            core.getStationTickRegistry().register(stationKey, listener);
            registeredStationTickListeners
                    .computeIfAbsent(stationKey, k -> ConcurrentHashMap.newKeySet())
                    .add(listener);
        }
    }

    @Override
    public Optional<StationService> getStationService() {
        if (core == null) {
            return Optional.empty();
        }
        return Optional.of(new dev.darkblade.croppy.platform.paper.station.PaperStationService(core));
    }

    @Override
    public Optional<SoundService> getSoundService() {
        if (core == null) {
            return Optional.empty();
        }
        return core.getService(SoundService.class);
    }

    @Override
    public void runAsync(Runnable task) {
        Objects.requireNonNull(task, "task cannot be null");
        if (!managedExecutor.isShutdown()) {
            managedExecutor.submit(task);
        }
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> Optional<T> getPlatformAdapter(Class<T> adapterType) {
        if (adapterType.isInstance(this)) {
            return Optional.of((T) this);
        }
        if (hostPlugin != null && adapterType.isInstance(hostPlugin)) {
            return Optional.of((T) hostPlugin);
        }
        if (config instanceof PaperAddonConfig paperConfig) {
            if (adapterType.isInstance(paperConfig.getConfigurationSection())) {
                return Optional.of((T) paperConfig.getConfigurationSection());
            }
        }
        return Optional.empty();
    }

    @Override
    public synchronized dev.darkblade.croppy.api.addon.AddonConfig getConfig() {
        if (config == null) {
            Path configFile = dataFolder.resolve("config.yml");
            try {
                this.config = new PaperAddonConfig(configFile, croppyLogger);
            } catch (Throwable t) {
                // Fallback to pure core YamlAddonConfig if Bukkit runtime is absent in tests
                this.config = new dev.darkblade.croppy.core.addon.YamlAddonConfig(configFile, croppyLogger);
            }
        }
        return config;
    }

    @Override
    public synchronized void reloadConfig() {
        if (config != null) {
            config.reload();
        } else {
            getConfig();
        }
    }

    @Override
    public synchronized void saveConfig() {
        if (config != null) {
            config.save();
        }
    }

    @Override
    public synchronized void saveDefaultConfig() {
        if (!extractionPolicy.shouldExtract(description.id(), AddonResourceCategory.CONFIG)) {
            croppyLogger.debug(LogChannel.ADDON, () ->
                    "Skipping default config.yml extraction for addon '" + description.id() + "' (disabled by addons.extraction.config)");
            return;
        }
        Path targetFile = dataFolder.resolve("config.yml");
        if (java.nio.file.Files.exists(targetFile)) {
            return;
        }

        java.io.InputStream in = null;

        // 1. Check direct addon source archive/directory first
        if (addonSourcePath != null) {
            if (java.nio.file.Files.isRegularFile(addonSourcePath)
                    && (addonSourcePath.toString().endsWith(".jar") || addonSourcePath.toString().endsWith(".zip"))) {
                try (java.util.jar.JarFile jar = new java.util.jar.JarFile(addonSourcePath.toFile())) {
                    java.util.jar.JarEntry entry = jar.getJarEntry("config.yml");
                    if (entry != null) {
                        byte[] bytes = jar.getInputStream(entry).readAllBytes();
                        in = new java.io.ByteArrayInputStream(bytes);
                    }
                } catch (java.io.IOException e) {
                    croppyLogger.warn(LogChannel.ADDON, "Failed to read config.yml from JAR " + addonSourcePath, e);
                }
            } else if (java.nio.file.Files.isDirectory(addonSourcePath) && !addonSourcePath.equals(dataFolder)) {
                Path src = addonSourcePath.resolve("config.yml");
                if (java.nio.file.Files.exists(src)) {
                    try {
                        byte[] bytes = java.nio.file.Files.readAllBytes(src);
                        in = new java.io.ByteArrayInputStream(bytes);
                    } catch (java.io.IOException e) {
                        croppyLogger.warn(LogChannel.ADDON, "Failed to read config.yml from " + src, e);
                    }
                }
            }
        }

        // 2. Fallback to addon class loader (which enforces child-first and isolates host config.yml)
        if (in == null && addonClassLoader != null) {
            in = addonClassLoader.getResourceAsStream("config.yml");
        }

        if (in != null) {
            try (java.io.InputStream stream = in) {
                if (targetFile.getParent() != null && !java.nio.file.Files.exists(targetFile.getParent())) {
                    java.nio.file.Files.createDirectories(targetFile.getParent());
                }
                java.nio.file.Files.copy(stream, targetFile);
                croppyLogger.debug(LogChannel.ADDON, () ->
                        "Extracted default config.yml for addon '" + description.id() + "' to " + targetFile);
                if (config != null) {
                    config.reload();
                }
            } catch (java.io.IOException e) {
                croppyLogger.error(LogChannel.ADDON, "Failed to extract default config.yml for addon '" + description.id() + "'", e);
            }
        }
    }

    /**
     * Registers a Bukkit listener and tracks it for automated removal on disable.
     *
     * @param listener the Bukkit event listener
     */
    public void registerListener(Listener listener) {
        Objects.requireNonNull(listener, "listener cannot be null");
        if (hostPlugin != null && hostPlugin.getServer() != null) {
            hostPlugin.getServer().getPluginManager().registerEvents(listener, hostPlugin);
        }
        registeredListeners.add(listener);
    }

    public void trackTask(BukkitTask task) {
        if (task != null) {
            registeredTasks.add(task);
        }
    }

    public void trackSpecies(Key key) {
        if (key != null) registeredSpecies.add(key);
    }

    public void trackItem(Key key) {
        if (key != null) registeredItems.add(key);
    }

    public void trackRecipe(Key key) {
        if (key != null) registeredRecipes.add(key);
    }

    public void trackCraftingRecipe(Key key) {
        if (key != null) registeredCraftingRecipes.add(key);
    }

    public void trackCategory(Key key) {
        if (key != null) registeredCategories.add(key);
    }

    public void trackItemCategory(Key key) {
        if (key != null) registeredItemCategories.add(key);
    }

    public void trackProcess(Key key) {
        if (key != null) registeredProcesses.add(key);
    }

    public void trackStation(Key key) {
        if (key != null) registeredStations.add(key);
    }

    public void trackMenu(Key key) {
        if (key != null) registeredMenus.add(key);
    }

    public void trackInteraction(Key key) {
        if (key != null) registeredInteractions.add(key);
    }

    public void trackPainting(Key key) {
        if (key != null) registeredPaintings.add(key);
    }

    public void trackGrowthModifier(GrowthModifier modifier) {
        if (modifier != null) registeredGrowthModifiers.add(modifier);
    }

    public Set<Listener> getRegisteredListeners() {
        return Collections.unmodifiableSet(registeredListeners);
    }

    public Set<BukkitTask> getRegisteredTasks() {
        return Collections.unmodifiableSet(registeredTasks);
    }

    public Set<Key> getRegisteredSpecies() {
        return Collections.unmodifiableSet(registeredSpecies);
    }

    public Set<Key> getRegisteredItems() {
        return Collections.unmodifiableSet(registeredItems);
    }

    public Set<Key> getRegisteredRecipes() {
        return Collections.unmodifiableSet(registeredRecipes);
    }

    public Set<Key> getRegisteredCraftingRecipes() {
        return Collections.unmodifiableSet(registeredCraftingRecipes);
    }

    public Set<Key> getRegisteredCategories() {
        return Collections.unmodifiableSet(registeredCategories);
    }

    public Set<Key> getRegisteredItemCategories() {
        return Collections.unmodifiableSet(registeredItemCategories);
    }

    public Set<Key> getRegisteredProcesses() {
        return Collections.unmodifiableSet(registeredProcesses);
    }

    public Set<Key> getRegisteredStations() {
        return Collections.unmodifiableSet(registeredStations);
    }

    public Set<Key> getRegisteredMenus() {
        return Collections.unmodifiableSet(registeredMenus);
    }

    public Set<Key> getRegisteredPaintings() {
        return Collections.unmodifiableSet(registeredPaintings);
    }

    public void trackGlyph(Key key) {
        if (key != null) {
            registeredGlyphs.add(key);
        }
    }

    public Set<Key> getRegisteredGlyphs() {
        return Collections.unmodifiableSet(registeredGlyphs);
    }

    public void trackGuide(Key key) {
        if (key != null) {
            registeredGuides.add(key);
        }
    }

    public Set<Key> getRegisteredGuides() {
        return Collections.unmodifiableSet(registeredGuides);
    }

    public void trackSound(Key key) {
        if (key != null) {
            registeredSounds.add(key);
        }
    }

    public Set<Key> getRegisteredSounds() {
        return Collections.unmodifiableSet(registeredSounds);
    }

    public Set<Key> getRegisteredInteractions() {
        return Collections.unmodifiableSet(registeredInteractions);
    }

    public Set<Key> getRegisteredConsumeEffects() {
        return Collections.unmodifiableSet(registeredConsumeEffects);
    }

    public Set<Key> getRegisteredStatusEffects() {
        return Collections.unmodifiableSet(registeredStatusEffects);
    }

    public Set<GrowthModifier> getRegisteredGrowthModifiers() {
        return Collections.unmodifiableSet(registeredGrowthModifiers);
    }

    public Set<ProcessListener> getRegisteredProcessListeners() {
        return Collections.unmodifiableSet(registeredProcessListeners);
    }

    public ExecutorService getManagedExecutor() {
        return managedExecutor;
    }

    /**
     * Shuts down the managed executor and awaits brief termination.
     */
    public void shutdownExecutor() {
        if (core != null) {
            for (ProcessListener listener : registeredProcessListeners) {
                core.getProcessEngine().removeListener(listener);
            }
            registeredProcessListeners.clear();
            registeredStationTickListeners.forEach((stationKey, listeners) -> {
                for (StationTickListener listener : listeners) {
                    core.getStationTickRegistry().unregister(stationKey, listener);
                }
            });
            registeredStationTickListeners.clear();
        }
        managedExecutor.shutdownNow();
        try {
            if (!managedExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                croppyLogger.warn(LogChannel.ADDON, "Managed executor for addon '" + description.id() + "' did not terminate within timeout.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
