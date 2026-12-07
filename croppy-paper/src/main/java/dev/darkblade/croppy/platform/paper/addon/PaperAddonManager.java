package dev.darkblade.croppy.platform.paper.addon;

import dev.darkblade.croppy.api.addon.AddonDescription;
import dev.darkblade.croppy.api.addon.AddonState;
import dev.darkblade.croppy.api.addon.CroppyAddon;
import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.guide.GuideDefinition;
import dev.darkblade.croppy.api.sound.SoundDefinition;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.JulCroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.core.CroppyCore;
import dev.darkblade.croppy.core.addon.AddonExtractionPolicy;
import dev.darkblade.croppy.core.addon.AddonGraphValidator;
import dev.darkblade.croppy.core.addon.AddonResourceCategory;
import dev.darkblade.croppy.core.addon.DefaultAddonManager;
import dev.darkblade.croppy.core.crafting.YamlCraftingRecipeLoader;
import dev.darkblade.croppy.core.glyph.YamlGlyphLoader;
import dev.darkblade.croppy.core.guide.YamlGuideLoader;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import dev.darkblade.croppy.core.i18n.LocaleValidationReport;
import dev.darkblade.croppy.core.i18n.LocaleValidator;
import dev.darkblade.croppy.core.i18n.YamlLocaleLoader;
import dev.darkblade.croppy.core.interaction.YamlInteractionLoader;
import dev.darkblade.croppy.core.item.YamlItemLoader;
import dev.darkblade.croppy.core.menu.YamlMenuLoader;
import dev.darkblade.croppy.core.process.YamlProcessLoader;
import dev.darkblade.croppy.core.recipe.YamlRecipeLoader;
import dev.darkblade.croppy.core.sound.YamlSoundLoader;
import dev.darkblade.croppy.core.species.YamlSpeciesLoader;
import dev.darkblade.croppy.core.station.YamlStationLoader;
import dev.darkblade.croppy.platform.paper.CroppyPlugin;
import dev.darkblade.croppy.platform.paper.i18n.PaperAddonMessenger;
import dev.darkblade.croppy.platform.paper.i18n.PaperAddonTranslations;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingRegistryBridge;
import dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingScanner;
import dev.darkblade.croppy.platform.paper.resourcepack.ResourcePackMerger;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * Paper implementation of AddonManager coordinating ClassLoaders,
 * YAML content loading, DAG ordering, and 5-phase hot-swapping.
 */
public class PaperAddonManager extends DefaultAddonManager {

    private final CroppyPlugin plugin;
    private final CroppyCore core;
    private final ResourcePackMerger resourcePackMerger;
    private volatile AddonExtractionPolicy extractionPolicy = AddonExtractionPolicy.defaults();
    private volatile PaperMessageService messageService;

    private final Map<String, AddonClassLoader> classLoaders = new ConcurrentHashMap<>();
    private final Map<String, CroppyAddon> addonInstances = new ConcurrentHashMap<>();
    private final Map<String, PaperAddonContext> addonContexts = new ConcurrentHashMap<>();

    public PaperAddonManager(CroppyPlugin plugin, CroppyCore core, Path addonsDir, ResourcePackMerger resourcePackMerger) {
        this(plugin, core, addonsDir, resourcePackMerger, resolvePluginLogger(plugin));
    }

    private static CroppyLogger resolvePluginLogger(CroppyPlugin plugin) {
        if (plugin == null) {
            return NoOpCroppyLogger.INSTANCE;
        }
        CroppyLogger paperLogger = plugin.getCroppyLogger();
        if (paperLogger != null) {
            return paperLogger;
        }
        return plugin.getLogger() != null ? new JulCroppyLogger(plugin.getLogger()) : NoOpCroppyLogger.INSTANCE;
    }

    public PaperAddonManager(CroppyPlugin plugin,
                             CroppyCore core,
                             Path addonsDir,
                             ResourcePackMerger resourcePackMerger,
                             CroppyLogger logger) {
        super(addonsDir, logger);
        this.plugin = plugin;
        this.core = core;
        this.resourcePackMerger = resourcePackMerger;
        if (plugin != null) {
            this.messageService = plugin.getMessageService();
        }
    }

    public void setExtractionPolicy(AddonExtractionPolicy extractionPolicy) {
        this.extractionPolicy = extractionPolicy != null ? extractionPolicy : AddonExtractionPolicy.defaults();
        for (PaperAddonContext ctx : addonContexts.values()) {
            ctx.setExtractionPolicy(this.extractionPolicy);
        }
    }

    public AddonExtractionPolicy getExtractionPolicy() {
        return extractionPolicy;
    }

    public void setMessageService(PaperMessageService messageService) {
        this.messageService = messageService;
    }

    public PaperMessageService getMessageService() {
        return messageService;
    }

    public enum AddonOwnedRegistry {
        SPECIES,
        ITEM,
        ITEM_CATEGORY,
        RECIPE,
        CRAFTING_RECIPE,
        RECIPE_CATEGORY,
        PROCESS,
        STATION,
        MENU,
        PAINTING,
        GLYPH,
        GUIDE,
        SOUND,
        INTERACTION,
        CONSUME_EFFECT,
        STATUS_EFFECT
    }

    /**
     * Checks whether a key in the given registry is owned by any currently enabled addon.
     */
    public boolean isKeyOwnedByEnabledAddon(AddonOwnedRegistry registry, Key key) {
        if (registry == null || key == null) {
            return false;
        }
        for (Map.Entry<String, PaperAddonContext> entry : addonContexts.entrySet()) {
            if (getState(entry.getKey()) != AddonState.ENABLED) {
                continue;
            }
            if (getTrackedKeys(entry.getValue(), registry).contains(key)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns an unmodifiable snapshot of all keys owned by enabled addons for the given registry.
     */
    public Set<Key> getOwnedKeys(AddonOwnedRegistry registry) {
        if (registry == null) {
            return Set.of();
        }
        Set<Key> owned = new HashSet<>();
        for (Map.Entry<String, PaperAddonContext> entry : addonContexts.entrySet()) {
            if (getState(entry.getKey()) != AddonState.ENABLED) {
                continue;
            }
            owned.addAll(getTrackedKeys(entry.getValue(), registry));
        }
        return Set.copyOf(owned);
    }

    private static Set<Key> getTrackedKeys(PaperAddonContext context, AddonOwnedRegistry registry) {
        return switch (registry) {
            case SPECIES -> context.getRegisteredSpecies();
            case ITEM -> context.getRegisteredItems();
            case ITEM_CATEGORY -> context.getRegisteredItemCategories();
            case RECIPE -> context.getRegisteredRecipes();
            case CRAFTING_RECIPE -> context.getRegisteredCraftingRecipes();
            case RECIPE_CATEGORY -> context.getRegisteredCategories();
            case PROCESS -> context.getRegisteredProcesses();
            case STATION -> context.getRegisteredStations();
            case MENU -> context.getRegisteredMenus();
            case PAINTING -> context.getRegisteredPaintings();
            case GLYPH -> context.getRegisteredGlyphs();
            case GUIDE -> context.getRegisteredGuides();
            case SOUND -> context.getRegisteredSounds();
            case INTERACTION -> context.getRegisteredInteractions();
            case CONSUME_EFFECT -> context.getRegisteredConsumeEffects();
            case STATUS_EFFECT -> context.getRegisteredStatusEffects();
        };
    }

    public synchronized int unloadAll() {
        List<AddonDescription> active = new ArrayList<>();
        for (AddonDescription desc : getDiscoveredAddons()) {
            if (getState(desc.id()) != AddonState.ON_DISK) {
                active.add(desc);
            }
        }
        List<AddonDescription> teardownOrder;
        try {
            teardownOrder = new ArrayList<>(AddonGraphValidator.resolveOrder(active));
        } catch (Exception e) {
            teardownOrder = active;
        }
        Collections.reverse(teardownOrder);
        int count = 0;
        for (AddonDescription desc : teardownOrder) {
            if (unloadAddon(desc.id())) {
                count++;
            }
        }
        return count;
    }

    /**
     * Hard-reloads all addons: unloads active addons in reverse dependency order,
     * re-discovers manifests and archives from disk, and re-enables all addons.
     *
     * @return the number of addons enabled after reload
     */
    public synchronized int reloadAll() {
        unloadAll();
        rediscoverUnloadedAddons();
        enableAll();
        warnIfPaintingsDivergedOnReload(null);
        int enabledCount = 0;
        for (AddonDescription desc : getDiscoveredAddons()) {
            if (getState(desc.id()) == AddonState.ENABLED) {
                enabledCount++;
            }
        }
        return enabledCount;
    }

    /**
     * Hard-reloads a single addon and any active transitive dependents:
     * unloads affected addons in reverse topological order, refreshes discovery
     * metadata from disk, and re-enables them in topological dependency order.
     *
     * @param addonId target addon identifier
     * @return true if the target addon was successfully reloaded and enabled
     */
    public synchronized boolean reloadAddon(String addonId) {
        if (addonId == null || !discoveredAddons.containsKey(addonId)) {
            return false;
        }

        // 1. Collect active closure: target (if active) + active transitive dependents
        Set<String> affectedIds = new LinkedHashSet<>();
        affectedIds.add(addonId);
        boolean changed;
        do {
            changed = false;
            for (AddonDescription candidate : getDiscoveredAddons()) {
                if (getState(candidate.id()) == AddonState.ON_DISK || affectedIds.contains(candidate.id())) {
                    continue;
                }
                if (dependsOnAny(candidate, affectedIds)) {
                    affectedIds.add(candidate.id());
                    changed = true;
                }
            }
        } while (changed);

        Set<String> previouslyEnabledDependents = new HashSet<>();
        Set<String> previouslyLoadedOnlyDependents = new HashSet<>();
        List<AddonDescription> activeAffected = new ArrayList<>();
        for (String id : affectedIds) {
            AddonState state = getState(id);
            if (state != AddonState.ON_DISK) {
                AddonDescription desc = discoveredAddons.get(id);
                if (desc != null) {
                    activeAffected.add(desc);
                }
                if (!id.equals(addonId)) {
                    if (state == AddonState.ENABLED) {
                        previouslyEnabledDependents.add(id);
                    } else if (state == AddonState.LOADED) {
                        previouslyLoadedOnlyDependents.add(id);
                    }
                }
            }
        }

        // 2. Unload affected addons in reverse topological order (dependents first)
        List<AddonDescription> teardownOrder;
        try {
            teardownOrder = new ArrayList<>(resolveClosureOrder(activeAffected));
        } catch (Exception e) {
            teardownOrder = activeAffected;
        }
        Collections.reverse(teardownOrder);
        for (AddonDescription desc : teardownOrder) {
            unloadAddon(desc.id());
        }

        // 3. Re-scan disk for updated manifests/archives
        rediscoverUnloadedAddons();

        if (!discoveredAddons.containsKey(addonId)) {
            logger.warn(LogChannel.ADDON, "Cannot reload addon '" + addonId + "': addon no longer exists on disk.");
            return false;
        }

        // 4. Re-enable target and previously enabled dependents in topological order
        List<AddonDescription> toRestore = new ArrayList<>();
        toRestore.add(discoveredAddons.get(addonId));
        for (String depId : previouslyEnabledDependents) {
            AddonDescription depDesc = discoveredAddons.get(depId);
            if (depDesc != null) {
                toRestore.add(depDesc);
            }
        }

        List<AddonDescription> enableOrder;
        try {
            enableOrder = resolveClosureOrder(toRestore);
        } catch (Exception e) {
            logger.error(LogChannel.ADDON, "Failed to resolve dependency order while reloading addon '" + addonId + "': " + e.getMessage(), e);
            return false;
        }

        boolean targetEnabled = false;
        for (AddonDescription desc : enableOrder) {
            boolean ok = enableAddon(desc.id());
            if (desc.id().equals(addonId)) {
                targetEnabled = ok;
            } else if (!ok) {
                logger.warn(LogChannel.ADDON, "Failed to re-enable dependent addon '" + desc.id() + "' after reloading '" + addonId + "'.");
            }
        }
        warnIfPaintingsDivergedOnReload(addonId);

        // Restore any dependents that were previously only in LOADED state
        for (String loadedOnlyId : previouslyLoadedOnlyDependents) {
            if (discoveredAddons.containsKey(loadedOnlyId)) {
                loadAddon(loadedOnlyId);
            }
        }

        return targetEnabled;
    }

    private static boolean dependsOnAny(AddonDescription candidate, Set<String> targets) {
        for (String dep : candidate.dependencies()) {
            if (targets.contains(dep)) {
                return true;
            }
        }
        for (String softDep : candidate.softDependencies()) {
            if (targets.contains(softDep)) {
                return true;
            }
        }
        return false;
    }

    private List<AddonDescription> resolveClosureOrder(List<AddonDescription> subset) {
        List<AddonDescription> fullOrder = AddonGraphValidator.resolveOrder(getDiscoveredAddons());
        Set<String> subsetIds = new HashSet<>();
        for (AddonDescription desc : subset) {
            subsetIds.add(desc.id());
        }
        List<AddonDescription> ordered = new ArrayList<>(subset.size());
        for (AddonDescription desc : fullOrder) {
            if (subsetIds.contains(desc.id())) {
                ordered.add(desc);
            }
        }
        return ordered;
    }

    public synchronized void enableAll() {
        discoverAddons();
        List<AddonDescription> order;
        try {
            order = AddonGraphValidator.resolveOrder(getDiscoveredAddons());
        } catch (Exception e) {
            logger.error(LogChannel.ADDON, "Failed to resolve addon dependency graph: " + e.getMessage(), e);
            return;
        }

        for (AddonDescription desc : order) {
            try {
                enableAddon(desc.id());
            } catch (Exception e) {
                logger.error(LogChannel.ADDON, "Failed to enable addon '" + desc.id() + "': " + e.getMessage(), e);
            }
        }
    }

    public synchronized void disableAll() {
        List<AddonDescription> enabled = new ArrayList<>();
        for (AddonDescription desc : getDiscoveredAddons()) {
            if (getState(desc.id()) == AddonState.ENABLED) {
                enabled.add(desc);
            }
        }
        List<AddonDescription> teardownOrder;
        try {
            teardownOrder = new ArrayList<>(AddonGraphValidator.resolveOrder(enabled));
        } catch (Exception e) {
            teardownOrder = enabled;
        }
        // Disable in reverse topological order
        Collections.reverse(teardownOrder);
        for (AddonDescription desc : teardownOrder) {
            disableAddon(desc.id());
        }
    }

    @Override
    public synchronized boolean loadAddon(String addonId) {
        AddonDescription desc = discoveredAddons.get(addonId);
        if (desc == null || getState(addonId) != AddonState.ON_DISK) {
            return false;
        }

        Path path = addonPaths.get(addonId);
        if (path == null || !Files.exists(path)) {
            return false;
        }

        // 1. Delegate to super.loadAddon for Path Ownership Gate validation and state change
        if (!super.loadAddon(addonId)) {
            return false;
        }

        // 2. Prepare context with dataFolder resolved by DefaultAddonManager
        Path dataFolder = getDataFolder(addonId).orElseGet(() -> addonsDirectory.resolve(desc.id()));
        PaperAddonContext context = new PaperAddonContext(
                desc, dataFolder, path, null,
                logger,
                plugin, core
        );
        context.setExtractionPolicy(extractionPolicy);
        bindLocalization(context);
        addonContexts.put(addonId, context);

        // 3. If Java code addon, instantiate AddonClassLoader
        if (desc.isCodeAddon()) {
            try {
                URL jarUrl = path.toUri().toURL();
                ClassLoader parentLoader = plugin != null ? plugin.getClass().getClassLoader() : getClass().getClassLoader();
                AddonClassLoader loader = new AddonClassLoader(new URL[]{jarUrl}, parentLoader, desc);

                // Link dependencies
                for (String depId : desc.dependencies()) {
                    AddonClassLoader depLoader = classLoaders.get(depId);
                    if (depLoader != null) {
                        loader.addDependencyLoader(depLoader);
                    }
                }
                for (String softDepId : desc.softDependencies()) {
                    AddonClassLoader depLoader = classLoaders.get(softDepId);
                    if (depLoader != null) {
                        loader.addDependencyLoader(depLoader);
                    }
                }

                classLoaders.put(addonId, loader);
                context.setAddonClassLoader(loader);
            } catch (Exception e) {
                logger.error(LogChannel.ADDON, "Failed to create class loader for addon '" + addonId + "'", e);
                return false;
            }
        }

        return true;
    }

    @Override
    public synchronized boolean enableAddon(String addonId) {
        AddonDescription desc = discoveredAddons.get(addonId);
        if (desc == null) {
            return false;
        }

        if (getState(addonId) == AddonState.ON_DISK) {
            if (!loadAddon(addonId)) {
                return false;
            }
        }

        PaperAddonContext context = addonContexts.get(addonId);
        Path path = addonPaths.get(addonId);
        if (context != null) {
            context.setExtractionPolicy(extractionPolicy);
            bindLocalization(context);
        }

        // 0. Non-destructive granular extraction for JAR/ZIP addons
        boolean isJarAddon = path != null && Files.isRegularFile(path)
                && (path.toString().endsWith(".jar") || path.toString().endsWith(".zip"));
        if (isJarAddon && context != null) {
            extractJarResources(desc, path, context.getDataFolder());
        }

        // 0b. Load and merge addon localization catalogs (before onEnable so Java addons can use them immediately)
        if (context != null && path != null) {
            loadAddonLocales(context, path);
        }

        // 1. Load declarative YAML contents from directory or JAR archive (disk overrides win for JARs)
        if (path != null && core != null && context != null) {
            if (Files.isDirectory(path)) {
                loadDirectoryContent(context, path);
            } else if (isJarAddon) {
                loadJarWithDiskOverrides(context, path);
            }
        }

        // 1b. Track bootstrap-committed painting variants owned by this addon
        if (context != null) {
            for (Key paintingKey : BootstrapPaintingRegistryBridge.getKeysOwnedByAddon(addonId)) {
                context.trackPainting(paintingKey);
            }
        }

        // 2. If code addon, instantiate and invoke onEnable
        if (desc.isCodeAddon()) {
            AddonClassLoader loader = classLoaders.get(addonId);
            if (loader != null && desc.main().isPresent()) {
                try {
                    Class<?> mainClass = loader.loadClass(desc.main().get());
                    if (CroppyAddon.class.isAssignableFrom(mainClass)) {
                        CroppyAddon instance = (CroppyAddon) mainClass.getConstructor().newInstance();
                        addonInstances.put(addonId, instance);
                        instance.onEnable(context);
                    } else {
                        logger.error(LogChannel.ADDON, "Main class " + desc.main().get() + " does not implement CroppyAddon");
                        return false;
                    }
                } catch (Exception e) {
                    logger.error(LogChannel.ADDON, "Error initializing code addon '" + addonId + "'", e);
                    return false;
                }
            }
        }

        // 3. Merge resource pack assets if merger is available (JAR assets overlaid by disk overrides)
        if (resourcePackMerger != null && path != null && context != null) {
            try {
                resourcePackMerger.mergeAddonAssets(desc, path, context.getDataFolder());
            } catch (Exception e) {
                logger.warn(LogChannel.ADDON, "Failed to merge assets for addon '" + addonId + "'", e);
            }
        }

        boolean enabled = super.enableAddon(addonId);
        if (enabled && context != null) {
            logger.info(LogChannel.ADDON, () ->
                    "Enabled addon '" + desc.id() + "' v" + desc.version() + formatAddonSummary(context));
        }
        return enabled;
    }

    private String formatAddonSummary(PaperAddonContext context) {
        List<String> parts = new ArrayList<>();
        appendSummaryCount(parts, context.getRegisteredSpecies().size(), "crop", "crops");
        appendSummaryCount(parts, context.getRegisteredItems().size(), "item", "items");
        appendSummaryCount(parts, context.getRegisteredRecipes().size(), "recipe", "recipes");
        appendSummaryCount(parts, context.getRegisteredCraftingRecipes().size(), "crafting recipe", "crafting recipes");
        appendSummaryCount(parts, context.getRegisteredStations().size(), "station", "stations");
        appendSummaryCount(parts, context.getRegisteredProcesses().size(), "process", "processes");
        appendSummaryCount(parts, context.getRegisteredMenus().size(), "menu", "menus");
        appendSummaryCount(parts, context.getRegisteredPaintings().size(), "painting", "paintings");
        appendSummaryCount(parts, context.getRegisteredGlyphs().size(), "glyph", "glyphs");
        appendSummaryCount(parts, context.getRegisteredGuides().size(), "guide", "guides");
        appendSummaryCount(parts, context.getRegisteredSounds().size(), "sound", "sounds");
        appendSummaryCount(parts, context.getRegisteredInteractions().size(), "interaction", "interactions");
        return parts.isEmpty() ? "" : " (" + String.join(", ", parts) + ")";
    }

    private void warnIfPaintingsDivergedOnReload(String addonId) {
        if (plugin == null) {
            return;
        }
        Path dataDir = plugin.getDataFolder().toPath();
        BootstrapPaintingScanner scanner = new BootstrapPaintingScanner();
        boolean diverged = (addonId == null)
                ? BootstrapPaintingRegistryBridge.hasDiskDivergence(dataDir, scanner)
                : BootstrapPaintingRegistryBridge.hasAddonDiskDivergence(dataDir, addonId, scanner);
        if (diverged) {
            String scope = (addonId == null) ? "addon(s)" : "addon '" + addonId + "'";
            logger.warn(LogChannel.ADDON,
                    "Custom painting definitions for " + scope
                            + " changed on disk since server startup. Painting variants are frozen during bootstrap and require a full server restart to take effect.");
        }
    }

    private static void appendSummaryCount(List<String> parts, int count, String singular, String plural) {
        if (count > 0) {
            parts.add(count + " " + (count == 1 ? singular : plural));
        }
    }

    private void loadDirectoryContent(PaperAddonContext context, Path root) {
        CroppyLogger addonLogger = context.getCroppyLogger();

        // 1. Load items
        Path itemsDir = root.resolve("items");
        if (Files.exists(itemsDir) && Files.isDirectory(itemsDir)) {
            YamlItemLoader itemLoader = new YamlItemLoader(addonLogger);
            try (Stream<Path> stream = Files.walk(itemsDir)) {
                for (Path file : (Iterable<Path>) stream.filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml"))::iterator) {
                    try {
                        String category = (file.getParent() != null && !file.getParent().equals(itemsDir))
                                ? file.getParent().getFileName().toString()
                                : "misc";
                        dev.darkblade.croppy.api.item.ItemDefinition def = itemLoader.load(file, category);
                        core.getItemRegistry().register(def);
                        context.trackItem(def.getKey());
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon item '" + def.getKey() + "' from " + file.getFileName());
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load item from " + file, e);
                    }
                }
            } catch (IOException e) {
                logger.warn(LogChannel.ADDON, "Error scanning addon items directory: " + itemsDir, e);
            }
        }

        // 2. Load crops
        Path cropsDir = root.resolve("crops");
        if (Files.exists(cropsDir) && Files.isDirectory(cropsDir)) {
            YamlSpeciesLoader speciesLoader = new YamlSpeciesLoader();
            List<dev.darkblade.croppy.api.species.Species> loaded = speciesLoader.loadDirectory(cropsDir, addonLogger);
            for (dev.darkblade.croppy.api.species.Species species : loaded) {
                core.getSpeciesRegistry().register(species);
                context.trackSpecies(species.getKey());
            }
        }

        // 3. Load recipes
        Path recipesDir = root.resolve("recipes");
        if (Files.exists(recipesDir) && Files.isDirectory(recipesDir)) {
            YamlRecipeLoader recipeLoader = new YamlRecipeLoader();
            try (Stream<Path> stream = Files.walk(recipesDir)) {
                for (Path file : (Iterable<Path>) stream.filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml"))::iterator) {
                    try (InputStream in = Files.newInputStream(file)) {
                        dev.darkblade.croppy.api.recipe.RecipeDefinition recipe = recipeLoader.load(in, file.getFileName().toString());
                        core.getRecipeRegistry().register(recipe);
                        context.trackRecipe(recipe.key());
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon recipe '" + recipe.key() + "' from " + file.getFileName());
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load recipe from " + file, e);
                    }
                }
            } catch (IOException e) {
                logger.warn(LogChannel.ADDON, "Error scanning addon recipes directory: " + recipesDir, e);
            }
        }

        // 4. Load stations
        Path stationsDir = root.resolve("stations");
        if (Files.exists(stationsDir) && Files.isDirectory(stationsDir)) {
            YamlStationLoader stationLoader = new YamlStationLoader();
            try (Stream<Path> stream = Files.walk(stationsDir)) {
                for (Path file : (Iterable<Path>) stream.filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml"))::iterator) {
                    try (InputStream in = Files.newInputStream(file)) {
                        dev.darkblade.croppy.api.station.StationDefinition station = stationLoader.load(in, file.getFileName().toString());
                        core.getStationRegistry().register(station);
                        context.trackStation(station.key());
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon station '" + station.key() + "' from " + file.getFileName());
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load station from " + file, e);
                    }
                }
            } catch (IOException e) {
                logger.warn(LogChannel.ADDON, "Error scanning addon stations directory: " + stationsDir, e);
            }
        }

        // 5. Load processes
        Path processesDir = root.resolve("processes");
        if (Files.exists(processesDir) && Files.isDirectory(processesDir)) {
            YamlProcessLoader processLoader = new YamlProcessLoader();
            try (Stream<Path> stream = Files.walk(processesDir)) {
                for (Path file : (Iterable<Path>) stream.filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml"))::iterator) {
                    try (InputStream in = Files.newInputStream(file)) {
                        dev.darkblade.croppy.api.process.ProcessDefinition process = processLoader.load(in, file.getFileName().toString());
                        core.getProcessRegistry().register(process);
                        context.trackProcess(process.key());
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon process '" + process.key() + "' from " + file.getFileName());
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load process from " + file, e);
                    }
                }
            } catch (IOException e) {
                logger.warn(LogChannel.ADDON, "Error scanning addon processes directory: " + processesDir, e);
            }
        }

        // 6. Load menus
        Path menusDir = root.resolve("menus");
        if (Files.exists(menusDir) && Files.isDirectory(menusDir)) {
            YamlMenuLoader menuLoader = new YamlMenuLoader();
            try (Stream<Path> stream = Files.walk(menusDir)) {
                for (Path file : (Iterable<Path>) stream.filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml"))::iterator) {
                    try (InputStream in = Files.newInputStream(file)) {
                        dev.darkblade.croppy.api.menu.MenuDefinition menu = menuLoader.load(in, file.getFileName().toString());
                        core.getMenuRegistry().register(menu);
                        context.trackMenu(menu.getKey());
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon menu '" + menu.getKey() + "' from " + file.getFileName());
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load menu from " + file, e);
                    }
                }
            } catch (IOException e) {
                logger.warn(LogChannel.ADDON, "Error scanning addon menus directory: " + menusDir, e);
            }
        }

        // 7. Load interactions
        Path interactionsDir = root.resolve("interactions");
        if (Files.exists(interactionsDir) && Files.isDirectory(interactionsDir)) {
            YamlInteractionLoader interactionLoader = new YamlInteractionLoader();
            try (Stream<Path> stream = Files.walk(interactionsDir)) {
                for (Path file : (Iterable<Path>) stream.filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml"))::iterator) {
                    try (InputStream in = Files.newInputStream(file)) {
                        List<dev.darkblade.croppy.api.interaction.InteractionDefinition> interactions =
                                interactionLoader.loadMultiple(in, file.getFileName().toString());
                        for (dev.darkblade.croppy.api.interaction.InteractionDefinition interaction : interactions) {
                            core.getInteractionRegistry().register(interaction);
                            context.trackInteraction(interaction.key());
                            addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon interaction '" + interaction.key() + "' from " + file.getFileName());
                        }
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load interaction from " + file, e);
                    }
                }
            } catch (IOException e) {
                logger.warn(LogChannel.ADDON, "Error scanning addon interactions directory: " + interactionsDir, e);
            }
        }

        // 8. Load crafting recipes
        Path craftingDir = root.resolve("crafting");
        if (Files.exists(craftingDir) && Files.isDirectory(craftingDir)) {
            YamlCraftingRecipeLoader craftingLoader = new YamlCraftingRecipeLoader();
            try (Stream<Path> stream = Files.walk(craftingDir)) {
                for (Path file : (Iterable<Path>) stream.filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml"))::iterator) {
                    try (InputStream in = Files.newInputStream(file)) {
                        dev.darkblade.croppy.api.crafting.CraftingRecipe recipe = craftingLoader.load(in, file.getFileName().toString());
                        core.getCraftingRecipeRegistry().register(recipe);
                        context.trackCraftingRecipe(recipe.getKey());
                        if (plugin != null && plugin.getCraftingRecipeService() != null) {
                            plugin.getCraftingRecipeService().registerRecipe(recipe);
                        }
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon crafting recipe '" + recipe.getKey() + "' from " + file.getFileName());
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load crafting recipe from " + file, e);
                    }
                }
            } catch (IOException e) {
                logger.warn(LogChannel.ADDON, "Error scanning addon crafting directory: " + craftingDir, e);
            }
        }

        // 9. Load declarative glyphs
        Path glyphsDir = root.resolve("glyphs");
        if (Files.exists(glyphsDir) && Files.isDirectory(glyphsDir) && core.getGlyphRegistry() != null) {
            YamlGlyphLoader glyphLoader = new YamlGlyphLoader();
            String defaultNs = context.getDescription().namespace();
            try (Stream<Path> stream = Files.walk(glyphsDir)) {
                for (Path file : (Iterable<Path>) stream.filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml"))::iterator) {
                    try (InputStream in = Files.newInputStream(file)) {
                        List<GlyphDefinition> glyphs = glyphLoader.load(in, file.getFileName().toString(), defaultNs);
                        for (GlyphDefinition glyph : glyphs) {
                            core.getGlyphRegistry().register(glyph);
                            context.trackGlyph(glyph.getKey());
                            addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon glyph '" + glyph.getKey() + "' from " + file.getFileName());
                        }
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load glyph from " + file, e);
                    }
                }
            } catch (IOException e) {
                logger.warn(LogChannel.ADDON, "Error scanning addon glyphs directory: " + glyphsDir, e);
            }
        }

        // 10. Load declarative guides
        Path guidesDir = root.resolve("guides");
        if (Files.exists(guidesDir) && Files.isDirectory(guidesDir) && core.getGuideRegistry() != null) {
            YamlGuideLoader guideLoader = new YamlGuideLoader();
            String defaultNs = context.getDescription().namespace();
            try (Stream<Path> stream = Files.walk(guidesDir)) {
                for (Path file : (Iterable<Path>) stream.filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml"))::iterator) {
                    try (InputStream in = Files.newInputStream(file)) {
                        List<GuideDefinition> guides = guideLoader.load(in, file.getFileName().toString(), defaultNs);
                        for (GuideDefinition guide : guides) {
                            core.getGuideRegistry().register(guide);
                            context.trackGuide(guide.getKey());
                            addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon guide '" + guide.getKey() + "' from " + file.getFileName());
                        }
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load guide from " + file, e);
                    }
                }
            } catch (IOException e) {
                logger.warn(LogChannel.ADDON, "Error scanning addon guides directory: " + guidesDir, e);
            }
        }

        // 11. Load declarative sounds
        Path soundsDir = root.resolve("sounds");
        if (Files.exists(soundsDir) && Files.isDirectory(soundsDir) && core.getSoundRegistry() != null) {
            YamlSoundLoader soundLoader = new YamlSoundLoader();
            String defaultNs = context.getDescription().namespace();
            try (Stream<Path> stream = Files.walk(soundsDir)) {
                for (Path file : (Iterable<Path>) stream.filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml"))::iterator) {
                    try (InputStream in = Files.newInputStream(file)) {
                        List<SoundDefinition> sounds = soundLoader.load(in, file.getFileName().toString(), defaultNs);
                        for (SoundDefinition sound : sounds) {
                            core.getSoundRegistry().register(sound);
                            context.trackSound(sound.getKey());
                            addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon sound '" + sound.getKey() + "' from " + file.getFileName());
                        }
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load sound from " + file, e);
                    }
                }
            } catch (IOException e) {
                logger.warn(LogChannel.ADDON, "Error scanning addon sounds directory: " + soundsDir, e);
            }
        }
    }

    private void bindLocalization(PaperAddonContext context) {
        if (messageService == null || context == null) {
            return;
        }
        String addonId = context.getDescription().id();
        String namespace = context.getDescription().namespace();
        DefaultMessageCatalog catalog = messageService.getCatalog();
        PaperAddonTranslations translations = new PaperAddonTranslations(
                namespace,
                catalog,
                () -> reloadAddonLocales(addonId)
        );
        PaperAddonMessenger messenger = new PaperAddonMessenger(namespace, messageService, translations);
        context.setLocalization(catalog, translations, messenger);
    }

    /**
     * Non-destructively extracts bundled JAR entries matching enabled {@link AddonResourceCategory}
     * policies into {@code dataFolder}, never overwriting existing files on disk.
     */
    private void extractJarResources(AddonDescription desc, Path jarPath, Path dataFolder) {
        if (dataFolder == null || Files.isDirectory(jarPath)) {
            return;
        }
        Path normalizedRoot = dataFolder.toAbsolutePath().normalize();
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName().replace('\\', '/');
                AddonResourceCategory matched = matchExtractableCategory(name);
                if (matched == null || !extractionPolicy.shouldExtract(desc.id(), matched)) {
                    continue;
                }
                Path target = normalizedRoot.resolve(name).normalize();
                if (!target.startsWith(normalizedRoot)) {
                    logger.warn(LogChannel.ADDON, "Skipping unsafe archive entry path '" + name + "' in addon '" + desc.id() + "'.");
                    continue;
                }
                if (Files.exists(target)) {
                    continue;
                }
                if (target.getParent() != null && !Files.exists(target.getParent())) {
                    Files.createDirectories(target.getParent());
                }
                try (InputStream in = jar.getInputStream(entry)) {
                    Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } catch (IOException e) {
            logger.warn(LogChannel.ADDON, "Failed to extract resources for addon '" + desc.id() + "' from " + jarPath.getFileName(), e);
        }
    }

    private static AddonResourceCategory matchExtractableCategory(String normalizedEntryName) {
        if (normalizedEntryName == null || normalizedEntryName.isEmpty()) {
            return null;
        }
        // Note: CONFIG ("config.yml") is also respected by saveDefaultConfig(); extracting it here
        // enables declarative packs with config.yml while never overwriting existing disk configs.
        for (AddonResourceCategory category : AddonResourceCategory.values()) {
            if (category.matchesJarEntry(normalizedEntryName)) {
                return category;
            }
        }
        return null;
    }

    private void loadAddonLocales(PaperAddonContext context, Path addonPath) {
        if (messageService == null || context == null || addonPath == null) {
            return;
        }
        AddonDescription desc = context.getDescription();
        YamlLocaleLoader loader = new YamlLocaleLoader();
        Map<LocaleRef, Map<String, String>> merged;

        if (Files.isDirectory(addonPath)) {
            merged = loader.loadDirectory(addonPath.resolve("locales"), logger);
        } else {
            Map<LocaleRef, Map<String, String>> bundled = loadJarLocales(jarPathOrNull(addonPath), desc.id(), loader);
            Map<LocaleRef, Map<String, String>> diskOverrides = loader.loadDirectory(context.getDataFolder().resolve("locales"), logger);
            merged = YamlLocaleLoader.mergeLocales(bundled, diskOverrides);
        }

        DefaultMessageCatalog catalog = messageService.getCatalog();
        if (!merged.isEmpty()) {
            catalog.setNamespaceCatalogs(desc.namespace(), merged);
            validateAddonLocales(desc, merged, catalog.getSourceLocale());
            context.getCroppyLogger().debug(LogChannel.I18N, () ->
                    "Loaded " + merged.size() + " locale(s) for addon '" + desc.id() + "' (namespace '" + desc.namespace() + "').");
        } else {
            catalog.removeNamespace(desc.namespace());
        }
    }

    private static Path jarPathOrNull(Path path) {
        return (path != null && Files.isRegularFile(path)) ? path : null;
    }

    private Map<LocaleRef, Map<String, String>> loadJarLocales(Path jarPath, String addonId, YamlLocaleLoader loader) {
        if (jarPath == null || !Files.exists(jarPath)) {
            return Collections.emptyMap();
        }
        Map<LocaleRef, Map<String, String>> result = new HashMap<>();
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName().replace('\\', '/');
                if (!name.startsWith("locales/") || !(name.endsWith(".yml") || name.endsWith(".yaml"))) {
                    continue;
                }
                String fileName = name.substring("locales/".length());
                if (fileName.contains("/")) {
                    continue;
                }
                String baseName = fileName.substring(0, fileName.lastIndexOf('.'));
                try (InputStream in = jar.getInputStream(entry)) {
                    LocaleRef localeRef = LocaleRef.parse(baseName);
                    Map<String, String> messages = loader.load(in, name);
                    result.put(localeRef, messages);
                } catch (Exception e) {
                    logger.warn(LogChannel.I18N, "Failed to parse bundled locale '" + name + "' in addon '" + addonId + "'", e);
                }
            }
        } catch (IOException e) {
            logger.warn(LogChannel.I18N, "Error reading bundled locales from JAR for addon '" + addonId + "'", e);
        }
        return result;
    }

    private void validateAddonLocales(AddonDescription desc,
                                      Map<LocaleRef, Map<String, String>> locales,
                                      LocaleRef sourceLocale) {
        LocaleValidator validator = new LocaleValidator();
        LocaleValidationReport report = validator.validate(sourceLocale, locales);
        if (!report.syntaxErrors().isEmpty()) {
            for (String err : report.syntaxErrors()) {
                logger.warn(LogChannel.I18N, "[Addon:" + desc.id() + "] Locale validation error: " + err);
            }
        }
        if (!report.missingKeysPerLocale().isEmpty()) {
            report.missingKeysPerLocale().forEach((locale, missing) ->
                    logger.debug(LogChannel.I18N, () ->
                            "[Addon:" + desc.id() + "] Locale [" + locale + "] is missing " + missing.size()
                                    + " key(s) present in [" + sourceLocale + "]: " + String.join(", ", missing)));
        }
    }

    /**
     * Reloads localization catalogs for a single enabled addon (with optional extraction if enabled).
     *
     * @param addonId addon identifier
     * @return true if reloaded
     */
    public synchronized boolean reloadAddonLocales(String addonId) {
        if (addonId == null || getState(addonId) != AddonState.ENABLED) {
            return false;
        }
        PaperAddonContext context = addonContexts.get(addonId);
        Path path = addonPaths.get(addonId);
        if (context == null || path == null) {
            return false;
        }
        context.setExtractionPolicy(extractionPolicy);
        bindLocalization(context);
        if (Files.isRegularFile(path) && (path.toString().endsWith(".jar") || path.toString().endsWith(".zip"))) {
            extractJarResources(context.getDescription(), path, context.getDataFolder());
        }
        loadAddonLocales(context, path);
        return true;
    }

    /**
     * Reloads localization catalogs across all currently enabled addons without unloading ClassLoaders.
     *
     * @return number of addons whose localization state was refreshed
     */
    public synchronized int reloadAllAddonLocales() {
        int reloaded = 0;
        for (AddonDescription desc : getDiscoveredAddons()) {
            if (getState(desc.id()) == AddonState.ENABLED) {
                if (reloadAddonLocales(desc.id())) {
                    reloaded++;
                }
            }
        }
        return reloaded;
    }

    private void loadJarWithDiskOverrides(PaperAddonContext context, Path jarPath) {
        Path dataFolder = context.getDataFolder();
        Set<String> diskRelativePaths = collectDiskYamlRelativePaths(dataFolder);
        if (!diskRelativePaths.isEmpty()) {
            loadDirectoryContent(context, dataFolder);
        }
        loadJarContent(context, jarPath, diskRelativePaths);
    }

    private static Set<String> collectDiskYamlRelativePaths(Path dataFolder) {
        if (dataFolder == null || !Files.exists(dataFolder) || !Files.isDirectory(dataFolder)) {
            return Set.of();
        }
        String[] contentDirs = {"items", "crops", "recipes", "stations", "processes", "menus", "interactions", "crafting", "glyphs", "guides", "sounds"};
        Set<String> paths = new HashSet<>();
        for (String dirName : contentDirs) {
            Path subDir = dataFolder.resolve(dirName);
            if (!Files.exists(subDir) || !Files.isDirectory(subDir)) {
                continue;
            }
            try (Stream<Path> stream = Files.walk(subDir)) {
                for (Path file : (Iterable<Path>) stream.filter(Files::isRegularFile)::iterator) {
                    String fileName = file.getFileName().toString();
                    if (fileName.endsWith(".yml") || fileName.endsWith(".yaml")) {
                        String rel = dataFolder.relativize(file).toString().replace('\\', '/');
                        paths.add(rel);
                    }
                }
            } catch (IOException ignored) {
            }
        }
        return paths;
    }

    private void loadJarContent(PaperAddonContext context, Path jarPath, Set<String> diskOverridePaths) {
        CroppyLogger addonLogger = context.getCroppyLogger();
        YamlSpeciesLoader speciesLoader = new YamlSpeciesLoader();
        YamlItemLoader itemLoader = new YamlItemLoader(addonLogger);
        YamlRecipeLoader recipeLoader = new YamlRecipeLoader();
        YamlStationLoader stationLoader = new YamlStationLoader();
        YamlProcessLoader processLoader = new YamlProcessLoader();
        YamlMenuLoader menuLoader = new YamlMenuLoader();
        YamlInteractionLoader interactionLoader = new YamlInteractionLoader();
        YamlCraftingRecipeLoader craftingLoader = new YamlCraftingRecipeLoader();
        YamlGlyphLoader glyphLoader = new YamlGlyphLoader();
        YamlGuideLoader guideLoader = new YamlGuideLoader();
        YamlSoundLoader soundLoader = new YamlSoundLoader();
        String defaultNs = context.getDescription().namespace();

        try (JarFile jar = new JarFile(jarPath.toFile())) {
            List<JarEntry> yamlEntries = new java.util.ArrayList<>();
            Enumeration<JarEntry> rawEntries = jar.entries();
            while (rawEntries.hasMoreElements()) {
                JarEntry entry = rawEntries.nextElement();
                String name = entry.getName().replace('\\', '/');
                if (!entry.isDirectory() && (name.endsWith(".yml") || name.endsWith(".yaml"))) {
                    if (diskOverridePaths != null && diskOverridePaths.contains(name)) {
                        addonLogger.debug(LogChannel.LOADER, () -> "Skipping bundled JAR entry '" + name + "' (overridden on disk)");
                        continue;
                    }
                    yamlEntries.add(entry);
                }
            }
            yamlEntries.sort(java.util.Comparator
                    .comparingInt((JarEntry e) -> jarLoadPriority(e.getName().replace('\\', '/')))
                    .thenComparing(e -> e.getName().replace('\\', '/')));

            for (JarEntry entry : yamlEntries) {
                String name = entry.getName().replace('\\', '/');

                // 1. Crops
                if (name.startsWith("crops/")) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        dev.darkblade.croppy.api.species.Species species = speciesLoader.load(in, name);
                        core.getSpeciesRegistry().register(species);
                        context.trackSpecies(species.getKey());
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon crop species '" + species.getKey() + "' from " + name);
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load crop species from " + name + " in " + jarPath.getFileName(), e);
                    }
                }
                // 2. Items
                else if (name.startsWith("items/")) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        String[] parts = name.split("/");
                        String category = parts.length > 2 ? parts[1] : "misc";
                        dev.darkblade.croppy.api.item.ItemDefinition def = itemLoader.load(in, category, name);
                        core.getItemRegistry().register(def);
                        context.trackItem(def.getKey());
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon item '" + def.getKey() + "' from " + name);
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load item from " + name + " in " + jarPath.getFileName(), e);
                    }
                }
                // 3. Recipes
                else if (name.startsWith("recipes/")) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        dev.darkblade.croppy.api.recipe.RecipeDefinition recipe = recipeLoader.load(in, name);
                        core.getRecipeRegistry().register(recipe);
                        context.trackRecipe(recipe.key());
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon recipe '" + recipe.key() + "' from " + name);
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load recipe from " + name + " in " + jarPath.getFileName(), e);
                    }
                }
                // 4. Stations
                else if (name.startsWith("stations/")) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        dev.darkblade.croppy.api.station.StationDefinition station = stationLoader.load(in, name);
                        core.getStationRegistry().register(station);
                        context.trackStation(station.key());
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon station '" + station.key() + "' from " + name);
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load station from " + name + " in " + jarPath.getFileName(), e);
                    }
                }
                // 5. Processes
                else if (name.startsWith("processes/")) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        dev.darkblade.croppy.api.process.ProcessDefinition process = processLoader.load(in, name);
                        core.getProcessRegistry().register(process);
                        context.trackProcess(process.key());
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon process '" + process.key() + "' from " + name);
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load process from " + name + " in " + jarPath.getFileName(), e);
                    }
                }
                // 6. Menus
                else if (name.startsWith("menus/")) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        dev.darkblade.croppy.api.menu.MenuDefinition menu = menuLoader.load(in, name);
                        core.getMenuRegistry().register(menu);
                        context.trackMenu(menu.getKey());
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon menu '" + menu.getKey() + "' from " + name);
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load menu from " + name + " in " + jarPath.getFileName(), e);
                    }
                }
                // 7. Interactions
                else if (name.startsWith("interactions/")) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        List<dev.darkblade.croppy.api.interaction.InteractionDefinition> interactions =
                                interactionLoader.loadMultiple(in, name);
                        for (dev.darkblade.croppy.api.interaction.InteractionDefinition interaction : interactions) {
                            core.getInteractionRegistry().register(interaction);
                            context.trackInteraction(interaction.key());
                            addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon interaction '" + interaction.key() + "' from " + name);
                        }
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load interaction from " + name + " in " + jarPath.getFileName(), e);
                    }
                }
                // 8. Crafting recipes
                else if (name.startsWith("crafting/")) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        dev.darkblade.croppy.api.crafting.CraftingRecipe recipe = craftingLoader.load(in, name);
                        core.getCraftingRecipeRegistry().register(recipe);
                        context.trackCraftingRecipe(recipe.getKey());
                        if (plugin != null && plugin.getCraftingRecipeService() != null) {
                            plugin.getCraftingRecipeService().registerRecipe(recipe);
                        }
                        addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon crafting recipe '" + recipe.getKey() + "' from " + name);
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load crafting recipe from " + name + " in " + jarPath.getFileName(), e);
                    }
                }
                // 9. Declarative glyphs
                else if (name.startsWith("glyphs/") && core.getGlyphRegistry() != null) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        List<GlyphDefinition> glyphs = glyphLoader.load(in, name, defaultNs);
                        for (GlyphDefinition glyph : glyphs) {
                            core.getGlyphRegistry().register(glyph);
                            context.trackGlyph(glyph.getKey());
                            addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon glyph '" + glyph.getKey() + "' from " + name);
                        }
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load glyph from " + name + " in " + jarPath.getFileName(), e);
                    }
                }
                // 10. Declarative guides
                else if (name.startsWith("guides/") && core.getGuideRegistry() != null) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        List<GuideDefinition> guides = guideLoader.load(in, name, defaultNs);
                        for (GuideDefinition guide : guides) {
                            core.getGuideRegistry().register(guide);
                            context.trackGuide(guide.getKey());
                            addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon guide '" + guide.getKey() + "' from " + name);
                        }
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load guide from " + name + " in " + jarPath.getFileName(), e);
                    }
                }
                // 11. Declarative sounds
                else if (name.startsWith("sounds/") && core.getSoundRegistry() != null) {
                    try (InputStream in = jar.getInputStream(entry)) {
                        List<SoundDefinition> sounds = soundLoader.load(in, name, defaultNs);
                        for (SoundDefinition sound : sounds) {
                            core.getSoundRegistry().register(sound);
                            context.trackSound(sound.getKey());
                            addonLogger.debug(LogChannel.LOADER, () -> "Loaded addon sound '" + sound.getKey() + "' from " + name);
                        }
                    } catch (Exception e) {
                        logger.warn(LogChannel.ADDON, "Failed to load sound from " + name + " in " + jarPath.getFileName(), e);
                    }
                }
            }
        } catch (IOException e) {
            logger.warn(LogChannel.ADDON, "Error reading JAR file " + jarPath, e);
        }
    }

    private static int jarLoadPriority(String name) {
        if (name.startsWith("items/")) return 0;
        if (name.startsWith("crops/")) return 1;
        if (name.startsWith("stations/")) return 2;
        if (name.startsWith("processes/")) return 3;
        if (name.startsWith("recipes/")) return 4;
        if (name.startsWith("menus/")) return 5;
        if (name.startsWith("interactions/")) return 6;
        if (name.startsWith("crafting/")) return 7;
        if (name.startsWith("glyphs/")) return 8;
        if (name.startsWith("guides/")) return 9;
        if (name.startsWith("sounds/")) return 10;
        return 11;
    }

    @Override
    public synchronized boolean disableAddon(String addonId) {
        if (getState(addonId) != AddonState.ENABLED) {
            return false;
        }

        CroppyAddon instance = addonInstances.get(addonId);
        PaperAddonContext context = addonContexts.get(addonId);
        AddonClassLoader loader = classLoaders.get(addonId);

        if (context != null) {
            AddonDecommissioner.decommission(instance, context, loader, core, logger, false);
        }

        addonInstances.remove(addonId);
        return super.disableAddon(addonId);
    }

    @Override
    public synchronized boolean unloadAddon(String addonId) {
        CroppyAddon instance = addonInstances.get(addonId);
        PaperAddonContext context = addonContexts.get(addonId);
        AddonClassLoader loader = classLoaders.get(addonId);

        if (context != null) {
            AddonDecommissioner.decommission(instance, context, loader, core, logger, true);
        }

        addonInstances.remove(addonId);
        classLoaders.remove(addonId);
        addonContexts.remove(addonId);

        return super.unloadAddon(addonId);
    }

    public Optional<PaperAddonContext> getContext(String addonId) {
        return Optional.ofNullable(addonContexts.get(addonId));
    }

    public Optional<AddonClassLoader> getClassLoader(String addonId) {
        return Optional.ofNullable(classLoaders.get(addonId));
    }
}
