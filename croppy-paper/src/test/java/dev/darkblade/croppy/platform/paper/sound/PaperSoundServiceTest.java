package dev.darkblade.croppy.platform.paper.sound;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.resourcepack.PackBuildResult;
import dev.darkblade.croppy.api.resourcepack.ResourcePackService;
import dev.darkblade.croppy.api.sound.SoundCategory;
import dev.darkblade.croppy.api.sound.SoundDefinition;
import dev.darkblade.croppy.api.sound.SoundPlaybackMode;
import dev.darkblade.croppy.api.sound.StationSoundEvent;
import dev.darkblade.croppy.api.station.StationDefinition;
import dev.darkblade.croppy.api.station.StationInteractionType;
import dev.darkblade.croppy.api.world.BlockPosition;
import dev.darkblade.croppy.core.sound.DefaultSoundRegistry;
import dev.darkblade.croppy.core.station.DefaultStationInstance;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class PaperSoundServiceTest {

    record PlayedCall(String sound, org.bukkit.SoundCategory category, float volume, float pitch) {}

    private static ResourcePackService stubPackService(Set<UUID> loadedPlayers, Set<Key> availableSounds) {
        return new ResourcePackService() {
            @Override
            public CompletableFuture<PackBuildResult> buildPackAsync() {
                return CompletableFuture.completedFuture(null);
            }

            @Override
            public Optional<PackBuildResult> getActivePack() {
                return Optional.empty();
            }

            @Override
            public boolean sendPack(UUID playerUniqueId) {
                return false;
            }

            @Override
            public int sendPackToAll() {
                return 0;
            }

            @Override
            public boolean hasLoadedPack(UUID playerUniqueId) {
                return loadedPlayers.contains(playerUniqueId);
            }

            @Override
            public boolean hasAvailableSound(Key soundKey) {
                return availableSounds.contains(soundKey);
            }
        };
    }

    private static World stubWorld(List<Player> players) {
        return (World) Proxy.newProxyInstance(
                World.class.getClassLoader(),
                new Class<?>[]{World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getPlayers" -> players;
                    case "getName" -> "world";
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "StubWorld";
                    default -> null;
                }
        );
    }

    private static Player stubPlayer(UUID uuid, String name, Location loc, List<PlayedCall> sink) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> uuid;
                    case "getName" -> name;
                    case "isOnline" -> true;
                    case "getLocation" -> loc;
                    case "getWorld" -> loc.getWorld();
                    case "playSound" -> {
                        if (args != null && args.length == 5 && args[1] instanceof String s) {
                            sink.add(new PlayedCall(s, (org.bukkit.SoundCategory) args[2], (float) args[3], (float) args[4]));
                        }
                        yield null;
                    }
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "StubPlayer(" + name + ")";
                    default -> null;
                }
        );
    }

    @Test
    void resolvesAutoAlwaysCustomAndAlwaysFallbackModesCorrectly() {
        UUID playerWithPack = UUID.randomUUID();
        UUID playerWithoutPack = UUID.randomUUID();
        Key sizzleKey = Key.of("croppy", "station.skillet.sizzle");
        Key boilKey = Key.of("croppy", "station.cooking_pot.boil");

        SoundDefinition sizzle = new SoundDefinition(
                sizzleKey, sizzleKey, Key.of("minecraft", "block.fire.extinguish"),
                SoundCategory.BLOCKS, 0.4f, 1.4f, 0.0f, true);
        SoundDefinition boil = new SoundDefinition(
                boilKey, boilKey, Key.of("minecraft", "block.bubble_column.upwards_inside"),
                SoundCategory.BLOCKS, 0.5f, 1.2f, 0.0f, true);

        DefaultSoundRegistry registry = new DefaultSoundRegistry();
        registry.register(sizzle);
        registry.register(boil);

        ResourcePackService packService = stubPackService(Set.of(playerWithPack), Set.of(sizzleKey));
        AtomicReference<SoundPlaybackMode> mode = new AtomicReference<>(SoundPlaybackMode.AUTO);
        PaperSoundService soundService = new PaperSoundService(registry, packService, mode::get, NoOpCroppyLogger.INSTANCE);

        assertEquals("croppy:station.skillet.sizzle",
                soundService.resolveSoundForPlayer(playerWithPack, sizzle).orElseThrow());
        assertEquals("minecraft:block.fire.extinguish",
                soundService.resolveSoundForPlayer(playerWithoutPack, sizzle).orElseThrow());
        assertEquals("minecraft:block.bubble_column.upwards_inside",
                soundService.resolveSoundForPlayer(playerWithPack, boil).orElseThrow());

        mode.set(SoundPlaybackMode.ALWAYS_CUSTOM);
        assertEquals("croppy:station.cooking_pot.boil",
                soundService.resolveSoundForPlayer(playerWithoutPack, boil).orElseThrow());

        mode.set(SoundPlaybackMode.ALWAYS_FALLBACK);
        assertEquals("minecraft:block.fire.extinguish",
                soundService.resolveSoundForPlayer(playerWithPack, sizzle).orElseThrow());
    }

    @Test
    void spatialBroadcastSendsCustomToPackViewerAndFallbackToNonPackViewer() {
        UUID withPackId = UUID.randomUUID();
        UUID withoutPackId = UUID.randomUUID();
        Key sizzleKey = Key.of("croppy", "station.skillet.sizzle");

        DefaultSoundRegistry registry = new DefaultSoundRegistry();
        registry.register(new SoundDefinition(
                sizzleKey, sizzleKey, Key.of("minecraft", "block.fire.extinguish"),
                SoundCategory.BLOCKS, 0.4f, 1.4f, 0.0f, true));

        ResourcePackService packService = stubPackService(Set.of(withPackId), Set.of(sizzleKey));
        PaperSoundService soundService = new PaperSoundService(
                registry, packService, () -> SoundPlaybackMode.AUTO, NoOpCroppyLogger.INSTANCE);

        List<Player> worldPlayers = new ArrayList<>();
        World world = stubWorld(worldPlayers);
        Location stationLoc = new Location(world, 10.5, 64.5, 10.5);

        List<PlayedCall> packCalls = new ArrayList<>();
        List<PlayedCall> vanillaCalls = new ArrayList<>();
        worldPlayers.add(stubPlayer(withPackId, "Alex", new Location(world, 12.0, 64.0, 10.0), packCalls));
        worldPlayers.add(stubPlayer(withoutPackId, "Steve", new Location(world, 9.0, 64.0, 10.0), vanillaCalls));

        soundService.playAt(stationLoc, sizzleKey);

        assertEquals(1, packCalls.size());
        assertEquals(new PlayedCall("croppy:station.skillet.sizzle", org.bukkit.SoundCategory.BLOCKS, 0.4f, 1.4f),
                packCalls.get(0));
        assertEquals(1, vanillaCalls.size());
        assertEquals(new PlayedCall("minecraft:block.fire.extinguish", org.bukkit.SoundCategory.BLOCKS, 0.4f, 1.4f),
                vanillaCalls.get(0));
    }

    @Test
    void playRawNormalizesLegacyEnumNamesAndPlaysUnregisteredCustomSounds() {
        DefaultSoundRegistry registry = new DefaultSoundRegistry();
        PaperSoundService soundService = new PaperSoundService(
                registry, null, () -> SoundPlaybackMode.AUTO, NoOpCroppyLogger.INSTANCE);

        World world = stubWorld(List.of());
        Location loc = new Location(world, 0.5, 64.5, 0.5);
        List<PlayedCall> calls = new ArrayList<>();
        Player player = stubPlayer(UUID.randomUUID(), "Alex", loc, calls);

        soundService.playRaw(player, "ENTITY_PLAYER_HURT_ON_FIRE", 0.9f, 1.1f);
        soundService.playRaw(player, "winery:barrel.creak", 0.8f, 1.0f);

        assertEquals(2, calls.size());
        assertEquals(new PlayedCall("minecraft:entity.player.hurt_on_fire", org.bukkit.SoundCategory.PLAYERS, 0.9f, 1.1f),
                calls.get(0));
        assertEquals(new PlayedCall("winery:barrel.creak", org.bukkit.SoundCategory.PLAYERS, 0.8f, 1.0f),
                calls.get(1));
    }

    @Test
    void playStationEventUsesStationOverrideBeforeCoreDefault() {
        DefaultSoundRegistry registry = new DefaultSoundRegistry();
        PaperSoundService soundService = new PaperSoundService(
                registry, null, () -> SoundPlaybackMode.AUTO, NoOpCroppyLogger.INSTANCE);

        StationDefinition def = new StationDefinition(
                Key.of("winery", "barrel"),
                "Barrel",
                "minecraft:barrel",
                StationInteractionType.PHYSICAL,
                4,
                1,
                StationDefinition.DEFAULT_MENU_KEY,
                false,
                List.of(),
                Map.of(),
                null,
                null,
                List.of(),
                List.of(),
                Map.of(StationSoundEvent.INSERT, Key.of("winery", "barrel.fill"))
        );
        DefaultStationInstance station = new DefaultStationInstance(
                def.key(), new BlockPosition("world", 0, 64, 0), def, 0.0f);

        assertEquals(Key.of("winery", "barrel.fill"),
                soundService.resolveStationEventKey(station, StationSoundEvent.INSERT));
        assertEquals(Key.of("croppy", "station.serve"),
                soundService.resolveStationEventKey(station, StationSoundEvent.SERVE));
    }
}
