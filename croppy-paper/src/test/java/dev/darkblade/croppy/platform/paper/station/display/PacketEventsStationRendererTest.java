package dev.darkblade.croppy.platform.paper.station.display;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.injector.ChannelInjector;
import com.github.retrooper.packetevents.manager.player.PlayerManager;
import com.github.retrooper.packetevents.manager.protocol.ProtocolManager;
import com.github.retrooper.packetevents.manager.server.ServerManager;
import com.github.retrooper.packetevents.netty.NettyManager;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.util.Quaternion4f;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.station.StationDefinition;
import dev.darkblade.croppy.api.station.StationInteractionType;
import dev.darkblade.croppy.api.station.visual.BillboardMode;
import dev.darkblade.croppy.api.station.visual.DisplayTransform;
import dev.darkblade.croppy.api.station.visual.TextDisplayTemplate;
import dev.darkblade.croppy.api.world.BlockPosition;
import dev.darkblade.croppy.core.station.DefaultStationInstance;
import dev.darkblade.croppy.platform.paper.display.DisplayMetadataLayout;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class PacketEventsStationRendererTest {

    private PacketEventsStationRenderer renderer;

    @BeforeAll
    static void initPacketEvents() {
        if (PacketEvents.getAPI() == null || PacketEvents.getAPI().getServerManager() == null) {
            ServerManager serverManager = (ServerManager) Proxy.newProxyInstance(
                    PacketEventsStationRendererTest.class.getClassLoader(),
                    new Class<?>[]{ServerManager.class},
                    (proxy, method, args) -> "getVersion".equals(method.getName())
                            ? com.github.retrooper.packetevents.manager.server.ServerVersion.V_1_21_4
                            : null
            );
            PacketEvents.setAPI(new PacketEventsAPI<Object>() {
                @Override public boolean isLoaded() { return true; }
                @Override public void init() {}
                @Override public boolean isInitialized() { return true; }
                @Override public boolean isTerminated() { return false; }
                @Override public Object getPlugin() { return null; }
                @Override public ServerManager getServerManager() { return serverManager; }
                @Override public ProtocolManager getProtocolManager() { return null; }
                @Override public PlayerManager getPlayerManager() { return null; }
                @Override public NettyManager getNettyManager() { return null; }
                @Override public ChannelInjector getInjector() { return null; }
            });
        }
    }

    @BeforeEach
    void setUp() {
        renderer = new PacketEventsStationRenderer(Logger.getLogger("test"));
    }

    @ParameterizedTest
    @ValueSource(floats = {0.0f, 45.0f, 90.0f, 135.0f, 180.0f, 225.0f, 270.0f, 315.0f})
    void testBillboardCenterIgnoresStationYaw(float stationYaw) {
        DisplayTransform transform = DisplayTransform.of(0.0, 1.35, 0.0, 1.0f, 1.0f, 1.0f);
        List<EntityData<?>> metadata = new ArrayList<>();

        renderer.applyTransformMetadata(metadata, transform, BillboardMode.CENTER, 0, stationYaw);

        DisplayMetadataLayout layout = DisplayMetadataLayout.V_1_21_4_TO_1_21_11;

        Quaternion4f rot = findData(metadata, layout.rotationLeft());
        assertNotNull(rot, "INDEX_ROTATION_LEFT must be present");
        assertEquals(0.0f, rot.getX(), 1e-5f);
        assertEquals(0.0f, rot.getY(), 1e-5f);
        assertEquals(0.0f, rot.getZ(), 1e-5f);
        assertEquals(1.0f, rot.getW(), 1e-5f);

        Vector3f translation = findData(metadata, layout.translation());
        assertNotNull(translation);
        assertEquals(0.0f, translation.getX(), 1e-5f);
        assertEquals(1.35f, translation.getY(), 1e-5f);
        assertEquals(0.0f, translation.getZ(), 1e-5f);

        Byte billboard = findData(metadata, layout.billboard());
        assertEquals((byte) 3, billboard); // CENTER
    }

    @ParameterizedTest
    @ValueSource(floats = {0.0f, 45.0f, 90.0f, 180.0f, 270.0f})
    void testBillboardVerticalIgnoresStationYaw(float stationYaw) {
        DisplayTransform transform = DisplayTransform.of(0.2, 1.5, -0.3, 1.0f, 1.0f, 1.0f);
        List<EntityData<?>> metadata = new ArrayList<>();

        renderer.applyTransformMetadata(metadata, transform, BillboardMode.VERTICAL, 0, stationYaw);

        DisplayMetadataLayout layout = DisplayMetadataLayout.V_1_21_4_TO_1_21_11;

        Quaternion4f rot = findData(metadata, layout.rotationLeft());
        assertNotNull(rot);
        assertEquals(0.0f, rot.getX(), 1e-5f);
        assertEquals(0.0f, rot.getY(), 1e-5f);
        assertEquals(0.0f, rot.getZ(), 1e-5f);
        assertEquals(1.0f, rot.getW(), 1e-5f);

        // Offsets should NOT be rotated by stationYaw in camera space
        Vector3f translation = findData(metadata, layout.translation());
        assertNotNull(translation);
        assertEquals(0.2f, translation.getX(), 1e-5f);
        assertEquals(1.5f, translation.getY(), 1e-5f);
        assertEquals(-0.3f, translation.getZ(), 1e-5f);

        Byte billboard = findData(metadata, layout.billboard());
        assertEquals((byte) 1, billboard); // VERTICAL
    }

    @Test
    void testBillboardFixedAppliesStationYaw() {
        DisplayTransform transform = DisplayTransform.of(1.0, 0.0, 0.0, 1.0f, 1.0f, 1.0f);
        List<EntityData<?>> metadata = new ArrayList<>();

        // 90 degrees yaw: in Minecraft yaw, yawRad = -90° = -PI/2
        // cos(-PI/2) = 0, sin(-PI/2) = -1
        // rotatedTx = tx * cos - tz * sin = 1 * 0 - 0 * (-1) = 0
        // rotatedTz = tx * sin + tz * cos = 1 * (-1) + 0 * 0 = -1
        renderer.applyTransformMetadata(metadata, transform, BillboardMode.FIXED, 0, 90.0f);

        DisplayMetadataLayout layout = DisplayMetadataLayout.V_1_21_4_TO_1_21_11;

        Quaternion4f rot = findData(metadata, layout.rotationLeft());
        assertNotNull(rot);
        assertNotEquals(0.0f, rot.getY(), 1e-3f);
        assertEquals(0.0f, rot.getX(), 1e-5f);
        assertEquals(0.0f, rot.getZ(), 1e-5f);

        Vector3f translation = findData(metadata, layout.translation());
        assertNotNull(translation);
        assertEquals(0.0f, translation.getX(), 1e-4f);
        assertEquals(-1.0f, translation.getZ(), 1e-4f);

        Byte billboard = findData(metadata, layout.billboard());
        assertEquals((byte) 0, billboard); // FIXED
    }

    @Test
    void testApplyBrightnessMetadataPacksBlockAndSkyLight() {
        int packed = PacketEventsStationRenderer.packBrightness(12, 15);
        assertEquals((12 << 4) | (15 << 20), packed);

        DisplayMetadataLayout layout = DisplayMetadataLayout.V_1_21_4_TO_1_21_11;

        List<EntityData<?>> metadata = new ArrayList<>();
        renderer.applyBrightnessMetadata(metadata, packed);
        Integer value = findData(metadata, layout.brightness());
        assertEquals(packed, value);

        List<EntityData<?>> unsetMetadata = new ArrayList<>();
        renderer.applyBrightnessMetadata(unsetMetadata, null);
        assertNull(findData(unsetMetadata, layout.brightness()));
    }

    @Test
    void testTextDisplayMetadataIncludesBrightnessOverrideAndFullTextOpacity() {
        List<PacketWrapper<?>> captured = new ArrayList<>();
        PacketEventsStationRenderer capturingRenderer = new PacketEventsStationRenderer(Logger.getLogger("test")) {
            @Override
            public void sendPacket(Player player, PacketWrapper<?> packet) {
                captured.add(packet);
            }
        };

        Player dummyPlayer = (Player) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> "isOnline".equals(method.getName()) ? true : null
        );

        StationDefinition def = new StationDefinition(
                Key.of("croppy", "aging_cask"),
                "Aging Cask",
                "minecraft:barrel",
                StationInteractionType.GUI,
                2, 2, true,
                List.of(), Map.of()
        );
        DefaultStationInstance station = new DefaultStationInstance(def.key(), new BlockPosition("world", 10, 64, 20), def);
        PacketStationDisplay display = new PacketStationDisplay(station);
        int expectedBrightness = PacketEventsStationRenderer.packBrightness(12, 15);
        display.setLastBrightnessOverride(expectedBrightness);

        TextDisplayTemplate template = new TextDisplayTemplate(
                true, "<yellow>{recipe_name}</yellow>",
                DisplayTransform.of(0.0, 1.35, 0.0, 1.0f, 1.0f, 1.0f),
                BillboardMode.VERTICAL,
                8, 220, 0, false, true
        );

        capturingRenderer.spawnTextDisplay(dummyPlayer, display, template, Component.text("Aging Cask"));

        assertEquals(2, captured.size());
        assertInstanceOf(WrapperPlayServerSpawnEntity.class, captured.get(0));
        assertInstanceOf(WrapperPlayServerEntityMetadata.class, captured.get(1));

        WrapperPlayServerEntityMetadata metaPacket = (WrapperPlayServerEntityMetadata) captured.get(1);
        DisplayMetadataLayout layout = DisplayMetadataLayout.V_1_21_4_TO_1_21_11;
        List<EntityData<?>> metadata = metaPacket.getEntityMetadata();

        assertEquals(Integer.valueOf(expectedBrightness), findData(metadata, layout.brightness()));
        assertEquals(Byte.valueOf((byte) -1), findData(metadata, layout.textOpacity()));
        assertEquals(Integer.valueOf(0), findData(metadata, layout.backgroundColor()));
        assertEquals(Byte.valueOf((byte) 0x01), findData(metadata, layout.textFlags()));
    }

    @Test
    void testSpawnInteractionAppliesVerticalOffsetAndBoxMetadata() {
        List<PacketWrapper<?>> captured = new ArrayList<>();
        PacketEventsStationRenderer capturingRenderer = new PacketEventsStationRenderer(Logger.getLogger("test")) {
            @Override
            public void sendPacket(Player player, PacketWrapper<?> packet) {
                captured.add(packet);
            }
        };

        Player dummyPlayer = (Player) Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> "isOnline".equals(method.getName()) ? true : null
        );

        StationDefinition def = new StationDefinition(
                Key.of("croppy", "skillet"),
                "Skillet",
                "minecraft:barrier",
                StationInteractionType.PHYSICAL,
                1, 1, true,
                List.of(), Map.of()
        );
        DefaultStationInstance station = new DefaultStationInstance(def.key(), new BlockPosition("world", 10, 64, 20), def);
        PacketStationDisplay display = new PacketStationDisplay(station);
        dev.darkblade.croppy.api.station.visual.StationInteractionBox box =
                new dev.darkblade.croppy.api.station.visual.StationInteractionBox(1.0625f, 1.0625f);

        capturingRenderer.spawnInteraction(dummyPlayer, display, box, -PacketEventsStationRenderer.BARRIER_CLEARANCE_MARGIN);

        assertEquals(2, captured.size());
        WrapperPlayServerSpawnEntity spawnPacket = assertInstanceOf(WrapperPlayServerSpawnEntity.class, captured.get(0));
        assertEquals(10.5, spawnPacket.getPosition().getX(), 1e-6);
        assertEquals(64.0 - 0.03125, spawnPacket.getPosition().getY(), 1e-6);
        assertEquals(20.5, spawnPacket.getPosition().getZ(), 1e-6);

        WrapperPlayServerEntityMetadata metaPacket = assertInstanceOf(WrapperPlayServerEntityMetadata.class, captured.get(1));
        DisplayMetadataLayout layout = DisplayMetadataLayout.V_1_21_4_TO_1_21_11;
        List<EntityData<?>> metadata = metaPacket.getEntityMetadata();
        assertEquals(1.0625f, findData(metadata, layout.interactionWidth()), 1e-5f);
        assertEquals(1.0625f, findData(metadata, layout.interactionHeight()), 1e-5f);
        assertEquals(Boolean.TRUE, findData(metadata, layout.interactionResponse()));

        // Default 3-arg overload must anchor at pos.y() with yOffset = 0.0
        captured.clear();
        capturingRenderer.spawnInteraction(dummyPlayer, display, new dev.darkblade.croppy.api.station.visual.StationInteractionBox(0.8f, 0.5f));
        WrapperPlayServerSpawnEntity defaultSpawn = assertInstanceOf(WrapperPlayServerSpawnEntity.class, captured.get(0));
        assertEquals(64.0, defaultSpawn.getPosition().getY(), 1e-6);
    }

    @SuppressWarnings("unchecked")
    private <T> T findData(List<EntityData<?>> metadata, int index) {
        return (T) metadata.stream()
                .filter(d -> d.getIndex() == index)
                .findFirst()
                .map(EntityData::getValue)
                .orElse(null);
    }
}
