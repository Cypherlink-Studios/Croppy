package dev.darkblade.croppy.platform.paper.resourcepack;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import dev.darkblade.croppy.api.i18n.ItemLocaleMode;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.JulCroppyLogger;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.painting.PaintingDefinition;
import dev.darkblade.croppy.api.painting.PaintingRegistry;
import dev.darkblade.croppy.api.resourcepack.PackBuildResult;
import dev.darkblade.croppy.api.resourcepack.ResourcePackCompiler;
import dev.darkblade.croppy.api.resourcepack.ResourcePackService;
import dev.darkblade.croppy.core.resourcepack.DefaultResourcePackCompiler;
import dev.darkblade.croppy.platform.paper.CroppyPlugin;
import dev.darkblade.croppy.platform.paper.config.PluginConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * Paper platform implementation of {@link ResourcePackService} that manages asynchronous
 * compilation, local directory exports, the embedded HTTP server, and player delivery.
 */
public class PaperResourcePackService implements ResourcePackService, Listener {

    private final CroppyPlugin plugin;
    private final PluginConfig config;
    private final ResourcePackCompiler compiler;
    private final CroppyLogger logger;

    private final Path exportsDir;
    private final Path outputZipFile;
    private final Path basePackDir;
    private final Path addonsDir;

    private final AtomicReference<PackBuildResult> activePack = new AtomicReference<>();
    private final Function<Player, ClientVersion> clientVersionResolver;
    private EmbeddedPackHttpServer httpServer;

    public PaperResourcePackService(CroppyPlugin plugin, PluginConfig config) {
        this(plugin, config,
                Objects.requireNonNull(plugin, "plugin cannot be null").getLogger() != null
                        ? new JulCroppyLogger(plugin.getLogger())
                        : NoOpCroppyLogger.INSTANCE);
    }

    public PaperResourcePackService(CroppyPlugin plugin, PluginConfig config, CroppyLogger logger) {
        this(plugin, config, logger, PaperResourcePackService::resolveClientVersion);
    }

    PaperResourcePackService(
            CroppyPlugin plugin,
            PluginConfig config,
            CroppyLogger logger,
            Function<Player, ClientVersion> clientVersionResolver
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin cannot be null");
        this.config = Objects.requireNonNull(config, "config cannot be null");
        this.logger = Objects.requireNonNull(logger, "logger cannot be null");
        this.clientVersionResolver = Objects.requireNonNull(clientVersionResolver, "clientVersionResolver cannot be null");
        this.compiler = new DefaultResourcePackCompiler(this.logger);

        Path dataPath = plugin.getDataFolder().toPath();
        this.exportsDir = dataPath.resolve("exports");
        this.outputZipFile = exportsDir.resolve("croppy-unified-pack.zip");
        this.addonsDir = dataPath.resolve("addons");

        // Primary base pack path in data folder, with fallback to root repository path if in development
        Path customBase = dataPath.resolve("resourcepack");
        if (Files.exists(customBase)) {
            this.basePackDir = customBase;
        } else {
            Path rootDevBase = Path.of("resourcepack");
            this.basePackDir = Files.exists(rootDevBase) ? rootDevBase : customBase;
        }
    }

    /**
     * Initializes the service, starting the embedded HTTP server and loading existing pack metadata.
     */
    public void start() {
        if (!Files.exists(exportsDir)) {
            try {
                Files.createDirectories(exportsDir);
            } catch (IOException e) {
                logger.warn(LogChannel.PACK, "Failed to create exports directory: " + e.getMessage(), e);
            }
        }

        // Check if an existing compiled pack is on disk
        if (Files.exists(outputZipFile)) {
            try {
                PackBuildResult loaded = computeExistingPackResult(outputZipFile);
                activePack.set(loaded);
                logger.debug(LogChannel.PACK, () -> String.format("Loaded existing companion resource pack (Size: %.2f MB, SHA-1: %s)",
                        loaded.sizeBytes() / (1024.0 * 1024.0), loaded.sha1Hex()));
            } catch (Exception e) {
                logger.warn(LogChannel.PACK, "Failed to inspect existing resource pack archive: " + e.getMessage());
            }
        }

        // Start embedded HTTP server if enabled
        if (config.isResourcePackServerEnabled()) {
            this.httpServer = new EmbeddedPackHttpServer(
                    config.getResourcePackServerHost(),
                    config.getResourcePackServerPort(),
                    outputZipFile,
                    activePack::get,
                    logger
            );
            httpServer.start();
        }

        // Register join and status listeners
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Gracefully stops the service and embedded HTTP server.
     */
    public void shutdown() {
        if (httpServer != null) {
            httpServer.stop();
            httpServer = null;
        }
    }

    @Override
    public CompletableFuture<PackBuildResult> buildPackAsync() {
        CompletableFuture<PackBuildResult> future = new CompletableFuture<>();

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Path tempLangRoot = null;
            try {
                List<Path> addonSources = new ArrayList<>();
                if (config.getItemLocaleMode() == ItemLocaleMode.HYBRID_RESOURCE_PACK
                        && plugin.getMessageService() != null) {
                    tempLangRoot = Files.createTempDirectory("croppy-rp-lang-");
                    int langCount = ResourcePackLangCompiler.compile(plugin.getMessageService().getCatalog(), tempLangRoot);
                    if (langCount > 0) {
                        addonSources.add(tempLangRoot);
                    }
                }
                addonSources.addAll(discoverAddonAssetSources());
                PackBuildResult result = compiler.compile(basePackDir, addonSources, outputZipFile);
                if (plugin.getCore() != null) {
                    validatePaintingTextures(plugin.getCore().getPaintingRegistry(), outputZipFile, logger);
                }
                activePack.set(result);
                future.complete(result);
            } catch (Throwable t) {
                logger.error(LogChannel.PACK, "Failed to build unified companion resource pack: " + t.getMessage(), t);
                future.completeExceptionally(t);
            } finally {
                deleteDirectoryQuietly(tempLangRoot);
            }
        });

        return future;
    }

    @Override
    public Optional<PackBuildResult> getActivePack() {
        return Optional.ofNullable(activePack.get());
    }

    @Override
    public boolean sendPack(UUID playerUniqueId) {
        Player player = Bukkit.getPlayer(playerUniqueId);
        if (player == null || !player.isOnline()) {
            return false;
        }

        if (!checkClientCompatibility(player)) {
            return false;
        }

        PackBuildResult pack = activePack.get();
        if (pack == null) {
            return false;
        }

        String url = resolvePublicUrl();
        if (url == null || url.isBlank()) {
            return false;
        }

        Component promptComponent = MiniMessage.miniMessage().deserialize(config.getResourcePackPrompt());
        boolean required = config.isResourcePackRequired();

        player.setResourcePack(url, pack.sha1Hex(), required, promptComponent);
        return true;
    }

    /**
     * Checks whether the given client protocol version supports Croppy's 1.21.4+ {@code item_model} resource pack.
     * Logs a diagnostic warning if an older client connects via a protocol translator (such as ViaBackwards).
     */
    boolean checkClientCompatibility(Player player) {
        return checkClientCompatibility(player, clientVersionResolver, logger);
    }

    static boolean checkClientCompatibility(
            Player player,
            Function<Player, ClientVersion> clientVersionResolver,
            CroppyLogger logger
    ) {
        if (player == null) {
            return false;
        }
        ClientVersion clientVersion = clientVersionResolver.apply(player);
        if (!isClientVersionSupported(clientVersion)) {
            String verLabel = (clientVersion != null) ? clientVersion.getReleaseName() : "unknown";
            if (logger != null) {
                logger.warn(LogChannel.PACK,
                        "Player " + player.getName() + " connected with client version " + verLabel
                                + " (< 1.21.4). Skipping companion resource pack dispatch because native item_model definitions require Minecraft 1.21.4–1.21.11.");
            }
            return false;
        }
        return true;
    }

    static boolean isClientVersionSupported(ClientVersion clientVersion) {
        if (clientVersion == null
                || clientVersion == ClientVersion.UNKNOWN
                || clientVersion == ClientVersion.HIGHER_THAN_SUPPORTED_VERSIONS) {
            return true;
        }
        if (clientVersion == ClientVersion.LOWER_THAN_SUPPORTED_VERSIONS) {
            return false;
        }
        return clientVersion.isNewerThanOrEquals(ClientVersion.V_1_21_4);
    }

    private static ClientVersion resolveClientVersion(Player player) {
        try {
            PacketEventsAPI<?> api = PacketEvents.getAPI();
            if (api == null) {
                return ClientVersion.UNKNOWN;
            }
            PlayerManager playerManager = api.getPlayerManager();
            if (playerManager == null) {
                return ClientVersion.UNKNOWN;
            }
            ClientVersion version = playerManager.getClientVersion(player);
            return version != null ? version : ClientVersion.UNKNOWN;
        } catch (Throwable ignored) {
            return ClientVersion.UNKNOWN;
        }
    }

    @Override
    public int sendPackToAll() {
        int count = 0;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (sendPack(online.getUniqueId())) {
                count++;
            }
        }
        return count;
    }

    public String resolvePublicUrl() {
        String configuredUrl = config.getResourcePackPublicUrl();
        if (configuredUrl != null && !configuredUrl.isBlank()) {
            return configuredUrl.trim();
        }

        if (httpServer != null && httpServer.isRunning()) {
            String host = httpServer.getHost();
            if (host.equals("0.0.0.0") || host.isBlank()) {
                try {
                    host = InetAddress.getLocalHost().getHostAddress();
                } catch (Exception e) {
                    host = "127.0.0.1";
                }
            }
            return "http://" + host + ":" + httpServer.getPort() + "/pack/croppy-unified-pack.zip";
        }

        return null;
    }

    private List<Path> discoverAddonAssetSources() {
        List<Path> dirSources = new ArrayList<>();
        List<Path> archiveSources = new ArrayList<>();
        if (!Files.exists(addonsDir) || !Files.isDirectory(addonsDir)) {
            return dirSources;
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(addonsDir)) {
            for (Path entry : stream) {
                if (Files.isDirectory(entry)) {
                    dirSources.add(entry);
                } else if (Files.isRegularFile(entry)) {
                    String name = entry.getFileName().toString().toLowerCase();
                    if (name.endsWith(".jar") || name.endsWith(".zip")) {
                        archiveSources.add(entry);
                    }
                }
            }
        } catch (IOException e) {
            logger.warn(LogChannel.PACK, "Error scanning addons directory for assets: " + e.getMessage());
        }

        // Directories first so disk-extracted overrides take precedence over bundled JAR archives
        dirSources.addAll(archiveSources);
        return dirSources;
    }

    /**
     * Validates that every registered custom painting variant has a matching PNG texture
     * inside the compiled unified resource pack ZIP, logging diagnostic warnings if absent.
     *
     * @return number of missing painting textures detected
     */
    static int validatePaintingTextures(PaintingRegistry paintingRegistry, Path compiledZip, CroppyLogger logger) {
        if (paintingRegistry == null || paintingRegistry.isEmpty() || compiledZip == null || !Files.exists(compiledZip)) {
            return 0;
        }
        int missing = 0;
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(compiledZip.toFile())) {
            for (PaintingDefinition def : paintingRegistry.values()) {
                String expectedPath = "assets/" + def.assetId().namespace()
                        + "/textures/painting/" + def.assetId().value() + ".png";
                if (zip.getEntry(expectedPath) == null) {
                    missing++;
                    if (logger != null) {
                        logger.warn(LogChannel.PACK,
                                "Custom painting '" + def.key() + "' references missing texture '"
                                        + expectedPath + "' in unified resource pack.");
                    }
                }
            }
        } catch (IOException e) {
            if (logger != null) {
                logger.warn(LogChannel.PACK, "Failed to validate painting textures in compiled pack: " + e.getMessage());
            }
        }
        return missing;
    }

    private static void deleteDirectoryQuietly(Path root) {
        if (root == null || !Files.exists(root)) {
            return;
        }
        try (var walk = Files.walk(root)) {
            walk.sorted(java.util.Comparator.reverseOrder())
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (IOException ignored) {
                        }
                    });
        } catch (IOException ignored) {
        }
    }

    private PackBuildResult computeExistingPackResult(Path zipPath) throws IOException, NoSuchAlgorithmException {
        MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
        long size = Files.size(zipPath);

        byte[] buffer = new byte[8192];
        try (InputStream fis = Files.newInputStream(zipPath);
             DigestInputStream dis = new DigestInputStream(fis, sha1)) {
            while (dis.read(buffer) != -1) {
                // stream through to compute digest
            }
        }

        byte[] digest = sha1.digest();
        StringBuilder sb = new StringBuilder(40);
        for (byte b : digest) {
            sb.append(String.format("%02x", b));
        }

        return new PackBuildResult(zipPath, sb.toString(), digest, size, 0, 0L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!config.isResourcePackAutoSendOnJoin()) {
            return;
        }

        // Delay prompt by 20 ticks (1 second) to allow world chunk sync
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (event.getPlayer().isOnline()) {
                sendPack(event.getPlayer().getUniqueId());
            }
        }, 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onResourcePackStatus(PlayerResourcePackStatusEvent event) {
        Player player = event.getPlayer();
        PlayerResourcePackStatusEvent.Status status = event.getStatus();

        if (status == PlayerResourcePackStatusEvent.Status.DECLINED) {
            logger.debug(LogChannel.PACK, () -> String.format("Player %s declined companion resource pack download.", player.getName()));
        } else if (status == PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD) {
            logger.warn(LogChannel.PACK, String.format("Player %s failed to download companion resource pack.", player.getName()));
        } else if (status == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) {
            logger.debug(LogChannel.PACK, () -> String.format("Player %s successfully applied companion resource pack.", player.getName()));
        }
    }
}
