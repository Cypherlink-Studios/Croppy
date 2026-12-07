package dev.darkblade.croppy.platform.paper.sound;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.resourcepack.ResourcePackService;
import dev.darkblade.croppy.api.sound.SoundCategory;
import dev.darkblade.croppy.api.sound.SoundDefinition;
import dev.darkblade.croppy.api.sound.SoundPlaybackMode;
import dev.darkblade.croppy.api.sound.SoundRegistry;
import dev.darkblade.croppy.api.sound.SoundService;
import dev.darkblade.croppy.api.sound.StationSoundEvent;
import dev.darkblade.croppy.api.station.StationInstance;
import dev.darkblade.croppy.api.world.BlockPosition;
import dev.darkblade.croppy.core.sound.SoundKeyNormalizer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Paper platform implementation of {@link SoundService} that dispatches custom and vanilla sounds
 * via Paper's string-based sound API with per-player resource pack and bundled-asset fallback.
 */
public final class PaperSoundService implements SoundService {

    private static final double MIN_SPATIAL_RANGE = 16.0;
    private static final double MAX_SPATIAL_RANGE = 64.0;
    private static final org.bukkit.SoundCategory UI_OR_MASTER_CATEGORY = resolveUiCategory();

    private final SoundRegistry soundRegistry;
    private final ResourcePackService resourcePackService;
    private final Supplier<SoundPlaybackMode> modeSupplier;
    private final CroppyLogger logger;

    public PaperSoundService(
            SoundRegistry soundRegistry,
            ResourcePackService resourcePackService,
            Supplier<SoundPlaybackMode> modeSupplier,
            CroppyLogger logger
    ) {
        this.soundRegistry = Objects.requireNonNull(soundRegistry, "soundRegistry cannot be null");
        this.resourcePackService = resourcePackService;
        this.modeSupplier = modeSupplier != null ? modeSupplier : () -> SoundPlaybackMode.AUTO;
        this.logger = logger != null ? logger : NoOpCroppyLogger.INSTANCE;
    }

    @Override
    public SoundPlaybackMode getPlaybackMode() {
        SoundPlaybackMode mode = modeSupplier.get();
        return mode != null ? mode : SoundPlaybackMode.AUTO;
    }

    @Override
    public void playToPlayer(UUID playerId, Key soundKey) {
        playToPlayer(playerId, soundKey, -1.0f, -1.0f);
    }

    @Override
    public void playToPlayer(UUID playerId, Key soundKey, float volumeOverride, float pitchOverride) {
        if (playerId == null || soundKey == null || Bukkit.getServer() == null) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player != null && player.isOnline()) {
            play(player, soundKey, volumeOverride, pitchOverride);
        }
    }

    @Override
    public void playAt(BlockPosition position, Key soundKey) {
        playAt(position, soundKey, -1.0f, -1.0f);
    }

    @Override
    public void playAt(BlockPosition position, Key soundKey, float volumeOverride, float pitchOverride) {
        if (position == null || soundKey == null || Bukkit.getServer() == null) {
            return;
        }
        World world = Bukkit.getWorld(position.worldName());
        if (world == null) {
            return;
        }
        Location center = new Location(world, position.x() + 0.5, position.y() + 0.5, position.z() + 0.5);
        playAt(center, soundKey, volumeOverride, pitchOverride);
    }

    @Override
    public void playRawToPlayer(UUID playerId, String rawSound, float volume, float pitch) {
        if (playerId == null || rawSound == null || rawSound.isBlank() || Bukkit.getServer() == null) {
            return;
        }
        Player player = Bukkit.getPlayer(playerId);
        if (player != null && player.isOnline()) {
            playRaw(player, rawSound, volume, pitch);
        }
    }

    @Override
    public void playRawAt(BlockPosition position, String rawSound, float volume, float pitch) {
        if (position == null || rawSound == null || rawSound.isBlank() || Bukkit.getServer() == null) {
            return;
        }
        World world = Bukkit.getWorld(position.worldName());
        if (world == null) {
            return;
        }
        Location center = new Location(world, position.x() + 0.5, position.y() + 0.5, position.z() + 0.5);
        playRawAt(center, rawSound, volume, pitch);
    }

    /**
     * Plays a logical or direct sound key personally to an online {@link Player}.
     */
    public void play(Player player, Key soundKey) {
        play(player, soundKey, -1.0f, -1.0f);
    }

    /**
     * Plays a logical or direct sound key personally to an online {@link Player} with optional overrides.
     */
    public void play(Player player, Key soundKey, float volumeOverride, float pitchOverride) {
        if (player == null || soundKey == null) {
            return;
        }
        Optional<SoundDefinition> defOpt = soundRegistry.get(soundKey);
        if (defOpt.isPresent()) {
            SoundDefinition def = defOpt.get();
            float vol = volumeOverride > 0.0f ? volumeOverride : def.volume();
            float pitch = applyPitchVariance(pitchOverride > 0.0f ? pitchOverride : def.pitch(), def.pitchVariance());
            resolveSoundForPlayer(player.getUniqueId(), def).ifPresent(soundStr ->
                    dispatchToPlayer(player, player.getLocation(), soundStr, def.category(), vol, pitch));
            return;
        }

        float vol = volumeOverride > 0.0f ? volumeOverride : 1.0f;
        float pitch = clampPitch(pitchOverride > 0.0f ? pitchOverride : 1.0f);
        dispatchToPlayer(player, player.getLocation(), soundKey.asString(), SoundCategory.PLAYERS, vol, pitch);
    }

    /**
     * Broadcasts a logical or direct sound key spatially at a Bukkit {@link Location}.
     */
    public void playAt(Location location, Key soundKey) {
        playAt(location, soundKey, -1.0f, -1.0f);
    }

    /**
     * Broadcasts a logical or direct sound key spatially at a Bukkit {@link Location} with optional overrides.
     */
    public void playAt(Location location, Key soundKey, float volumeOverride, float pitchOverride) {
        if (location == null || location.getWorld() == null || soundKey == null) {
            return;
        }
        Optional<SoundDefinition> defOpt = soundRegistry.get(soundKey);
        if (defOpt.isPresent()) {
            SoundDefinition def = defOpt.get();
            float vol = volumeOverride > 0.0f ? volumeOverride : def.volume();
            float pitch = applyPitchVariance(pitchOverride > 0.0f ? pitchOverride : def.pitch(), def.pitchVariance());
            broadcastSpatial(location, def, vol, pitch);
            return;
        }

        float vol = volumeOverride > 0.0f ? volumeOverride : 1.0f;
        float pitch = clampPitch(pitchOverride > 0.0f ? pitchOverride : 1.0f);
        broadcastRawSpatial(location, soundKey, SoundCategory.BLOCKS, vol, pitch);
    }

    /**
     * Plays a station lifecycle or interaction event sound, resolving per-station {@code sounds:}
     * overrides before falling back to the canonical core {@code croppy:station.<eventId>} key.
     *
     * @param actor   acting player (may be null for non-player or block-only triggers)
     * @param station station instance
     * @param eventId canonical event id (see {@link StationSoundEvent})
     */
    public void playStationEvent(Player actor, StationInstance station, String eventId) {
        if (station == null || eventId == null || eventId.isBlank()) {
            return;
        }
        Key targetKey = resolveStationEventKey(station, eventId);
        Optional<SoundDefinition> defOpt = soundRegistry.get(targetKey);

        boolean spatial = defOpt.map(SoundDefinition::spatial).orElse(true);
        if (!spatial && actor != null) {
            play(actor, targetKey);
            return;
        }

        World world = (actor != null) ? actor.getWorld() : resolveWorld(station.getPosition());
        if (world != null) {
            BlockPosition pos = station.getPosition();
            Location center = new Location(world, pos.x() + 0.5, pos.y() + 0.5, pos.z() + 0.5);
            playAt(center, targetKey);
        } else if (actor != null) {
            play(actor, targetKey);
        }
    }

    /**
     * Plays a station lifecycle or interaction event sound at an explicit world {@link Location}
     * (useful during station dismantling where no actor Player reference is required).
     */
    public void playStationEventAt(Location location, StationInstance station, String eventId) {
        if (location == null || location.getWorld() == null || station == null || eventId == null || eventId.isBlank()) {
            return;
        }
        Key targetKey = resolveStationEventKey(station, eventId);
        playAt(location, targetKey);
    }

    /**
     * Resolves a raw YAML sound identifier string personally to a player.
     * If the normalized key is registered in {@link SoundRegistry}, uses the registered definition;
     * otherwise plays the normalized string directly.
     */
    public void playRaw(Player player, String rawSound, float volumeOverride, float pitchOverride) {
        if (player == null || rawSound == null || rawSound.isBlank()) {
            return;
        }
        Optional<Key> keyOpt = resolveRawKey(rawSound);
        if (keyOpt.isEmpty()) {
            return;
        }
        Key key = keyOpt.get();
        Optional<SoundDefinition> defOpt = soundRegistry.get(key);
        if (defOpt.isPresent()) {
            SoundDefinition def = defOpt.get();
            float vol = volumeOverride > 0.0f ? volumeOverride : def.volume();
            float pitch = applyPitchVariance(pitchOverride > 0.0f ? pitchOverride : def.pitch(), def.pitchVariance());
            resolveSoundForPlayer(player.getUniqueId(), def).ifPresent(soundStr ->
                    dispatchToPlayer(player, player.getLocation(), soundStr, def.category(), vol, pitch));
            return;
        }

        float vol = volumeOverride > 0.0f ? volumeOverride : 1.0f;
        float pitch = clampPitch(pitchOverride > 0.0f ? pitchOverride : 1.0f);
        dispatchToPlayer(player, player.getLocation(), key.asString(), SoundCategory.PLAYERS, vol, pitch);
    }

    /**
     * Resolves a raw YAML sound identifier string spatially at a Bukkit {@link Location}.
     * If the normalized key is registered in {@link SoundRegistry}, uses the registered definition;
     * otherwise broadcasts the normalized string directly.
     */
    public void playRawAt(Location location, String rawSound, float volumeOverride, float pitchOverride) {
        if (location == null || location.getWorld() == null || rawSound == null || rawSound.isBlank()) {
            return;
        }
        Optional<Key> keyOpt = resolveRawKey(rawSound);
        if (keyOpt.isEmpty()) {
            return;
        }
        Key key = keyOpt.get();
        Optional<SoundDefinition> defOpt = soundRegistry.get(key);
        if (defOpt.isPresent()) {
            SoundDefinition def = defOpt.get();
            float vol = volumeOverride > 0.0f ? volumeOverride : def.volume();
            float pitch = applyPitchVariance(pitchOverride > 0.0f ? pitchOverride : def.pitch(), def.pitchVariance());
            broadcastSpatial(location, def, vol, pitch);
            return;
        }

        float vol = volumeOverride > 0.0f ? volumeOverride : 1.0f;
        float pitch = clampPitch(pitchOverride > 0.0f ? pitchOverride : 1.0f);
        broadcastRawSpatial(location, key, SoundCategory.BLOCKS, vol, pitch);
    }

    /**
     * Resolves the effective sound event key for a station lifecycle/interaction event.
     */
    public Key resolveStationEventKey(StationInstance station, String eventId) {
        return station.getDefinition()
                .getSoundOverride(eventId)
                .orElseGet(() -> StationSoundEvent.defaultKey(eventId));
    }

    /**
     * Resolves which sound string should be sent to a specific player for the given {@link SoundDefinition}
     * according to the active {@link SoundPlaybackMode}, per-player pack status, and compiled pack
     * sound availability.
     */
    public Optional<String> resolveSoundForPlayer(UUID playerId, SoundDefinition definition) {
        Objects.requireNonNull(definition, "definition cannot be null");
        if (!definition.isCustomSound()) {
            return Optional.of(definition.sound().asString());
        }

        SoundPlaybackMode mode = getPlaybackMode();
        return switch (mode) {
            case ALWAYS_CUSTOM -> Optional.of(definition.sound().asString());
            case ALWAYS_FALLBACK -> definition.getFallback().map(Key::asString);
            case AUTO -> {
                boolean hasPack = resourcePackService != null && playerId != null
                        && resourcePackService.hasLoadedPack(playerId);
                boolean hasAsset = resourcePackService != null
                        && resourcePackService.hasAvailableSound(definition.sound());
                if (hasPack && hasAsset) {
                    yield Optional.of(definition.sound().asString());
                }
                yield definition.getFallback().map(Key::asString);
            }
        };
    }

    private Optional<Key> resolveRawKey(String rawSound) {
        // Prefer exact match under default croppy namespace if unnamespaced key exists in registry
        if (!rawSound.contains(":")) {
            Optional<Key> croppyCandidate = SoundKeyNormalizer.normalize(rawSound, Key.DEFAULT_NAMESPACE);
            if (croppyCandidate.isPresent() && soundRegistry.contains(croppyCandidate.get())) {
                return croppyCandidate;
            }
        }
        return SoundKeyNormalizer.normalize(rawSound, "minecraft");
    }

    private void broadcastSpatial(Location location, SoundDefinition def, float volume, float pitch) {
        World world = location.getWorld();
        if (world == null) {
            return;
        }
        double range = Math.min(MAX_SPATIAL_RANGE, Math.max(MIN_SPATIAL_RANGE, MIN_SPATIAL_RANGE * volume));
        double rangeSq = range * range;
        for (Player viewer : world.getPlayers()) {
            if (viewer == null || !viewer.isOnline()) {
                continue;
            }
            if (viewer.getLocation().distanceSquared(location) > rangeSq) {
                continue;
            }
            resolveSoundForPlayer(viewer.getUniqueId(), def).ifPresent(soundStr ->
                    dispatchToPlayer(viewer, location, soundStr, def.category(), volume, pitch));
        }
    }

    private void broadcastRawSpatial(Location location, Key rawKey, SoundCategory category, float volume, float pitch) {
        World world = location.getWorld();
        if (world == null) {
            return;
        }
        try {
            world.playSound(location, rawKey.asString(), toBukkitCategory(category), volume, pitch);
        } catch (Exception ex) {
            logger.trace(LogChannel.STATION,
                    () -> "Failed to broadcast raw sound '" + rawKey + "' at " + location, ex);
        }
    }

    private void dispatchToPlayer(
            Player player,
            Location location,
            String soundString,
            SoundCategory category,
            float volume,
            float pitch
    ) {
        try {
            player.playSound(location, soundString, toBukkitCategory(category), volume, pitch);
        } catch (Exception ex) {
            logger.trace(LogChannel.STATION,
                    () -> "Failed to play sound '" + soundString + "' to " + player.getName(), ex);
        }
    }

    private static World resolveWorld(BlockPosition pos) {
        if (pos == null || Bukkit.getServer() == null) {
            return null;
        }
        return Bukkit.getWorld(pos.worldName());
    }

    static float applyPitchVariance(float basePitch, float variance) {
        if (variance <= 0.0f) {
            return clampPitch(basePitch);
        }
        float offset = (float) ThreadLocalRandom.current().nextDouble(-variance, variance);
        return clampPitch(basePitch + offset);
    }

    private static float clampPitch(float pitch) {
        return Math.max(SoundDefinition.MIN_PITCH, Math.min(SoundDefinition.MAX_PITCH, pitch));
    }

    static org.bukkit.SoundCategory toBukkitCategory(SoundCategory category) {
        if (category == null) {
            return org.bukkit.SoundCategory.BLOCKS;
        }
        return switch (category) {
            case MASTER -> org.bukkit.SoundCategory.MASTER;
            case MUSIC -> org.bukkit.SoundCategory.MUSIC;
            case RECORDS -> org.bukkit.SoundCategory.RECORDS;
            case WEATHER -> org.bukkit.SoundCategory.WEATHER;
            case BLOCKS -> org.bukkit.SoundCategory.BLOCKS;
            case HOSTILE -> org.bukkit.SoundCategory.HOSTILE;
            case NEUTRAL -> org.bukkit.SoundCategory.NEUTRAL;
            case PLAYERS -> org.bukkit.SoundCategory.PLAYERS;
            case AMBIENT -> org.bukkit.SoundCategory.AMBIENT;
            case VOICE -> org.bukkit.SoundCategory.VOICE;
            case UI -> UI_OR_MASTER_CATEGORY;
        };
    }

    private static org.bukkit.SoundCategory resolveUiCategory() {
        try {
            return org.bukkit.SoundCategory.valueOf("UI");
        } catch (IllegalArgumentException ignored) {
            return org.bukkit.SoundCategory.MASTER;
        }
    }
}
