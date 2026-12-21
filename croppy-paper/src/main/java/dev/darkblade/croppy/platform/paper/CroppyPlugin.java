package dev.darkblade.croppy.platform.paper;

import dev.darkblade.croppy.api.crop.CropInstance;
import dev.darkblade.croppy.api.fertilizer.Fertilizer;
import dev.darkblade.croppy.api.fertilizer.FertilizerRegistry;
import dev.darkblade.croppy.api.species.Species;
import dev.darkblade.croppy.api.species.StageDefinition;
import dev.darkblade.croppy.api.storage.CropStorage;
import dev.darkblade.croppy.api.storage.DatabaseService;
import dev.darkblade.croppy.api.world.ChunkPosition;
import dev.darkblade.croppy.core.CroppyCore;
import dev.darkblade.croppy.core.fertilizer.DefaultFertilizerRegistry;
import dev.darkblade.croppy.core.fertilizer.YamlFertilizerLoader;
import dev.darkblade.croppy.core.growth.FertilizerGrowthModifier;
import dev.darkblade.croppy.core.growth.GrowthEngine;
import dev.darkblade.croppy.core.item.YamlItemLoader;
import dev.darkblade.croppy.core.species.YamlSpeciesLoader;
import dev.darkblade.croppy.platform.paper.command.CroppyCommands;
import dev.darkblade.croppy.platform.paper.command.parser.SpeciesParser;
import dev.darkblade.croppy.platform.paper.config.PluginConfig;
import dev.darkblade.croppy.platform.paper.event.CropGrowEvent;
import dev.darkblade.croppy.platform.paper.fertilizer.FertilizerService;
import dev.darkblade.croppy.platform.paper.growth.PaperDisplaySynchronizer;
import dev.darkblade.croppy.platform.paper.growth.PaperEnvironmentProvider;
import dev.darkblade.croppy.platform.paper.growth.PaperGrowthTicker;
import dev.darkblade.croppy.platform.paper.command.parser.KeyParser;
import dev.darkblade.croppy.platform.paper.command.parser.SpeciesParser;
import dev.darkblade.croppy.platform.paper.growth.RainHydrationTask;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import dev.darkblade.croppy.platform.paper.listener.ChunkLifecycleListener;
import dev.darkblade.croppy.platform.paper.listener.CropBreakListener;
import dev.darkblade.croppy.platform.paper.listener.CropGrowthListener;
import dev.darkblade.croppy.platform.paper.listener.CropPhysicsListener;
import dev.darkblade.croppy.platform.paper.listener.CropPlantListener;
import dev.darkblade.croppy.platform.paper.listener.FertilizerListener;
import dev.darkblade.croppy.platform.paper.listener.InspectionToolListener;
import dev.darkblade.croppy.platform.paper.listener.TimeSkipListener;
import dev.darkblade.croppy.platform.paper.listener.WateringListener;
import dev.darkblade.croppy.platform.paper.service.CropInspectorService;
import dev.darkblade.croppy.platform.paper.storage.CropStorageFactory;
import dev.darkblade.croppy.platform.paper.storage.LibbyDependencyLoader;
import dev.darkblade.croppy.platform.paper.watering.DailyTransitionService;
import dev.darkblade.croppy.platform.paper.watering.WateringCanService;
import io.leangen.geantyref.TypeToken;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.command.CommandSender;
import org.bukkit.scheduler.BukkitTask;
import org.incendo.cloud.exception.ArgumentParseException;
import org.incendo.cloud.exception.InvalidCommandSenderException;
import org.incendo.cloud.exception.InvalidSyntaxException;
import org.incendo.cloud.exception.NoPermissionException;
import org.incendo.cloud.annotations.AnnotationParser;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.PaperSimpleSenderMapper;
import org.incendo.cloud.paper.util.sender.Source;

import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.platform.paper.logging.ConsoleLifecycleReporter;
import dev.darkblade.croppy.platform.paper.logging.ConsoleLifecycleReporter.PhaseStatus;
import dev.darkblade.croppy.platform.paper.logging.LogStyle;
import dev.darkblade.croppy.platform.paper.logging.PaperCroppyLogger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Main Paper plugin adapter bridging server lifecycle events to the decoupled
 * core.
 */
public class CroppyPlugin extends JavaPlugin {

    private static final int TOTAL_STARTUP_PHASES = 7;

    private PaperCroppyLogger croppyLogger;
    private ConsoleLifecycleReporter lifecycleReporter;

    private CroppyCore core;
    private CropStorage storage;
    private dev.darkblade.croppy.platform.paper.storage.SqliteDatabaseService databaseService;
    private LibbyDependencyLoader libbyLoader;
    private PaperGrowthTicker growthTicker;
    private PaperEnvironmentProvider environmentProvider;
    private PaperDisplaySynchronizer displaySynchronizer;
    private PluginConfig pluginConfig;
    private CropInspectorService inspectorService;
    private dev.darkblade.croppy.platform.paper.service.CropTargetResolver cropTargetResolver;

    // Soil moisture & fertilizer services
    private ItemFactory itemFactory;
    private dev.darkblade.croppy.platform.paper.item.PaperItemUpdateService itemUpdateService;
    private dev.darkblade.croppy.platform.paper.menu.editor.ItemEditorMenuController itemEditorController;
    private FertilizerRegistry fertilizerRegistry;
    private FertilizerService fertilizerService;
    private WateringCanService wateringCanService;
    private DailyTransitionService dailyTransitionService;
    private BukkitTask rainTask;

    // Station & Process services
    private dev.darkblade.croppy.api.storage.StationStorage stationStorage;
    private dev.darkblade.croppy.platform.paper.station.PaperStationTicker stationTicker;
    private dev.darkblade.croppy.platform.paper.station.display.PacketEventsStationRenderer packetStationRenderer;
    private dev.darkblade.croppy.platform.paper.station.display.StationViewerTracker stationViewerTracker;
    private dev.darkblade.croppy.platform.paper.menu.PaperMenuRenderer menuRenderer;
    private dev.darkblade.croppy.platform.paper.menu.PaperMenuTicker menuTicker;
    private dev.darkblade.croppy.platform.paper.menu.PaperMenuListener menuListener;
    private dev.darkblade.croppy.platform.paper.menu.PaperMenuService menuService;
    private dev.darkblade.croppy.platform.paper.prompt.ChatPromptService chatPromptService;
    private dev.darkblade.croppy.platform.paper.fuel.PaperFuelService fuelService;
    private BukkitTask menuTickerTask;
    private dev.darkblade.croppy.platform.paper.station.listener.StationInteractListener stationInteractListener;
    private dev.darkblade.croppy.platform.paper.station.listener.StationBlockListener stationBlockListener;
    private dev.darkblade.croppy.platform.paper.i18n.PaperMessageService messageService;
    private dev.darkblade.croppy.platform.paper.sound.PaperSoundService soundService;

    // Recipe & Discovery services
    private dev.darkblade.croppy.api.storage.RecipeKnowledgeStorage recipeStorage;
    private dev.darkblade.croppy.platform.paper.menu.CompendiumMenuController compendiumController;
    private dev.darkblade.croppy.platform.paper.menu.CompendiumHubController compendiumHubController;
    private dev.darkblade.croppy.platform.paper.menu.CraftingMenuController craftingMenuController;
    private dev.darkblade.croppy.platform.paper.menu.CraftingDetailMenuController craftingDetailController;
    private dev.darkblade.croppy.platform.paper.menu.GuideBookRenderer guideBookRenderer;
    private dev.darkblade.croppy.platform.paper.menu.GuideMenuController guideMenuController;
    private dev.darkblade.croppy.platform.paper.menu.ItemCatalogController itemCatalogController;
    private dev.darkblade.croppy.platform.paper.menu.RecipeDetailMenuController recipeDetailController;
    private dev.darkblade.croppy.platform.paper.discovery.StationExperimentationHandler experimentationHandler;
    private dev.darkblade.croppy.platform.paper.discovery.DiscoveryFeedbackHelper feedbackHelper;

    // 3D Virtual Block Display services
    private dev.darkblade.croppy.platform.paper.display.PacketEventsBlockRenderer packetBlockRenderer;
    private dev.darkblade.croppy.platform.paper.display.VirtualBlockDisplayTracker virtualBlockDisplayTracker;
    private dev.darkblade.croppy.platform.paper.display.VirtualInteractionPacketListener virtualInteractionListener;
    private dev.darkblade.croppy.platform.paper.station.listener.StationVirtualInteractionPacketListener stationVirtualInteractionListener;
    private BukkitTask displayTrackerTask;

    // External Integrations
    private dev.darkblade.croppy.integration.common.IntegrationManager integrationManager;
    private dev.darkblade.croppy.api.protection.ProtectionPort protectionPort = dev.darkblade.croppy.integration.common.NoOpProtectionAdapter.INSTANCE;
    private dev.darkblade.croppy.api.economy.EconomyPort economyPort = dev.darkblade.croppy.integration.common.NoOpEconomyAdapter.INSTANCE;

    // Addon System
    private dev.darkblade.croppy.platform.paper.addon.PaperAddonManager addonManager;
    private dev.darkblade.croppy.platform.paper.resourcepack.PaperResourcePackService resourcePackService;
    private dev.darkblade.croppy.platform.paper.update.PaperUpdateService updateService;
    private dev.darkblade.croppy.platform.paper.crafting.PaperCraftingRecipeService craftingRecipeService;

    // Consumables & Status Effects
    private dev.darkblade.croppy.core.consumable.ConsumptionEvaluator consumptionEvaluator;
    private dev.darkblade.croppy.platform.paper.effect.PdcPlayerEffectStorage playerEffectStorage;
    private dev.darkblade.croppy.platform.paper.effect.PaperEffectTicker effectTicker;
    private dev.darkblade.croppy.platform.paper.effect.PaperIntoxicationEffect intoxicationEffect;
    private dev.darkblade.croppy.platform.paper.effect.PaperHangoverEffect hangoverEffect;

    public dev.darkblade.croppy.platform.paper.crafting.PaperCraftingRecipeService getCraftingRecipeService() {
        return craftingRecipeService;
    }

    public dev.darkblade.croppy.platform.paper.addon.PaperAddonManager getAddonManager() {
        return addonManager;
    }

    public dev.darkblade.croppy.platform.paper.resourcepack.PaperResourcePackService getResourcePackService() {
        return resourcePackService;
    }

    public dev.darkblade.croppy.api.update.UpdateService getUpdateService() {
        return updateService;
    }

    public PaperCroppyLogger getCroppyLogger() {
        return ensureLoggerInitialized();
    }

    private synchronized PaperCroppyLogger ensureLoggerInitialized() {
        if (this.croppyLogger == null) {
            this.croppyLogger = new PaperCroppyLogger(getComponentLogger());
        }
        if (this.lifecycleReporter == null) {
            this.lifecycleReporter = new ConsoleLifecycleReporter(
                    () -> this.pluginConfig != null ? this.pluginConfig.getLoggingStyle() : LogStyle.RICH,
                    this.croppyLogger,
                    component -> getServer().getConsoleSender().sendMessage(component));
        }
        return this.croppyLogger;
    }

    private static long elapsedMillis(long startNanos) {
        return Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
    }

    private PhaseStatus resolvePhaseStatus(int warningsBefore, int errorsBefore) {
        if (this.croppyLogger.getErrorCount() > errorsBefore) {
            return PhaseStatus.ERROR;
        }
        if (this.croppyLogger.getWarningCount() > warningsBefore) {
            return PhaseStatus.WARN;
        }
        return PhaseStatus.OK;
    }

    private void runPhase(int index, String label, java.util.function.Supplier<String> action) {
        long startNanos = System.nanoTime();
        int warningsBefore = this.croppyLogger.getWarningCount();
        int errorsBefore = this.croppyLogger.getErrorCount();
        try {
            String summary = action.get();
            PhaseStatus status = resolvePhaseStatus(warningsBefore, errorsBefore);
            this.lifecycleReporter.emitPhase(index, TOTAL_STARTUP_PHASES, label, summary,
                    elapsedMillis(startNanos), status);
        } catch (RuntimeException e) {
            this.lifecycleReporter.emitPhase(index, TOTAL_STARTUP_PHASES, label,
                    "Failed: " + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName()),
                    elapsedMillis(startNanos), PhaseStatus.ERROR);
            throw e;
        }
    }

    private String summarizeIntegrations() {
        if (this.integrationManager == null) {
            return "None configured";
        }
        List<String> activeNames = new ArrayList<>();
        for (dev.darkblade.croppy.integration.common.CroppyIntegration integration : this.integrationManager.getAllIntegrations()) {
            if (this.integrationManager.isActive(integration.id())) {
                activeNames.add(integration.id());
            }
        }
        if (activeNames.isEmpty()) {
            return "None active";
        }
        return activeNames.size() + " active (" + String.join(", ", activeNames) + ")";
    }

    private String summarizeAddons() {
        if (this.addonManager == null) {
            return "0 enabled";
        }
        Collection<dev.darkblade.croppy.api.addon.AddonDescription> discovered = this.addonManager.getDiscoveredAddons();
        int enabledCount = 0;
        for (dev.darkblade.croppy.api.addon.AddonDescription desc : discovered) {
            if (this.addonManager.getState(desc.id()) == dev.darkblade.croppy.api.addon.AddonState.ENABLED) {
                enabledCount++;
            }
        }
        return enabledCount + "/" + discovered.size() + " enabled";
    }

    @Override
    public void onLoad() {
        PaperCroppyLogger logger = ensureLoggerInitialized();
        saveDefaultConfig();
        this.pluginConfig = new PluginConfig();
        this.pluginConfig.load(getConfig(), logger);
        logger.applyConfig(this.pluginConfig.getLoggingLevel(), this.pluginConfig.getLoggingDebugChannels());

        this.integrationManager = new dev.darkblade.croppy.integration.common.IntegrationManager(logger);

        // Register WorldGuard integration early in onLoad for custom flag registration
        dev.darkblade.croppy.integration.worldguard.WorldGuardIntegration wg = new dev.darkblade.croppy.integration.worldguard.WorldGuardIntegration(
                logger,
                this.pluginConfig.isWorldGuardEnabled(),
                this.pluginConfig.isWorldGuardUseCustomFlags());
        this.integrationManager.register(wg);
        this.integrationManager.onLoad();
    }

    @Override
    public void onEnable() {
        long totalStartNanos = System.nanoTime();
        PaperCroppyLogger logger = ensureLoggerInitialized();
        saveDefaultConfig();

        if (this.pluginConfig == null) {
            this.pluginConfig = new PluginConfig();
            this.pluginConfig.load(getConfig(), logger);
        }
        logger.applyConfig(this.pluginConfig.getLoggingLevel(), this.pluginConfig.getLoggingDebugChannels());
        logger.resetCounters();

        this.lifecycleReporter.emitStartupBanner(
                getPluginMeta().getVersion(),
                getServer().getName() + " " + getServer().getMinecraftVersion(),
                System.getProperty("java.version"));

        if (!dev.darkblade.croppy.platform.paper.compat.MinecraftVersionGuard.logAndCheckProceed(
                dev.darkblade.croppy.platform.paper.compat.MinecraftVersionGuard.evaluateRuntime(getServer()),
                logger)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.core = new CroppyCore(logger);
        try {
            preloadShutdownClasses();
            this.core.initialize();

            runPhase(1, "Integrations", () -> {
                setupIntegrations();
                return summarizeIntegrations();
            });

            runPhase(2, "Storage", () -> {
                this.libbyLoader = new LibbyDependencyLoader(this, logger);
                this.libbyLoader.loadDatabaseDrivers();
                this.storage = CropStorageFactory.create(this, libbyLoader, logger);
                this.core.setStorage(storage);
                String sqliteFile = getConfig().getString("storage.sqlite.file", "crops.db");
                int maxPoolSize = getConfig().getInt("storage.sqlite.pool.maximum-pool-size", 5);
                long connTimeout = getConfig().getLong("storage.sqlite.pool.connection-timeout", 30000L);
                this.databaseService = new dev.darkblade.croppy.platform.paper.storage.SqliteDatabaseService(
                        getDataFolder().toPath().resolve(sqliteFile), maxPoolSize, connTimeout, logger);
                this.core.registerService(DatabaseService.class, this.databaseService);
                this.stationStorage = new dev.darkblade.croppy.platform.paper.storage.PdcStationStorage(this,
                        core.getStationRegistry(), core.getDataTypeRegistry());
                return this.pluginConfig.getStorageType().toUpperCase(Locale.ROOT) + " backend ready";
            });

            runPhase(3, "Localization", () -> {
                int localesLoaded = setupLocalization();
                return localesLoaded + " locales (default: " + this.pluginConfig.getDefaultLocale() + ")";
            });

            runPhase(4, "Definitions", () -> {
                setupConsumableEffects();
                setupItemDefinitions();
                setupFertilizers();
                setupCropDefinitions();
                setupProcessDefinitions();
                setupRecipeDefinitions();
                setupMenuDefinitions();
                setupGlyphDefinitions();
                setupGuideDefinitions();
                setupSoundDefinitions();
                setupStationDefinitions();
                setupInteractionDefinitions();
                setupRuleDefinitions();
                setupCraftingRecipeDefinitions();
                int bootstrapPaintings = dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingRegistryBridge
                        .populateRuntimeRegistry(core.getPaintingRegistry());
                if (bootstrapPaintings > 0) {
                    logger.debug(LogChannel.LOADER,
                            () -> "Populated " + bootstrapPaintings + " bootstrap custom painting(s) into PaintingRegistry.");
                }
                return core.getItemRegistry().size() + " items, "
                        + core.getSpeciesRegistry().size() + " crops, "
                        + core.getStationRegistry().size() + " stations, "
                        + core.getRecipeRegistry().size() + " recipes"
                        + (bootstrapPaintings > 0 ? ", " + bootstrapPaintings + " paintings" : "");
            });

            runPhase(5, "Addons", () -> {
                setupAddonSystem();
                return summarizeAddons();
            });

            runPhase(6, "Resource Pack", () -> {
                setupResourcePackPipeline();
                return this.pluginConfig.isResourcePackServerEnabled()
                        ? "HTTP :" + this.pluginConfig.getResourcePackServerPort()
                        : "Merged pack ready";
            });

            runPhase(7, "Runtime", () -> {
                setupMenuServices();
                setupGrowthSimulation();
                startEffectTicker();
                int cropsRestored = loadActiveChunkCrops();
                int stationsRestored = loadActiveChunkStations();
                setupUpdateSubsystem();
                setupCommands();
                registerListeners();
                return cropsRestored + " crops, " + stationsRestored + " stations restored; tickers active";
            });

            this.lifecycleReporter.emitStartupComplete(getPluginMeta().getVersion(), elapsedMillis(totalStartNanos));
        } catch (Exception e) {
            logger.error(LogChannel.CORE, "Failed to initialize Croppy", e);
            this.lifecycleReporter.emitStartupComplete(getPluginMeta().getVersion(), elapsedMillis(totalStartNanos));
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    private void setupAddonSystem() {
        Path addonsDir = getDataFolder().toPath().resolve("addons");
        if (!Files.exists(addonsDir)) {
            try {
                Files.createDirectories(addonsDir);
            } catch (Exception ignored) {
            }
        }
        Path resourcePackDir = getDataFolder().toPath().resolve("resourcepack");
        dev.darkblade.croppy.platform.paper.resourcepack.ResourcePackMerger merger = new dev.darkblade.croppy.platform.paper.resourcepack.ResourcePackMerger(
                resourcePackDir, this.croppyLogger);
        this.addonManager = new dev.darkblade.croppy.platform.paper.addon.PaperAddonManager(this, this.core, addonsDir,
                merger, this.croppyLogger);
        this.addonManager.setExtractionPolicy(this.pluginConfig.getAddonExtractionPolicy());
        this.addonManager.setMessageService(this.messageService);
        this.addonManager.enableAll();
    }

    private void setupResourcePackPipeline() {
        this.resourcePackService = new dev.darkblade.croppy.platform.paper.resourcepack.PaperResourcePackService(this,
                this.pluginConfig, this.croppyLogger);
        this.resourcePackService.start();
        this.soundService = new dev.darkblade.croppy.platform.paper.sound.PaperSoundService(
                this.core.getSoundRegistry(),
                this.resourcePackService,
                this.pluginConfig::getResourcePackSoundMode,
                this.croppyLogger);
        this.core.registerService(dev.darkblade.croppy.api.sound.SoundService.class, this.soundService);
    }

    public dev.darkblade.croppy.platform.paper.sound.PaperSoundService getSoundService() {
        return this.soundService;
    }

    private void setupUpdateSubsystem() {
        dev.darkblade.croppy.api.update.SemanticVersion currentVersion;
        try {
            currentVersion = dev.darkblade.croppy.api.update.SemanticVersion.parse(getPluginMeta().getVersion());
        } catch (Exception e) {
            currentVersion = dev.darkblade.croppy.api.update.SemanticVersion.of(0, 0, 0);
        }

        java.net.http.HttpClient httpClient = java.net.http.HttpClient.newBuilder()
                .connectTimeout(java.time.Duration.ofSeconds(10))
                .followRedirects(java.net.http.HttpClient.Redirect.NORMAL)
                .build();

        dev.darkblade.croppy.platform.paper.update.GitHubReleaseClient releaseClient = new dev.darkblade.croppy.platform.paper.update.GitHubReleaseClient(
                httpClient, currentVersion);

        java.nio.file.Path updateDir = getDataFolder().getParentFile().toPath().resolve("update");
        java.util.function.Supplier<String> jarNameSupplier = () -> {
            try {
                return new java.io.File(CroppyPlugin.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                        .getName();
            } catch (Exception e) {
                return "Croppy.jar";
            }
        };

        this.updateService = new dev.darkblade.croppy.platform.paper.update.PaperUpdateService(
                releaseClient,
                updateDir,
                jarNameSupplier,
                this.pluginConfig.getUpdatesChannel(),
                this.pluginConfig.isUpdatesEnabled(),
                this.croppyLogger);

        if (this.pluginConfig.isUpdatesEnabled() && this.pluginConfig.isUpdatesCheckOnStartup()) {
            this.updateService.checkForUpdatesAsync(false).thenAccept(result -> {
                if (result.updateAvailable()) {
                    this.croppyLogger.warn(LogChannel.UPDATE, "A new update for Croppy is available: v"
                            + result.latestVersion().map(dev.darkblade.croppy.api.update.SemanticVersion::asString)
                                    .orElse("?")
                            + " (current: v" + result.currentVersion().asString() + ") ["
                            + this.pluginConfig.getUpdatesChannel() + "]");
                    this.croppyLogger.warn(LogChannel.UPDATE,
                            "Run '/croppy update apply' to download and stage the update for the next server restart.");
                }
            });
        }
    }

    private int loadActiveChunkCrops() {
        int loadedCount = 0;
        for (World world : getServer().getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                Collection<CropInstance> crops = storage.loadChunk(world.getName(), chunk.getX(), chunk.getZ());
                for (CropInstance crop : crops) {
                    if (!core.getCropManager().hasCrop(crop.getPosition())) {
                        dev.darkblade.croppy.api.species.Species species = core.getSpeciesRegistry()
                                .get(crop.getSpeciesKey()).orElse(null);
                        int height = (species != null) ? species.getHeight() : 1;
                        core.getCropManager().registerCrop(crop, height);
                        loadedCount++;

                        if (species != null && this.displaySynchronizer != null && !species.getStages().isEmpty()) {
                            int stageIdx = Math.min(crop.getStageIndex(), species.getStages().size() - 1);
                            this.displaySynchronizer.synchronizeDisplay(crop, species,
                                    species.getStages().get(stageIdx));
                        }
                    }
                }
            }
        }
        int restored = loadedCount;
        this.croppyLogger.debug(LogChannel.STORAGE,
                () -> "Restored " + restored + " crop instances from currently loaded chunks.");
        return restored;
    }

    private void setupMenuServices() {
        this.recipeStorage = new dev.darkblade.croppy.platform.paper.storage.PdcRecipeKnowledgeStorage(this);
        this.feedbackHelper = new dev.darkblade.croppy.platform.paper.discovery.DiscoveryFeedbackHelper(
                this.messageService);
        this.feedbackHelper.setSoundService(this.soundService);
        this.experimentationHandler = new dev.darkblade.croppy.platform.paper.discovery.StationExperimentationHandler(
                core.getRecipeRegistry(),
                core.getRecipeDiscoveryEngine(),
                this.recipeStorage,
                this.feedbackHelper,
                this.messageService);
        this.experimentationHandler.setSoundService(this.soundService);
        this.fuelService = new dev.darkblade.croppy.platform.paper.fuel.PaperFuelService(
                new dev.darkblade.croppy.core.fuel.DefaultFuelRegistry());
        this.chatPromptService = new dev.darkblade.croppy.platform.paper.prompt.ChatPromptService(this,
                this.messageService);
        this.menuRenderer = new dev.darkblade.croppy.platform.paper.menu.PaperMenuRenderer(this.itemFactory, this.messageService);
        this.menuTicker = new dev.darkblade.croppy.platform.paper.menu.PaperMenuTicker(this.menuRenderer,
                core.getProcessRegistry());
        this.menuService = new dev.darkblade.croppy.platform.paper.menu.PaperMenuService(core.getMenuRegistry(),
                this.menuRenderer, core.getProcessRegistry(), this.menuTicker, this.croppyLogger);
        this.menuListener = new dev.darkblade.croppy.platform.paper.menu.PaperMenuListener(this,
                core.getProcessEngine(), this.itemFactory, this.menuRenderer, this.chatPromptService, this.menuService);
        this.menuListener.setSoundService(this.soundService);
        this.menuListener.setExperimentationHandler(this.experimentationHandler);
        this.menuListener.setStationActionRegistry(core.getStationActionRegistry());
        this.compendiumController = new dev.darkblade.croppy.platform.paper.menu.CompendiumMenuController(
                core.getMenuRegistry(),
                core.getRecipeRegistry(),
                core.getRecipeDiscoveryEngine(),
                this.menuRenderer,
                this.itemFactory,
                this.messageService,
                core.getRecipeCategoryRegistry(),
                core.getProcessRegistry(),
                core.getStationRegistry(),
                core.getStationManager(),
                this.pluginConfig.isCompendiumShowUnknownRecipes(),
                this.pluginConfig.getCompendiumStationProximityDistance());
        this.recipeDetailController = new dev.darkblade.croppy.platform.paper.menu.RecipeDetailMenuController(
                core.getMenuRegistry(),
                core.getProcessRegistry(),
                core.getStationRegistry(),
                this.itemFactory,
                this.menuRenderer,
                this.messageService,
                this.compendiumController,
                this.pluginConfig.getCompendiumStationProximityDistance(),
                core.getRecipeCategoryRegistry());
        this.menuListener.setRecipeRegistry(core.getRecipeRegistry());
        this.menuListener.setDiscoveryEngine(core.getRecipeDiscoveryEngine());
        this.menuListener.setRecipeDetailController(this.recipeDetailController);
        this.menuListener.setCompendiumController(this.compendiumController);
        this.itemUpdateService = new dev.darkblade.croppy.platform.paper.item.PaperItemUpdateService(
                getServer(),
                this.itemFactory,
                core.getItemRegistry(),
                core.getItemMetadataRegistry(),
                this.croppyLogger);
        core.registerService(dev.darkblade.croppy.api.item.ItemUpdateService.class, this.itemUpdateService);
        this.itemEditorController = new dev.darkblade.croppy.platform.paper.menu.editor.ItemEditorMenuController(
                this.itemFactory,
                core.getItemMetadataRegistry(),
                this.itemUpdateService,
                this.messageService,
                this.chatPromptService);
        this.menuListener.setItemEditorController(this.itemEditorController);
        this.compendiumHubController = new dev.darkblade.croppy.platform.paper.menu.CompendiumHubController(
                core.getMenuRegistry(),
                core.getRecipeRegistry(),
                core.getRecipeDiscoveryEngine(),
                core.getCraftingRecipeRegistry(),
                core.getGuideRegistry(),
                this.itemFactory,
                this.menuRenderer,
                this.messageService);
        this.craftingMenuController = new dev.darkblade.croppy.platform.paper.menu.CraftingMenuController(
                core.getMenuRegistry(),
                core.getCraftingRecipeRegistry(),
                this.itemFactory,
                this.menuRenderer,
                this.messageService);
        this.craftingDetailController = new dev.darkblade.croppy.platform.paper.menu.CraftingDetailMenuController(
                core.getMenuRegistry(),
                core.getCraftingRecipeRegistry(),
                this.itemFactory,
                this.menuRenderer,
                this.messageService,
                this.craftingMenuController);
        this.craftingDetailController.setRecipeDetailController(this.recipeDetailController);
        this.craftingDetailController.setCompendiumController(this.compendiumController);
        this.recipeDetailController.setCraftingDetailController(this.craftingDetailController);
        this.guideBookRenderer = new dev.darkblade.croppy.platform.paper.menu.GuideBookRenderer(this.messageService);
        this.guideMenuController = new dev.darkblade.croppy.platform.paper.menu.GuideMenuController(
                core.getMenuRegistry(),
                core.getGuideRegistry(),
                this.itemFactory,
                this.menuRenderer,
                this.messageService,
                this.guideBookRenderer);
        this.menuListener.setCraftingControllers(
                this.craftingMenuController,
                this.craftingDetailController,
                core.getCraftingRecipeRegistry());
        this.menuListener.setGuideController(this.guideMenuController, core.getGuideRegistry());
        this.itemCatalogController = new dev.darkblade.croppy.platform.paper.menu.ItemCatalogController(
                core.getMenuRegistry(),
                core.getItemRegistry(),
                core.getItemCategoryRegistry(),
                this.itemFactory,
                this.menuRenderer,
                this.messageService,
                this.chatPromptService);
        this.menuListener.setItemCatalogController(this.itemCatalogController);
    }

    private void registerListeners() {
        var pm = getServer().getPluginManager();
        pm.registerEvents(new ChunkLifecycleListener(core.getCropManager(), storage, core.getSpeciesRegistry(),
                this.displaySynchronizer, this.virtualBlockDisplayTracker, core.getStationManager(),
                this.stationStorage, this.stationViewerTracker, this.croppyLogger), this);
        pm.registerEvents(new CropPlantListener(core, this.fertilizerService, this.displaySynchronizer,
                getProtectionPort(), this.messageService), this);
        pm.registerEvents(new CropGrowthListener(core), this);
        pm.registerEvents(new CropBreakListener(core, this.displaySynchronizer, getProtectionPort(), this.itemFactory),
                this);
        pm.registerEvents(new CropPhysicsListener(core, this.virtualBlockDisplayTracker), this);
        pm.registerEvents(new InspectionToolListener(this, this.inspectorService, this.cropTargetResolver), this);
        WateringListener wateringListener = new WateringListener(this.wateringCanService, core.getCropManager(),
                this.messageService, getProtectionPort());
        wateringListener.setSoundService(this.soundService);
        pm.registerEvents(wateringListener, this);

        dev.darkblade.croppy.platform.paper.listener.PlateWashListener plateWashListener =
                new dev.darkblade.croppy.platform.paper.listener.PlateWashListener(
                        this.itemFactory, this.messageService, getProtectionPort());
        plateWashListener.setSoundService(this.soundService);
        pm.registerEvents(plateWashListener, this);

        pm.registerEvents(
                new dev.darkblade.croppy.platform.paper.painting.PaperPaintingListener(
                        this.itemFactory, this.messageService, this.croppyLogger),
                this);
        pm.registerEvents(
                new dev.darkblade.croppy.platform.paper.listener.VanillaItemInteractionListener(
                        this.itemFactory,
                        core.getItemRegistry(),
                        core.getSpeciesRegistry(),
                        core.getStationRegistry(),
                        () -> this.pluginConfig.getVanillaInteractionPolicy()),
                this);
        pm.registerEvents(new TimeSkipListener(this.dailyTransitionService), this);

        FertilizerListener fertilizerListener = new FertilizerListener(this.fertilizerService, core.getCropManager(),
                this.messageService, getProtectionPort());
        fertilizerListener.setSoundService(this.soundService);
        pm.registerEvents(fertilizerListener, this);

        // Station & Process listeners
        this.stationInteractListener = new dev.darkblade.croppy.platform.paper.station.listener.StationInteractListener(
                core.getStationManager(), core.getProcessEngine(), this.itemFactory, this.menuService,
                core.getInteractionRouter(), core.getRuleEngine(), this.messageService, this, this.stationViewerTracker, this.croppyLogger);
        this.stationInteractListener.setSoundService(this.soundService);
        this.stationBlockListener = new dev.darkblade.croppy.platform.paper.station.listener.StationBlockListener(
                core.getStationManager(), core.getStationRegistry(), this.stationStorage, this.itemFactory,
                this.stationViewerTracker, getProtectionPort(), core.getDataTypeRegistry(), this.croppyLogger);
        this.stationBlockListener.setSoundService(this.soundService);

        pm.registerEvents(this.chatPromptService, this);
        pm.registerEvents(this.menuListener, this);
        pm.registerEvents(this.stationInteractListener, this);
        pm.registerEvents(this.stationBlockListener, this);
        pm.registerEvents(new dev.darkblade.croppy.platform.paper.station.listener.StationPlayerConnectionListener(
                this.stationViewerTracker, this.virtualBlockDisplayTracker, core.getStationManager()), this);

        this.virtualInteractionListener = new dev.darkblade.croppy.platform.paper.display.VirtualInteractionPacketListener(
                this, core, this.virtualBlockDisplayTracker, this.croppyLogger, this.displaySynchronizer,
                getProtectionPort(), this.itemFactory, this.inspectorService);
        this.virtualInteractionListener.setSoundService(this.soundService);
        com.github.retrooper.packetevents.PacketEvents.getAPI().getEventManager()
                .registerListener(this.virtualInteractionListener);

        this.stationVirtualInteractionListener = new dev.darkblade.croppy.platform.paper.station.listener.StationVirtualInteractionPacketListener(
                this, this.stationViewerTracker, this.stationBlockListener, this.stationInteractListener,
                this.croppyLogger, getProtectionPort(), core.getStationManager());
        com.github.retrooper.packetevents.PacketEvents.getAPI().getEventManager()
                .registerListener(this.stationVirtualInteractionListener);
        pm.registerEvents(new dev.darkblade.croppy.platform.paper.listener.BukkitRecipeDiscoveryListener(
                core.getRecipeDiscoveryEngine(),
                core.getRecipeRegistry(),
                this.recipeStorage,
                this.feedbackHelper,
                this.croppyLogger), this);
        dev.darkblade.croppy.platform.paper.listener.RecipeBookItemListener recipeBookListener =
                new dev.darkblade.croppy.platform.paper.listener.RecipeBookItemListener(
                        this.itemFactory,
                        this.compendiumController);
        recipeBookListener.setSoundService(this.soundService);
        pm.registerEvents(recipeBookListener, this);
        if (this.updateService != null) {
            pm.registerEvents(new dev.darkblade.croppy.platform.paper.update.listener.UpdateNotificationListener(
                    this.updateService, this.messageService), this);
        }
        if (this.craftingRecipeService != null) {
            pm.registerEvents(new dev.darkblade.croppy.platform.paper.crafting.CraftingRecipeDiscoveryListener(
                    this.craftingRecipeService, this.pluginConfig), this);
        }
        pm.registerEvents(new dev.darkblade.croppy.platform.paper.consumable.CroppyConsumptionListener(
                this.itemFactory, core.getItemRegistry(), this.consumptionEvaluator,
                core.getPlayerEffectService(), this.croppyLogger), this);
        pm.registerEvents(new dev.darkblade.croppy.platform.paper.effect.AlcoholChatListener(
                core.getPlayerEffectService(), this.pluginConfig), this);

        this.croppyLogger.debug(LogChannel.CORE,
                () -> "Registered crop lifecycle, chunk, inspection, watering, fertilizer, consumable, and crafting station listeners.");
    }

    private void setupMenuDefinitions() {
        Path menusDir = getDataFolder().toPath().resolve("menus");
        if (!Files.exists(menusDir)) {
            try {
                Files.createDirectories(menusDir);
            } catch (Exception ignored) {
            }
        }
        saveResourceIfNotExists("menus/default_station.yml");
        saveResourceIfNotExists("menus/compendium_hub_menu.yml");
        saveResourceIfNotExists("menus/recipes_menu.yml");
        saveResourceIfNotExists("menus/items_menu.yml");
        saveResourceIfNotExists("menus/recipe_detail_menu.yml");
        saveResourceIfNotExists("menus/crafting_menu.yml");
        saveResourceIfNotExists("menus/crafting_detail_menu.yml");
        saveResourceIfNotExists("menus/guide_menu.yml");
        saveResourceIfNotExists("menus/stations/cooking_pot.yml");
        saveResourceIfNotExists("menus/stations/skillet.yml");
        saveResourceIfNotExists("menus/stations/stove_menu.yml");

        dev.darkblade.croppy.core.menu.YamlMenuLoader menuLoader = new dev.darkblade.croppy.core.menu.YamlMenuLoader();
        int loaded = menuLoader.loadAll(menusDir, core.getMenuRegistry(), this.croppyLogger);
        this.croppyLogger.debug(LogChannel.LOADER,
                () -> "Registered " + loaded + " menu definitions into MenuRegistry.");
    }

    private void setupGlyphDefinitions() {
        Path glyphsDir = getDataFolder().toPath().resolve("glyphs");
        if (!Files.exists(glyphsDir)) {
            try {
                Files.createDirectories(glyphsDir);
            } catch (Exception ignored) {
            }
        }
        saveResourceIfNotExists("glyphs/guides.yml");
        saveResourceIfNotExists("glyphs/inspector.yml");
        if (!Files.isDirectory(glyphsDir) || core.getGlyphRegistry() == null) {
            return;
        }
        dev.darkblade.croppy.core.glyph.YamlGlyphLoader glyphLoader = new dev.darkblade.croppy.core.glyph.YamlGlyphLoader();
        int loaded = 0;
        try (java.util.stream.Stream<Path> stream = Files.walk(glyphsDir)) {
            List<Path> files = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String n = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                        return n.endsWith(".yml") || n.endsWith(".yaml");
                    })
                    .sorted()
                    .toList();
            for (Path file : files) {
                try {
                    List<dev.darkblade.croppy.api.glyph.GlyphDefinition> defs =
                            glyphLoader.loadFile(file, dev.darkblade.croppy.api.identifier.Key.DEFAULT_NAMESPACE);
                    for (dev.darkblade.croppy.api.glyph.GlyphDefinition def : defs) {
                        core.getGlyphRegistry().register(def);
                        loaded++;
                    }
                } catch (Exception e) {
                    this.croppyLogger.warn(LogChannel.LOADER, "Failed to load core glyph definition from " + file + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            this.croppyLogger.warn(LogChannel.LOADER, "Error scanning core glyphs directory: " + glyphsDir, e);
        }
        int finalLoaded = loaded;
        if (finalLoaded > 0) {
            this.croppyLogger.debug(LogChannel.LOADER,
                    () -> "Registered " + finalLoaded + " core glyph definition(s) into GlyphRegistry.");
        }
    }

    private void setupGuideDefinitions() {
        Path guidesDir = getDataFolder().toPath().resolve("guides");
        if (!Files.exists(guidesDir)) {
            try {
                Files.createDirectories(guidesDir);
            } catch (Exception ignored) {
            }
        }
        saveResourceIfNotExists("guides/getting_started.yml");
        saveResourceIfNotExists("guides/crops_and_soil.yml");
        saveResourceIfNotExists("guides/watering_and_rain.yml");
        saveResourceIfNotExists("guides/fertilizers_and_quality.yml");
        saveResourceIfNotExists("guides/stations_and_heat.yml");
        saveResourceIfNotExists("guides/cooking_and_recipes.yml");
        saveResourceIfNotExists("guides/serving_plates.yml");
        saveResourceIfNotExists("guides/food_and_effects.yml");
        if (!Files.isDirectory(guidesDir) || core.getGuideRegistry() == null) {
            return;
        }
        dev.darkblade.croppy.core.guide.YamlGuideLoader guideLoader = new dev.darkblade.croppy.core.guide.YamlGuideLoader();
        int loaded = 0;
        try (java.util.stream.Stream<Path> stream = Files.walk(guidesDir)) {
            List<Path> files = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String n = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                        return n.endsWith(".yml") || n.endsWith(".yaml");
                    })
                    .sorted()
                    .toList();
            for (Path file : files) {
                try {
                    List<dev.darkblade.croppy.api.guide.GuideDefinition> defs =
                            guideLoader.loadFile(file, dev.darkblade.croppy.api.identifier.Key.DEFAULT_NAMESPACE);
                    for (dev.darkblade.croppy.api.guide.GuideDefinition def : defs) {
                        core.getGuideRegistry().register(def);
                        loaded++;
                    }
                } catch (Exception e) {
                    this.croppyLogger.warn(LogChannel.LOADER, "Failed to load core guide definition from " + file + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            this.croppyLogger.warn(LogChannel.LOADER, "Error scanning core guides directory: " + guidesDir, e);
        }
        int finalLoaded = loaded;
        if (finalLoaded > 0) {
            this.croppyLogger.debug(LogChannel.LOADER,
                    () -> "Registered " + finalLoaded + " core guide definition(s) into GuideRegistry.");
        }
    }

    private void setupSoundDefinitions() {
        Path soundsDir = getDataFolder().toPath().resolve("sounds");
        if (!Files.exists(soundsDir)) {
            try {
                Files.createDirectories(soundsDir);
            } catch (Exception ignored) {
            }
        }
        saveResourceIfNotExists("sounds/stations.yml");
        saveResourceIfNotExists("sounds/gameplay.yml");
        if (!Files.isDirectory(soundsDir) || core.getSoundRegistry() == null) {
            return;
        }
        dev.darkblade.croppy.core.sound.YamlSoundLoader soundLoader = new dev.darkblade.croppy.core.sound.YamlSoundLoader();
        int loaded = 0;
        try (java.util.stream.Stream<Path> stream = Files.walk(soundsDir)) {
            List<Path> files = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String n = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                        return n.endsWith(".yml") || n.endsWith(".yaml");
                    })
                    .sorted()
                    .toList();
            for (Path file : files) {
                try {
                    List<dev.darkblade.croppy.api.sound.SoundDefinition> defs =
                            soundLoader.loadFile(file, dev.darkblade.croppy.api.identifier.Key.DEFAULT_NAMESPACE);
                    for (dev.darkblade.croppy.api.sound.SoundDefinition def : defs) {
                        core.getSoundRegistry().register(def);
                        loaded++;
                    }
                } catch (Exception e) {
                    this.croppyLogger.warn(LogChannel.LOADER, "Failed to load core sound definition from " + file + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            this.croppyLogger.warn(LogChannel.LOADER, "Error scanning core sounds directory: " + soundsDir, e);
        }
        int finalLoaded = loaded;
        if (finalLoaded > 0) {
            this.croppyLogger.debug(LogChannel.LOADER,
                    () -> "Registered " + finalLoaded + " core sound definition(s) into SoundRegistry.");
        }
    }

    private void setupProcessDefinitions() {
        Path processesDir = getDataFolder().toPath().resolve("processes");
        if (!Files.exists(processesDir)) {
            try {
                Files.createDirectories(processesDir);
            } catch (Exception ignored) {
            }
        }
        saveResourceIfNotExists("processes/tomato_soup_cook.yml");
        saveResourceIfNotExists("processes/vegetable_stew_cook.yml");
        saveResourceIfNotExists("processes/fried_egg_cook.yml");

        dev.darkblade.croppy.core.process.YamlProcessLoader processLoader = new dev.darkblade.croppy.core.process.YamlProcessLoader();
        int loaded = processLoader.loadAll(processesDir, core.getProcessRegistry(), this.croppyLogger);
        this.croppyLogger.debug(LogChannel.LOADER,
                () -> "Registered " + loaded + " process definitions into ProcessRegistry.");
    }

    private void setupRecipeDefinitions() {
        Path recipesDir = getDataFolder().toPath().resolve("recipes");
        if (!Files.exists(recipesDir)) {
            try {
                Files.createDirectories(recipesDir);
            } catch (Exception ignored) {
            }
        }
        saveResourceIfNotExists("recipes/tomato_soup.yml");
        saveResourceIfNotExists("recipes/vegetable_stew.yml");
        saveResourceIfNotExists("recipes/fried_egg.yml");

        dev.darkblade.croppy.core.recipe.YamlRecipeLoader recipeLoader = new dev.darkblade.croppy.core.recipe.YamlRecipeLoader();
        int loaded = recipeLoader.loadAll(recipesDir, core.getRecipeRegistry(), this.croppyLogger);
        this.croppyLogger.debug(LogChannel.LOADER,
                () -> "Registered " + loaded + " recipe definitions into RecipeRegistry.");
    }

    private void setupCraftingRecipeDefinitions() {
        Path craftingDir = getDataFolder().toPath().resolve("crafting");
        if (!Files.exists(craftingDir)) {
            try {
                Files.createDirectories(craftingDir);
            } catch (Exception ignored) {
            }
        }
        // Stations
        saveResourceIfNotExists("crafting/stations/cooking_pot.yml");
        saveResourceIfNotExists("crafting/stations/stove.yml");
        saveResourceIfNotExists("crafting/stations/skillet.yml");
        // Tools
        saveResourceIfNotExists("crafting/tools/inspector.yml");
        saveResourceIfNotExists("crafting/tools/thermometer.yml");
        // Watering Cans
        saveResourceIfNotExists("crafting/watering_cans/wooden_can.yml");
        saveResourceIfNotExists("crafting/watering_cans/copper_can.yml");
        saveResourceIfNotExists("crafting/watering_cans/iron_can.yml");
        saveResourceIfNotExists("crafting/watering_cans/golden_can.yml");
        saveResourceIfNotExists("crafting/watering_cans/diamond_can.yml");
        saveResourceIfNotExists("crafting/watering_cans/netherite_can.yml");
        // Fertilizers
        saveResourceIfNotExists("crafting/fertilizers/growth_fertilizer.yml");
        saveResourceIfNotExists("crafting/fertilizers/hydrating_fertilizer.yml");
        saveResourceIfNotExists("crafting/fertilizers/quality_fertilizer.yml");
        // Misc
        saveResourceIfNotExists("crafting/misc/plate_clean.yml");

        dev.darkblade.croppy.core.crafting.YamlCraftingRecipeLoader loader = new dev.darkblade.croppy.core.crafting.YamlCraftingRecipeLoader();
        int loaded = loader.loadAll(craftingDir, core.getCraftingRecipeRegistry(), this.croppyLogger);
        this.croppyLogger.debug(LogChannel.LOADER,
                () -> "Registered " + loaded + " crafting recipe definitions into CraftingRecipeRegistry.");

        if (this.craftingRecipeService == null) {
            dev.darkblade.croppy.platform.paper.crafting.CraftingRecipeChoiceResolver choiceResolver =
                    new dev.darkblade.croppy.platform.paper.crafting.CraftingRecipeChoiceResolver(this.itemFactory);
            this.craftingRecipeService = new dev.darkblade.croppy.platform.paper.crafting.PaperCraftingRecipeService(
                    getServer(),
                    core.getCraftingRecipeRegistry(),
                    this.itemFactory,
                    choiceResolver,
                    this.croppyLogger
            );
        }
        this.craftingRecipeService.registerAll();
    }

    private void setupStationDefinitions() {
        Path stationsDir = getDataFolder().toPath().resolve("stations");
        if (!Files.exists(stationsDir)) {
            try {
                Files.createDirectories(stationsDir);
            } catch (Exception ignored) {
            }
            saveResourceIfNotExists("stations/cooking_pot.yml");
            saveResourceIfNotExists("stations/skillet.yml");
            saveResourceIfNotExists("stations/stove.yml");
        }

        dev.darkblade.croppy.core.station.YamlStationLoader stationLoader = new dev.darkblade.croppy.core.station.YamlStationLoader();
        int loaded = stationLoader.loadAll(stationsDir, core.getStationRegistry(), this.croppyLogger);
        this.croppyLogger.debug(LogChannel.LOADER,
                () -> "Registered " + loaded + " station definitions into StationRegistry.");
    }

    private void setupInteractionDefinitions() {
        Path dir = getDataFolder().toPath().resolve("interactions");
        if (!Files.exists(dir)) {
            try {
                Files.createDirectories(dir);
            } catch (Exception ignored) {
            }
            saveResourceIfNotExists("interactions/cooking_pot_interactions.yml");
            saveResourceIfNotExists("interactions/skillet_interactions.yml");
            saveResourceIfNotExists("interactions/thermometer_inspect.yml");
            saveResourceIfNotExists("interactions/crops/rice.yml");
        }

        dev.darkblade.croppy.core.interaction.YamlInteractionLoader loader = new dev.darkblade.croppy.core.interaction.YamlInteractionLoader();
        int loaded = loader.loadAll(dir, core.getInteractionRegistry(), this.croppyLogger);
        this.croppyLogger.debug(LogChannel.LOADER,
                () -> "Registered " + loaded + " interaction definitions into InteractionRegistry.");
    }

    private void setupRuleDefinitions() {
        Path dir = getDataFolder().toPath().resolve("rules");
        if (!Files.exists(dir)) {
            try {
                Files.createDirectories(dir);
            } catch (Exception ignored) {
            }
        }
        saveResourceIfNotExists("rules/overcooking_burn.yml");
        saveResourceIfNotExists("rules/thermal_burn.yml");
        saveResourceIfNotExists("rules/display_tight_headroom.yml");
        saveResourceIfNotExists("rules/display_critical_headroom.yml");

        dev.darkblade.croppy.core.rule.YamlRuleLoader loader = new dev.darkblade.croppy.core.rule.YamlRuleLoader();
        int loaded = loader.loadAll(dir, core.getRuleRegistry(), this.croppyLogger);
        this.croppyLogger.debug(LogChannel.LOADER,
                () -> "Registered " + loaded + " rule definitions into RuleRegistry.");
    }

    private int loadActiveChunkStations() {
        if (this.stationStorage == null)
            return 0;
        int loadedCount = 0;
        for (World world : getServer().getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                Collection<dev.darkblade.croppy.api.station.StationInstance> stations = stationStorage
                        .loadChunk(world.getName(), chunk.getX(), chunk.getZ());
                for (dev.darkblade.croppy.api.station.StationInstance station : stations) {
                    if (core.getStationManager().getStation(station.getPosition()).isEmpty()) {
                        core.getStationManager().addStation(station);
                        loadedCount++;
                    }
                }
            }
        }
        int restored = loadedCount;
        this.croppyLogger.debug(LogChannel.STORAGE,
                () -> "Restored " + restored + " station instances from currently loaded chunks.");
        return restored;
    }

    private void setupConsumableEffects() {
        this.playerEffectStorage = new dev.darkblade.croppy.platform.paper.effect.PdcPlayerEffectStorage(this.croppyLogger);
        core.getPlayerEffectService().setStorage(this.playerEffectStorage);
        core.getPlayerEffectService().setPlatformHandleResolver(uuid -> getServer().getPlayer(uuid));
        this.consumptionEvaluator = new dev.darkblade.croppy.core.consumable.ConsumptionEvaluator(
                core.getConsumeEffectRegistry(), this.croppyLogger);
        registerBuiltInConsumablesAndEffects();
    }

    private void registerBuiltInConsumablesAndEffects() {
        dev.darkblade.croppy.platform.paper.consumable.BuiltInConsumeEffectHandlers.registerAll(
                core.getConsumeEffectRegistry(), core.getPlayerEffectService(), this.croppyLogger);

        this.intoxicationEffect = new dev.darkblade.croppy.platform.paper.effect.PaperIntoxicationEffect(
                this.pluginConfig, this.messageService);
        this.hangoverEffect = new dev.darkblade.croppy.platform.paper.effect.PaperHangoverEffect(
                this.messageService);

        if (core.getStatusEffectRegistry().contains(dev.darkblade.croppy.platform.paper.effect.PaperIntoxicationEffect.KEY)) {
            core.getStatusEffectRegistry().unregister(dev.darkblade.croppy.platform.paper.effect.PaperIntoxicationEffect.KEY);
        }
        core.getStatusEffectRegistry().register(this.intoxicationEffect);

        if (core.getStatusEffectRegistry().contains(dev.darkblade.croppy.platform.paper.effect.PaperHangoverEffect.KEY)) {
            core.getStatusEffectRegistry().unregister(dev.darkblade.croppy.platform.paper.effect.PaperHangoverEffect.KEY);
        }
        core.getStatusEffectRegistry().register(this.hangoverEffect);
    }

    private void startEffectTicker() {
        if (this.effectTicker != null) {
            this.effectTicker.stop();
        }
        this.effectTicker = new dev.darkblade.croppy.platform.paper.effect.PaperEffectTicker(
                this,
                core.getPlayerEffectService(),
                core.getStatusEffectRegistry(),
                this.pluginConfig.getConsumablesEffectTickInterval(),
                this.pluginConfig.isConsumablesHudEnabled(),
                this.croppyLogger);
        this.effectTicker.setMessageService(this.messageService);
        this.effectTicker.start();
    }

    private void setupItemDefinitions() {
        Path itemsDir = getDataFolder().toPath().resolve("items");
        // Seeds
        saveResourceIfNotExists("items/seeds/wheat_seeds.yml");
        saveResourceIfNotExists("items/seeds/carrot_seeds.yml");
        saveResourceIfNotExists("items/seeds/potato_seeds.yml");
        saveResourceIfNotExists("items/seeds/tomato_seeds.yml");
        saveResourceIfNotExists("items/seeds/rice_seeds.yml");
        // Tools
        saveResourceIfNotExists("items/tools/inspector.yml");
        saveResourceIfNotExists("items/tools/thermometer.yml");
        // Misc
        saveResourceIfNotExists("items/misc/burnt_food.yml");
        saveResourceIfNotExists("items/misc/recipe_book.yml");
        saveResourceIfNotExists("items/misc/plate_clean.yml");
        saveResourceIfNotExists("items/misc/plate_dirty.yml");
        // Ingredients
        saveResourceIfNotExists("items/ingredients/tomato.yml");
        saveResourceIfNotExists("items/ingredients/tomato_soup.yml");
        saveResourceIfNotExists("items/ingredients/vegetable_stew.yml");
        saveResourceIfNotExists("items/ingredients/fried_egg.yml");
        saveResourceIfNotExists("items/ingredients/rice_panicle.yml");
        // Watering Cans
        saveResourceIfNotExists("items/watering_cans/wooden_can.yml");
        saveResourceIfNotExists("items/watering_cans/copper_can.yml");
        saveResourceIfNotExists("items/watering_cans/iron_can.yml");
        saveResourceIfNotExists("items/watering_cans/golden_can.yml");
        saveResourceIfNotExists("items/watering_cans/diamond_can.yml");
        saveResourceIfNotExists("items/watering_cans/netherite_can.yml");
        // Fertilizers
        saveResourceIfNotExists("items/fertilizers/growth_fertilizer.yml");
        saveResourceIfNotExists("items/fertilizers/hydrating_fertilizer.yml");
        saveResourceIfNotExists("items/fertilizers/quality_fertilizer.yml");
        // Stations
        saveResourceIfNotExists("items/stations/cooking_pot.yml");
        saveResourceIfNotExists("items/stations/skillet.yml");
        saveResourceIfNotExists("items/stations/stove.yml");

        YamlItemLoader itemLoader = new YamlItemLoader();
        int loaded = itemLoader.loadAllCategories(itemsDir, this.croppyLogger, core.getItemRegistry());
        if (this.itemFactory == null) {
            this.itemFactory = new ItemFactory(this, core.getItemRegistry(), core.getItemMetadataRegistry(), this.croppyLogger);
        }
        this.itemFactory.setAutoLoreEnabled(this.pluginConfig.isConsumablesAutoLore());
        this.itemFactory.setMessageService(this.messageService);
        this.itemFactory.setItemLocaleMode(this.pluginConfig.getItemLocaleMode());
        this.itemFactory.setVanillaInteractionPolicy(this.pluginConfig.getVanillaInteractionPolicy());
        if (this.stationStorage instanceof dev.darkblade.croppy.platform.paper.storage.PdcStationStorage pdcStorage) {
            pdcStorage.setMaxStackSizeResolver(this.itemFactory::resolveMaxStackSize);
        }
        this.croppyLogger.debug(LogChannel.LOADER, () -> "Registered " + loaded + " custom items across "
                + core.getItemRegistry().getCategories().size() + " categories.");
    }

    private void saveResourceIfNotExists(String resourcePath) {
        Path target = getDataFolder().toPath().resolve(resourcePath);
        if (!Files.exists(target)) {
            try {
                if (target.getParent() != null && !Files.exists(target.getParent())) {
                    Files.createDirectories(target.getParent());
                }
                saveResource(resourcePath, false);
            } catch (Exception e) {
                this.croppyLogger.warn(LogChannel.LOADER,
                        "Could not extract default resource '" + resourcePath + "': " + e.getMessage());
            }
        }
    }

    private void setupFertilizers() {
        if (this.fertilizerRegistry == null) {
            this.fertilizerRegistry = new DefaultFertilizerRegistry();
        }
        if (this.fertilizerService == null) {
            this.fertilizerService = new FertilizerService(this, this.fertilizerRegistry, this.itemFactory);
        }
        if (this.wateringCanService == null) {
            this.wateringCanService = new WateringCanService(this, this.itemFactory, this.messageService);
        }
        if (core.getItemMetadataRegistry() != null) {
            if (!core.getItemMetadataRegistry().contains(dev.darkblade.croppy.core.item.DurabilityMetadataContributor.KEY)) {
                core.getItemMetadataRegistry().register(new dev.darkblade.croppy.core.item.DurabilityMetadataContributor());
            }
            if (!core.getItemMetadataRegistry().contains(dev.darkblade.croppy.platform.paper.watering.WateringCanMetadataContributor.KEY)) {
                core.getItemMetadataRegistry().register(new dev.darkblade.croppy.platform.paper.watering.WateringCanMetadataContributor(this.messageService));
            }
        }
        if (this.dailyTransitionService == null) {
            this.dailyTransitionService = new DailyTransitionService(core.getCropManager(), this.fertilizerRegistry);
        }

        Path fertDir = getDataFolder().toPath().resolve("items").resolve("fertilizers");
        if (!Files.exists(fertDir)) {
            saveResourceIfNotExists("items/fertilizers/growth_fertilizer.yml");
            saveResourceIfNotExists("items/fertilizers/hydrating_fertilizer.yml");
            saveResourceIfNotExists("items/fertilizers/quality_fertilizer.yml");
        }

        YamlFertilizerLoader fertLoader = new YamlFertilizerLoader();
        int loaded = fertLoader.loadDirectory(fertDir, this.croppyLogger, this.fertilizerRegistry);
        this.croppyLogger.debug(LogChannel.LOADER,
                () -> "Registered " + loaded + " fertilizer definitions into FertilizerRegistry.");
    }

    private void setupGrowthSimulation() {
        long tickInterval = this.pluginConfig.getGrowthTickInterval();
        double baseProgress = this.pluginConfig.getGrowthBaseProgress();
        int waterSearchRadius = this.pluginConfig.getGrowthWaterSearchRadius();

        GrowthEngine growthEngine = core.getGrowthEngine();
        growthEngine.setBaseProgress(baseProgress);
        growthEngine.addModifier(new FertilizerGrowthModifier(this.fertilizerRegistry));

        this.environmentProvider = new PaperEnvironmentProvider(getServer(), waterSearchRadius);
        this.packetBlockRenderer = new dev.darkblade.croppy.platform.paper.display.PacketEventsBlockRenderer(
                this.croppyLogger);
        this.virtualBlockDisplayTracker = new dev.darkblade.croppy.platform.paper.display.VirtualBlockDisplayTracker(
                getServer(), this.packetBlockRenderer, this.itemFactory, this.croppyLogger);
        this.displaySynchronizer = new PaperDisplaySynchronizer(getServer(), this.croppyLogger,
                this.virtualBlockDisplayTracker);

        growthEngine.setDisplaySynchronizer(this.displaySynchronizer);
        growthEngine.setStageAdvanceInterceptor((crop, species, fromStage, toStage) -> {
            World world = getServer().getWorld(crop.getPosition().worldName());
            if (world == null) {
                return false;
            }
            Block block = world.getBlockAt(crop.getPosition().x(), crop.getPosition().y(), crop.getPosition().z());
            StageDefinition prevStage = species.getStage(fromStage);
            StageDefinition nextStage = species.getStage(toStage);

            CropGrowEvent event = new CropGrowEvent(crop, species, block, fromStage, toStage, prevStage, nextStage);
            getServer().getPluginManager().callEvent(event);
            if (!event.isCancelled()) {
                storage.saveCrop(crop);
                return true;
            }
            return false;
        });

        this.growthTicker = new PaperGrowthTicker(this, core, this.environmentProvider, this.dailyTransitionService,
                this.virtualBlockDisplayTracker, this.croppyLogger);
        this.growthTicker.start(tickInterval);

        // Schedule periodic rain hydration task (every 5 seconds / 100 ticks)
        this.rainTask = getServer().getScheduler().runTaskTimer(this,
                new RainHydrationTask(getServer(), core.getCropManager()), 100L, 100L);

        // Schedule periodic 3D display viewer proximity tracking (every 1 second / 20
        // ticks)
        this.displayTrackerTask = getServer().getScheduler().runTaskTimer(this, () -> {
            try {
                if (this.virtualBlockDisplayTracker != null) {
                    this.virtualBlockDisplayTracker.tickViewers();
                }
            } catch (Throwable t) {
                this.croppyLogger.warn(LogChannel.DISPLAY, "Error during virtual display viewer tracking tick", t);
            }
        }, 20L, 20L);

        this.packetStationRenderer = new dev.darkblade.croppy.platform.paper.station.display.PacketEventsStationRenderer(
                this.croppyLogger);
        this.stationViewerTracker = new dev.darkblade.croppy.platform.paper.station.display.StationViewerTracker(
                getServer(), this.packetStationRenderer, this.itemFactory, this.croppyLogger, core.getProcessRegistry(), core.getRuleEngine());
        this.stationViewerTracker.setMessageService(this.messageService);
        core.registerService(
                dev.darkblade.croppy.platform.paper.station.PaperStationService.StationViewerTrackerService.class,
                new dev.darkblade.croppy.platform.paper.station.PaperStationService.StationViewerTrackerService(this.stationViewerTracker));

        this.stationTicker = new dev.darkblade.croppy.platform.paper.station.PaperStationTicker(
                this,
                core.getStationManager(),
                core.getProcessEngine(),
                new dev.darkblade.croppy.platform.paper.station.PaperThermalEvaluator(core.getStationManager()),
                core.getRuleEngine(),
                this.displaySynchronizer,
                this.itemFactory,
                this.stationViewerTracker,
                this.fuelService,
                core.getProcessRegistry(),
                core.getStationTickRegistry(),
                20L,
                this.croppyLogger);
        this.stationTicker.setSoundService(this.soundService);
        this.stationTicker.start();

        this.menuTickerTask = getServer().getScheduler().runTaskTimer(this,
                this.menuTicker, 20L, 10L);

        this.croppyLogger.debug(LogChannel.GROWTH, () -> "Started PaperGrowthTicker with interval of "
                + tickInterval + " ticks (base progress: " + baseProgress + ").");
        this.croppyLogger.debug(LogChannel.STATION, () -> "Started PaperStationTicker with interval of 20 ticks.");
        this.croppyLogger.debug(LogChannel.CORE, () -> "Started PaperMenuTicker with interval of 10 ticks.");
    }

    private void setupCommands() {
        this.inspectorService = new CropInspectorService(
                core.getCropManager(),
                core.getSpeciesRegistry(),
                this.environmentProvider,
                this.fertilizerRegistry,
                getServer(),
                this.messageService);

        PaperCommandManager<Source> commandManager = PaperCommandManager
                .builder(PaperSimpleSenderMapper.simpleSenderMapper())
                .executionCoordinator(ExecutionCoordinator.simpleCoordinator())
                .buildOnEnable(this);

        commandManager.exceptionController().registerHandler(NoPermissionException.class, ctx -> {
            CommandSender sender = ctx.context().sender().source();
            this.messageService.sendPrefixedMessage(sender, "general.no-permission");
        });

        commandManager.exceptionController().registerHandler(InvalidSyntaxException.class, ctx -> {
            CommandSender sender = ctx.context().sender().source();
            String syntax = ctx.exception().correctSyntax();
            String formattedUsage = syntax.startsWith("/") ? syntax : "/" + syntax;
            this.messageService.sendPrefixedMessage(sender, "command.invalid-syntax", "usage", formattedUsage);
        });

        commandManager.exceptionController().registerHandler(InvalidCommandSenderException.class, ctx -> {
            CommandSender sender = ctx.context().sender().source();
            this.messageService.sendPrefixedMessage(sender, "command.player-only");
        });

        commandManager.exceptionController().registerHandler(ArgumentParseException.class, ctx -> {
            CommandSender sender = ctx.context().sender().source();
            Throwable cause = ctx.exception().getCause();
            String message = cause != null && cause.getMessage() != null ? cause.getMessage()
                    : ctx.exception().getMessage();
            if (message == null || message.isBlank()) {
                message = "Invalid argument.";
            }
            this.messageService.sendPrefixedMessage(sender, "command.invalid-syntax", "usage", message);
        });

        var addonTargetParser = dev.darkblade.croppy.platform.paper.command.selector.CroppyTargetSelectors
                .<Source>addonParser(this.addonManager);
        var recipeTargetParser = dev.darkblade.croppy.platform.paper.command.selector.CroppyTargetSelectors
                .<Source>recipeParser(core.getRecipeRegistry(), core.getRecipeCategoryRegistry());

        if (commandManager.hasBrigadierManager()) {
            commandManager.brigadierManager().registerMapping(
                    new TypeToken<SpeciesParser<Source>>() {
                    },
                    builder -> builder.toConstant(ArgumentTypes.key()).cloudSuggestions());
            commandManager.brigadierManager().registerMapping(
                    new TypeToken<KeyParser<Source>>() {
                    },
                    builder -> builder.toConstant(ArgumentTypes.key()).cloudSuggestions());
            commandManager.brigadierManager().registerMapping(
                    new TypeToken<dev.darkblade.croppy.platform.paper.command.selector.SelectableTargetParser<Source, ?>>() {
                    },
                    builder -> builder.toConstant(
                            com.mojang.brigadier.arguments.StringArgumentType.greedyString()).cloudSuggestions());
        }

        commandManager.parserRegistry().registerParser(SpeciesParser.speciesParser(core.getSpeciesRegistry()));
        commandManager.parserRegistry().registerParser(KeyParser.keyParser());
        commandManager.parserRegistry().registerParser(addonTargetParser.descriptor(
                new TypeToken<dev.darkblade.croppy.platform.paper.command.selector.TargetSelection<dev.darkblade.croppy.api.addon.AddonDescription>>() {
                }));
        commandManager.parserRegistry().registerParser(recipeTargetParser.descriptor(
                new TypeToken<dev.darkblade.croppy.platform.paper.command.selector.TargetSelection<dev.darkblade.croppy.api.recipe.RecipeDefinition>>() {
                }));

        AnnotationParser<Source> annotationParser = new AnnotationParser<>(
                commandManager,
                Source.class);
        CroppyCommands commands = new CroppyCommands(
                this,
                this.inspectorService,
                this.pluginConfig,
                this.wateringCanService,
                this.fertilizerService,
                this.fertilizerRegistry,
                this.itemFactory,
                this.core.getItemRegistry());
        commands.setRecipeServices(
                core.getRecipeRegistry(),
                core.getRecipeDiscoveryEngine(),
                this.recipeStorage,
                this.compendiumController,
                core.getRecipeCategoryRegistry());
        commands.setCompendiumExtensions(
                this.compendiumHubController,
                this.craftingMenuController,
                this.craftingDetailController,
                core.getCraftingRecipeRegistry(),
                this.guideMenuController,
                core.getGuideRegistry());
        commands.setChatPromptService(this.chatPromptService);
        commands.setItemCatalogController(this.itemCatalogController);
        commands.setItemCategoryRegistry(this.core.getItemCategoryRegistry());
        commands.setItemUpdateService(this.itemUpdateService);
        commands.setItemEditorController(this.itemEditorController);
        registerItemPermissions();
        this.cropTargetResolver = new dev.darkblade.croppy.platform.paper.service.CropTargetResolver(
                this.core.getCropManager(), this.virtualBlockDisplayTracker, this.croppyLogger);
        commands.setTargetResolver(this.cropTargetResolver);
        commands.setSpeciesRegistry(this.core.getSpeciesRegistry());
        commands.setDisplaySynchronizer(this.displaySynchronizer);
        commands.setAddonManager(this.addonManager);
        commands.setResourcePackService(this.resourcePackService);
        commands.setUpdateService(this.updateService);
        commands.setCroppyLogger(this.croppyLogger);
        annotationParser.parse(commands);
        this.croppyLogger.debug(LogChannel.CORE,
                () -> "Registered Cloud 2.0 command manager and /croppy commands.");
    }

    private void registerItemPermissions() {
        var pm = getServer().getPluginManager();
        if (pm == null) {
            return;
        }
        String[] childNodes = {"croppy.admin.item.update", "croppy.admin.item.edit"};
        for (String node : childNodes) {
            if (pm.getPermission(node) == null) {
                pm.addPermission(new org.bukkit.permissions.Permission(node, org.bukkit.permissions.PermissionDefault.OP));
            }
        }
        org.bukkit.permissions.Permission adminPerm = pm.getPermission("croppy.admin");
        if (adminPerm == null) {
            java.util.Map<String, Boolean> children = new java.util.LinkedHashMap<>();
            for (String node : childNodes) {
                children.put(node, true);
            }
            pm.addPermission(new org.bukkit.permissions.Permission("croppy.admin", org.bukkit.permissions.PermissionDefault.OP, children));
        } else {
            for (String node : childNodes) {
                adminPerm.getChildren().putIfAbsent(node, true);
            }
            adminPerm.recalculatePermissibles();
        }
    }

    public void reloadPlugin() {
        long startNanos = System.nanoTime();
        PaperCroppyLogger logger = ensureLoggerInitialized();
        logger.resetCounters();
        reloadConfig();
        this.pluginConfig.load(getConfig(), logger);
        // Reset runtime debug channel overrides back to config.yml values on reload
        logger.applyConfig(this.pluginConfig.getLoggingLevel(), this.pluginConfig.getLoggingDebugChannels());
        setupLocalization();
        if (this.itemFactory != null) {
            this.itemFactory.setMessageService(this.messageService);
            this.itemFactory.setItemLocaleMode(this.pluginConfig.getItemLocaleMode());
            this.itemFactory.setVanillaInteractionPolicy(this.pluginConfig.getVanillaInteractionPolicy());
        }
        if (this.addonManager != null) {
            this.addonManager.setExtractionPolicy(this.pluginConfig.getAddonExtractionPolicy());
            this.addonManager.setMessageService(this.messageService);
            this.addonManager.reloadAllAddonLocales();
        }
        if (this.stationViewerTracker != null) {
            this.stationViewerTracker.invalidateAllHolograms();
        }
        purgeCoreOwnedRegistries(this.core, this.addonManager, this.craftingRecipeService, this.fertilizerRegistry);
        registerBuiltInConsumablesAndEffects();
        if (this.effectTicker != null) {
            this.effectTicker.setIntervalTicks(this.pluginConfig.getConsumablesEffectTickInterval());
            this.effectTicker.setHudEnabled(this.pluginConfig.isConsumablesHudEnabled());
        }
        setupItemDefinitions();
        setupFertilizers();
        setupCropDefinitions();
        setupProcessDefinitions();
        setupRecipeDefinitions();
        setupCraftingRecipeDefinitions();
        setupMenuDefinitions();
        setupGlyphDefinitions();
        setupGuideDefinitions();
        setupSoundDefinitions();
        setupStationDefinitions();
        setupInteractionDefinitions();
        setupRuleDefinitions();
        if (dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingRegistryBridge.hasDiskDivergence(
                getDataFolder().toPath(),
                new dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingScanner())) {
            logger.warn(LogChannel.CORE,
                    "Custom painting definitions on disk differ from server startup. Painting variants are frozen at bootstrap and require a full server restart to take effect.");
        }
        String summary = core.getItemRegistry().size() + " items, "
                + core.getSpeciesRegistry().size() + " crops, "
                + core.getStationRegistry().size() + " stations, "
                + core.getRecipeRegistry().size() + " recipes, "
                + summarizeAddons() + " (preserved)";
        this.lifecycleReporter.emitReloadSummary(elapsedMillis(startNanos), summary);
    }

    /**
     * Lightweight localization reload: refreshes {@code locale.default}, {@code locale.item-mode},
     * core locales, and active addon locale catalogs without unloading addon ClassLoaders.
     */
    public LocaleReloadResult reloadLocales() {
        PaperCroppyLogger logger = ensureLoggerInitialized();
        reloadConfig();
        this.pluginConfig.load(getConfig(), logger);

        int coreLocales = setupLocalization();
        if (this.itemFactory != null) {
            this.itemFactory.setMessageService(this.messageService);
            this.itemFactory.setItemLocaleMode(this.pluginConfig.getItemLocaleMode());
            this.itemFactory.setVanillaInteractionPolicy(this.pluginConfig.getVanillaInteractionPolicy());
        }

        int addonsReloaded = 0;
        if (this.addonManager != null) {
            this.addonManager.setExtractionPolicy(this.pluginConfig.getAddonExtractionPolicy());
            this.addonManager.setMessageService(this.messageService);
            addonsReloaded = this.addonManager.reloadAllAddonLocales();
        }

        if (this.stationViewerTracker != null) {
            this.stationViewerTracker.invalidateAllHolograms();
        }

        boolean hybrid = this.pluginConfig.getItemLocaleMode() == dev.darkblade.croppy.api.i18n.ItemLocaleMode.HYBRID_RESOURCE_PACK;
        return new LocaleReloadResult(coreLocales, addonsReloaded, hybrid);
    }

    public record LocaleReloadResult(int coreLocales, int addonsReloaded, boolean hybridPackMode) {
    }

    /**
     * Purges Croppy-owned entries from shared registries while preserving every entry
     * registered by currently enabled addons.
     */
    public static void purgeCoreOwnedRegistries(
            CroppyCore core,
            dev.darkblade.croppy.platform.paper.addon.PaperAddonManager addonManager,
            dev.darkblade.croppy.platform.paper.crafting.PaperCraftingRecipeService craftingRecipeService,
            FertilizerRegistry fertilizerRegistry
    ) {
        if (core == null) {
            return;
        }
        purgeNonAddonEntries(core.getSpeciesRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.SPECIES);
        purgeNonAddonEntries(core.getItemRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.ITEM);
        purgeNonAddonEntries(core.getItemCategoryRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.ITEM_CATEGORY);
        registerMissingDefaultItemCategories(core.getItemCategoryRegistry());
        purgeNonAddonEntries(core.getMenuRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.MENU);
        purgeNonAddonEntries(core.getGlyphRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.GLYPH);
        purgeNonAddonEntries(core.getGuideRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.GUIDE);
        purgeNonAddonEntries(core.getSoundRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.SOUND);
        purgeNonAddonEntries(core.getStationRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.STATION);
        purgeNonAddonEntries(core.getInteractionRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.INTERACTION);
        core.getRuleRegistry().clear();
        purgeNonAddonEntries(core.getRecipeRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.RECIPE);
        purgeNonAddonEntries(core.getRecipeCategoryRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.RECIPE_CATEGORY);
        registerMissingDefaultRecipeCategories(core.getRecipeCategoryRegistry());
        purgeNonAddonEntries(core.getProcessRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.PROCESS);
        purgeNonAddonEntries(core.getConsumeEffectRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.CONSUME_EFFECT);
        purgeNonAddonEntries(core.getStatusEffectRegistry(), addonManager,
                dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.STATUS_EFFECT);

        List<dev.darkblade.croppy.api.crafting.CraftingRecipe> coreCraftingRecipes = new ArrayList<>();
        for (dev.darkblade.croppy.api.crafting.CraftingRecipe recipe : core.getCraftingRecipeRegistry().values()) {
            boolean addonOwned = addonManager != null && addonManager.isKeyOwnedByEnabledAddon(
                    dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry.CRAFTING_RECIPE,
                    recipe.getKey());
            if (!addonOwned) {
                coreCraftingRecipes.add(recipe);
            }
        }
        for (dev.darkblade.croppy.api.crafting.CraftingRecipe recipe : coreCraftingRecipes) {
            core.getCraftingRecipeRegistry().unregister(recipe.getKey());
            if (craftingRecipeService != null) {
                craftingRecipeService.unregisterRecipe(
                        new org.bukkit.NamespacedKey(recipe.getKey().namespace(), recipe.getKey().value()));
            }
        }

        if (fertilizerRegistry != null) {
            fertilizerRegistry.clear();
        }
    }

    private static <T extends dev.darkblade.croppy.api.identifier.Keyed> void purgeNonAddonEntries(
            dev.darkblade.croppy.api.registry.Registry<T> registry,
            dev.darkblade.croppy.platform.paper.addon.PaperAddonManager addonManager,
            dev.darkblade.croppy.platform.paper.addon.PaperAddonManager.AddonOwnedRegistry ownedType
    ) {
        if (registry == null) {
            return;
        }
        if (addonManager == null) {
            registry.clear();
            return;
        }
        registry.unregisterAll(entry -> !addonManager.isKeyOwnedByEnabledAddon(ownedType, entry.getKey()));
    }

    private static void registerMissingDefaultItemCategories(dev.darkblade.croppy.api.item.ItemCategoryRegistry registry) {
        if (registry == null) {
            return;
        }
        List<dev.darkblade.croppy.api.item.ItemCategory> defaults = List.of(
                dev.darkblade.croppy.api.item.ItemCategory.ALL,
                dev.darkblade.croppy.api.item.ItemCategory.SEEDS,
                dev.darkblade.croppy.api.item.ItemCategory.FERTILIZERS,
                dev.darkblade.croppy.api.item.ItemCategory.WATERING_CANS,
                dev.darkblade.croppy.api.item.ItemCategory.TOOLS,
                dev.darkblade.croppy.api.item.ItemCategory.INGREDIENTS,
                dev.darkblade.croppy.api.item.ItemCategory.STATIONS,
                dev.darkblade.croppy.api.item.ItemCategory.MISC
        );
        for (dev.darkblade.croppy.api.item.ItemCategory category : defaults) {
            if (!registry.contains(category.key())) {
                registry.register(category);
            }
        }
    }

    private static void registerMissingDefaultRecipeCategories(dev.darkblade.croppy.api.recipe.RecipeCategoryRegistry registry) {
        if (registry == null) {
            return;
        }
        List<dev.darkblade.croppy.api.recipe.RecipeCategory> defaults = List.of(
                dev.darkblade.croppy.api.recipe.RecipeCategory.ALL,
                dev.darkblade.croppy.api.recipe.RecipeCategory.BAKERY,
                dev.darkblade.croppy.api.recipe.RecipeCategory.SOUPS,
                dev.darkblade.croppy.api.recipe.RecipeCategory.COOKING,
                dev.darkblade.croppy.api.recipe.RecipeCategory.BEVERAGES,
                dev.darkblade.croppy.api.recipe.RecipeCategory.PRESERVES
        );
        for (dev.darkblade.croppy.api.recipe.RecipeCategory category : defaults) {
            if (!registry.contains(category.getKey())) {
                registry.register(category);
            }
        }
    }

    private void setupCropDefinitions() {
        Path cropsDir = getDataFolder().toPath().resolve("crops");
        saveResourceIfNotExists("crops/wheat.yml");
        saveResourceIfNotExists("crops/carrot.yml");
        saveResourceIfNotExists("crops/potato.yml");
        saveResourceIfNotExists("crops/tomato.yml");
        saveResourceIfNotExists("crops/rice.yml");

        YamlSpeciesLoader loader = new YamlSpeciesLoader();
        List<Species> loaded = loader.loadDirectory(cropsDir, this.croppyLogger);
        for (Species species : loaded) {
            core.getSpeciesRegistry().register(species);
        }
        this.croppyLogger.debug(LogChannel.LOADER,
                () -> "Registered " + core.getSpeciesRegistry().size() + " crop species into SpeciesRegistry.");
    }

    private void preloadShutdownClasses() {
        try {
            Class.forName(ChunkPosition.class.getName());
        } catch (ClassNotFoundException e) {
            this.croppyLogger.warn(LogChannel.CORE,
                    "Failed to preload ChunkPosition class for shutdown safety", e);
        }
    }

    @Override
    public void onDisable() {
        long startNanos = System.nanoTime();
        PaperCroppyLogger logger = ensureLoggerInitialized();
        logger.resetCounters();
        if (this.addonManager != null) {
            try {
                this.addonManager.disableAll();
            } catch (Throwable t) {
                logger.warn(LogChannel.ADDON, "Error disabling addons during shutdown", t);
            }
            this.addonManager = null;
        }
        if (this.databaseService != null) {
            try {
                this.databaseService.shutdown();
            } catch (Throwable t) {
                logger.warn(LogChannel.STORAGE, "Error shutting down shared SQLite database service", t);
            }
            this.databaseService = null;
        }

        if (this.resourcePackService != null) {
            try {
                this.resourcePackService.shutdown();
            } catch (Throwable t) {
                logger.warn(LogChannel.PACK, "Error stopping resource pack service during shutdown", t);
            }
            this.resourcePackService = null;
        }

        if (this.growthTicker != null) {
            try {
                this.growthTicker.stop();
            } catch (Throwable t) {
                logger.warn(LogChannel.GROWTH, "Error stopping growth ticker during shutdown", t);
            }
            this.growthTicker = null;
        }

        if (this.effectTicker != null) {
            try {
                this.effectTicker.stop();
            } catch (Throwable t) {
                logger.warn(LogChannel.CORE, "Error stopping status effect ticker during shutdown", t);
            }
            this.effectTicker = null;
        }

        if (this.core != null) {
            try {
                for (org.bukkit.entity.Player online : getServer().getOnlinePlayers()) {
                    this.core.getPlayerEffectService().handlePlayerQuit(online.getUniqueId(), true);
                }
            } catch (Throwable t) {
                logger.warn(LogChannel.STORAGE, "Error saving persistent player status effects on shutdown", t);
            }
        }

        if (this.rainTask != null && !this.rainTask.isCancelled()) {
            try {
                this.rainTask.cancel();
            } catch (Throwable t) {
                logger.warn(LogChannel.GROWTH, "Error cancelling rain task during shutdown", t);
            }
            this.rainTask = null;
        }

        if (this.stationTicker != null) {
            try {
                this.stationTicker.stop();
            } catch (Throwable t) {
                logger.warn(LogChannel.STATION, "Error stopping station ticker during shutdown", t);
            }
            this.stationTicker = null;
        }

        if (this.menuTickerTask != null && !this.menuTickerTask.isCancelled()) {
            try {
                this.menuTickerTask.cancel();
            } catch (Throwable t) {
                logger.warn(LogChannel.CORE, "Error cancelling menu ticker task during shutdown", t);
            }
            this.menuTickerTask = null;
        }

        if (this.displayTrackerTask != null && !this.displayTrackerTask.isCancelled()) {
            try {
                this.displayTrackerTask.cancel();
            } catch (Throwable t) {
                logger.warn(LogChannel.DISPLAY, "Error cancelling display tracker task during shutdown", t);
            }
            this.displayTrackerTask = null;
        }

        int cropsFlushed = flushActiveCrops();
        int stationsFlushed = flushActiveStations();

        if (this.virtualBlockDisplayTracker != null) {
            try {
                this.virtualBlockDisplayTracker.clearAll();
            } catch (Throwable t) {
                logger.warn(LogChannel.DISPLAY, "Error clearing virtual block displays", t);
            }
        }
        if (this.virtualInteractionListener != null) {
            try {
                com.github.retrooper.packetevents.PacketEvents.getAPI().getEventManager()
                        .unregisterListener(this.virtualInteractionListener);
            } catch (Throwable t) {
                logger.warn(LogChannel.PACKET, "Error unregistering virtual interaction listener", t);
            }
        }
        if (this.stationVirtualInteractionListener != null) {
            try {
                com.github.retrooper.packetevents.PacketEvents.getAPI().getEventManager()
                        .unregisterListener(this.stationVirtualInteractionListener);
            } catch (Throwable t) {
                logger.warn(LogChannel.PACKET, "Error unregistering station virtual interaction listener", t);
            }
        }

        if (this.craftingRecipeService != null) {
            try {
                this.craftingRecipeService.unregisterAll();
            } catch (Throwable t) {
                logger.warn(LogChannel.CORE, "Error unregistering crafting recipes during shutdown", t);
            }
            this.craftingRecipeService = null;
        }

        if (this.storage != null) {
            try {
                this.storage.shutdown();
            } catch (Throwable t) {
                logger.warn(LogChannel.STORAGE, "Error shutting down storage backend", t);
            }
            this.storage = null;
        }
        if (this.core != null) {
            try {
                this.core.shutdown();
            } catch (Throwable t) {
                logger.warn(LogChannel.CORE, "Error shutting down core", t);
            }
        }
        if (this.integrationManager != null) {
            try {
                this.integrationManager.onDisable();
            } catch (Throwable t) {
                logger.warn(LogChannel.INTEGRATION, "Error disabling integrations", t);
            }
        }
        this.lifecycleReporter.emitShutdownSummary(elapsedMillis(startNanos),
                cropsFlushed + " crops, " + stationsFlushed + " stations flushed");
    }

    private int flushActiveCrops() {
        if (this.storage == null || this.core == null) {
            return 0;
        }

        try {
            Map<ChunkPosition, List<CropInstance>> chunkMap = new HashMap<>();

            for (CropInstance crop : core.getCropManager().getAllCrops()) {
                ChunkPosition coord = crop.getPosition().toChunkPosition();
                chunkMap.computeIfAbsent(coord, k -> new ArrayList<>()).add(crop);
            }

            for (Map.Entry<ChunkPosition, List<CropInstance>> entry : chunkMap.entrySet()) {
                storage.saveChunk(entry.getKey().worldName(), entry.getKey().x(), entry.getKey().z(), entry.getValue());
            }
            int flushed = core.getCropManager().count();
            int chunkCount = chunkMap.size();
            this.croppyLogger.debug(LogChannel.STORAGE, () -> "Flushed " + flushed
                    + " active crop instances across " + chunkCount + " chunks.");
            return flushed;
        } catch (Throwable t) {
            this.croppyLogger.error(LogChannel.STORAGE, "Failed to flush active crops during plugin shutdown", t);
            return 0;
        }
    }

    private int flushActiveStations() {
        if (this.stationStorage == null || this.core == null) {
            return 0;
        }

        try {
            Map<ChunkPosition, List<dev.darkblade.croppy.api.station.StationInstance>> chunkMap = new HashMap<>();

            for (dev.darkblade.croppy.api.station.StationInstance station : core.getStationManager().getAllStations()) {
                ChunkPosition coord = station.getPosition().toChunkPosition();
                chunkMap.computeIfAbsent(coord, k -> new ArrayList<>()).add(station);
            }

            for (Map.Entry<ChunkPosition, List<dev.darkblade.croppy.api.station.StationInstance>> entry : chunkMap
                    .entrySet()) {
                stationStorage.saveChunk(entry.getKey().worldName(), entry.getKey().x(), entry.getKey().z(),
                        entry.getValue());
            }
            int flushed = core.getStationManager().getStationCount();
            int chunkCount = chunkMap.size();
            this.croppyLogger.debug(LogChannel.STORAGE, () -> "Flushed " + flushed
                    + " active stations across " + chunkCount + " chunks.");
            return flushed;
        } catch (Throwable t) {
            this.croppyLogger.error(LogChannel.STORAGE, "Failed to flush active stations during plugin shutdown", t);
            return 0;
        }
    }

    public CroppyCore getCore() {
        return core;
    }

    public dev.darkblade.croppy.platform.paper.menu.PaperMenuService getMenuService() {
        return menuService;
    }

    public PaperGrowthTicker getGrowthTicker() {
        return growthTicker;
    }

    public CropStorage getStorage() {
        return storage;
    }

    public PluginConfig getPluginConfig() {
        return pluginConfig;
    }

    public CropInspectorService getInspectorService() {
        return inspectorService;
    }

    public dev.darkblade.croppy.platform.paper.service.CropTargetResolver getCropTargetResolver() {
        return cropTargetResolver;
    }

    public PaperDisplaySynchronizer getDisplaySynchronizer() {
        return displaySynchronizer;
    }

    public PaperEnvironmentProvider getEnvironmentProvider() {
        return environmentProvider;
    }

    public FertilizerRegistry getFertilizerRegistry() {
        return fertilizerRegistry;
    }

    public ItemFactory getItemFactory() {
        return itemFactory;
    }

    public dev.darkblade.croppy.platform.paper.menu.ItemCatalogController getItemCatalogController() {
        return itemCatalogController;
    }

    public FertilizerService getFertilizerService() {
        return fertilizerService;
    }

    public WateringCanService getWateringCanService() {
        return wateringCanService;
    }

    public DailyTransitionService getDailyTransitionService() {
        return dailyTransitionService;
    }

    private int setupLocalization() {
        Path localesDir = getDataFolder().toPath().resolve("locales");
        if (!Files.exists(localesDir)) {
            try {
                Files.createDirectories(localesDir);
            } catch (Exception ignored) {
            }
        }
        saveResourceIfNotExists("locales/en-US.yml");
        saveResourceIfNotExists("locales/es-ES.yml");

        String defaultLocaleStr = this.pluginConfig.getDefaultLocale();
        dev.darkblade.croppy.api.i18n.LocaleRef defaultLocale = dev.darkblade.croppy.api.i18n.LocaleRef
                .parse(defaultLocaleStr);
        dev.darkblade.croppy.core.i18n.YamlLocaleLoader loader = new dev.darkblade.croppy.core.i18n.YamlLocaleLoader();
        Map<dev.darkblade.croppy.api.i18n.LocaleRef, Map<String, String>> loaded = loader.loadDirectory(localesDir,
                this.croppyLogger);
        if (this.messageService != null) {
            this.messageService.getCatalog().setDefaultLocale(defaultLocale);
            this.messageService.getCatalog().setLanguageFallbacks(this.pluginConfig.getLocaleFallbacks());
            this.messageService.getCatalog().setCatalogs(loaded);
        } else {
            dev.darkblade.croppy.core.i18n.DefaultMessageCatalog catalog = new dev.darkblade.croppy.core.i18n.DefaultMessageCatalog(
                    defaultLocale, dev.darkblade.croppy.api.i18n.LocaleRef.EN_US);
            catalog.setLanguageFallbacks(this.pluginConfig.getLocaleFallbacks());
            catalog.setCatalogs(loaded);
            this.messageService = new dev.darkblade.croppy.platform.paper.i18n.PaperMessageService(catalog,
                    this.croppyLogger);
        }
        if (this.core != null) {
            this.messageService.configureGlyphs(
                    this.core.getGlyphRegistry(),
                    () -> this.resourcePackService,
                    () -> this.pluginConfig.getResourcePackGlyphMode());
        }
        this.croppyLogger.debug(LogChannel.I18N, () -> "Initialized localization service with "
                + loaded.size() + " locales (default: " + defaultLocale + ").");
        return loaded.size();
    }

    public dev.darkblade.croppy.platform.paper.i18n.PaperMessageService getMessageService() {
        return messageService;
    }

    public dev.darkblade.croppy.platform.paper.station.display.StationViewerTracker getStationViewerTracker() {
        return stationViewerTracker;
    }

    public dev.darkblade.croppy.platform.paper.display.VirtualBlockDisplayTracker getVirtualBlockDisplayTracker() {
        return virtualBlockDisplayTracker;
    }

    private void setupIntegrations() {
        if (this.integrationManager == null) {
            this.integrationManager = new dev.darkblade.croppy.integration.common.IntegrationManager(this.croppyLogger);
            dev.darkblade.croppy.integration.worldguard.WorldGuardIntegration wg = new dev.darkblade.croppy.integration.worldguard.WorldGuardIntegration(
                    this.croppyLogger,
                    this.pluginConfig.isWorldGuardEnabled(),
                    this.pluginConfig.isWorldGuardUseCustomFlags());
            this.integrationManager.register(wg);
        }

        // Register PAPI integration
        dev.darkblade.croppy.integration.papi.PapiIntegration papi = new dev.darkblade.croppy.integration.papi.PapiIntegration(
                this.croppyLogger,
                this.core,
                getDescription().getVersion(),
                this.pluginConfig.isPapiEnabled(),
                this.pluginConfig.getPapiRaycastDistance());
        this.integrationManager.register(papi);

        // Register Vault integration
        dev.darkblade.croppy.integration.vault.VaultIntegration vault = new dev.darkblade.croppy.integration.vault.VaultIntegration(
                this.croppyLogger,
                this.pluginConfig.isVaultEnabled());
        this.integrationManager.register(vault);

        // Register DecorAte integration
        dev.darkblade.croppy.integration.decorate.DecorAteIntegration decorate = new dev.darkblade.croppy.integration.decorate.DecorAteIntegration(
                this.croppyLogger,
                getDataFolder().toPath().resolve("resourcepack"),
                this.pluginConfig.isDecorAteEnabled());
        this.integrationManager.register(decorate);

        // Enable all integrations
        this.integrationManager.onEnable();

        // Resolve active ProtectionPort
        var wgOpt = this.integrationManager.getIntegration("worldguard");
        if (wgOpt.isPresent() && wgOpt
                .get() instanceof dev.darkblade.croppy.integration.worldguard.WorldGuardIntegration wgIntegration
                && wgIntegration.getProtectionAdapter() != null) {
            this.protectionPort = wgIntegration.getProtectionAdapter();
        } else {
            this.protectionPort = dev.darkblade.croppy.integration.common.NoOpProtectionAdapter.INSTANCE;
        }

        // Resolve active EconomyPort
        var vaultOpt = this.integrationManager.getIntegration("vault");
        if (vaultOpt.isPresent()
                && vaultOpt.get() instanceof dev.darkblade.croppy.integration.vault.VaultIntegration vaultIntegration
                && vaultIntegration.getEconomyAdapter() != null) {
            this.economyPort = vaultIntegration.getEconomyAdapter();
        } else {
            this.economyPort = dev.darkblade.croppy.integration.common.NoOpEconomyAdapter.INSTANCE;
        }
    }

    public dev.darkblade.croppy.api.protection.ProtectionPort getProtectionPort() {
        return protectionPort != null ? protectionPort
                : dev.darkblade.croppy.integration.common.NoOpProtectionAdapter.INSTANCE;
    }

    public dev.darkblade.croppy.api.economy.EconomyPort getEconomyPort() {
        return economyPort != null ? economyPort : dev.darkblade.croppy.integration.common.NoOpEconomyAdapter.INSTANCE;
    }

    public dev.darkblade.croppy.integration.common.IntegrationManager getIntegrationManager() {
        return integrationManager;
    }
}
