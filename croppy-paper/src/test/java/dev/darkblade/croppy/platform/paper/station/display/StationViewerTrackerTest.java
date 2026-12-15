package dev.darkblade.croppy.platform.paper.station.display;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.station.StationDefinition;
import dev.darkblade.croppy.api.station.StationInteractionType;
import dev.darkblade.croppy.api.world.BlockPosition;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import dev.darkblade.croppy.core.station.DefaultStationInstance;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

class StationViewerTrackerTest {

    static class TestRenderer extends PacketEventsStationRenderer {
        int destroyCallCount = 0;
        int[] lastDestroyedIds;
        int spawnTextCallCount = 0;
        int updateTextCallCount = 0;
        Component lastSpawnedText;
        Component lastUpdatedText;
        dev.darkblade.croppy.api.station.visual.DisplayTransform lastSpawnTextTransform;
        dev.darkblade.croppy.api.station.visual.DisplayTransform lastUpdateTextTransform;
        int spawnBaseCallCount = 0;
        dev.darkblade.croppy.api.station.visual.DisplayTransform lastSpawnBaseTransform;
        int updateBaseCallCount = 0;
        dev.darkblade.croppy.api.station.visual.DisplayTransform lastUpdateBaseTransform;
        int spawnInteractionCallCount = 0;
        dev.darkblade.croppy.api.station.visual.StationInteractionBox lastSpawnInteractionBox;
        double lastSpawnInteractionYOffset = Double.NaN;
        int updateInteractionCallCount = 0;
        float lastUpdateInteractionWidth = 0.0f;
        float lastUpdateInteractionHeight = 0.0f;
        int spawnSlotCallCount = 0;
        int updateSlotCallCount = 0;
        int lastSlotIndex = -1;

        public TestRenderer() {
            super(Logger.getLogger("test"));
        }

        @Override
        public void spawnBaseModel(Player player, PacketStationDisplay display, dev.darkblade.croppy.api.station.visual.DisplayLayerConfig config, org.bukkit.inventory.ItemStack item, org.bukkit.block.data.BlockData blockData, dev.darkblade.croppy.api.station.visual.DisplayTransform transformOverride) {
            spawnBaseCallCount++;
            lastSpawnBaseTransform = transformOverride;
        }

        @Override
        public void updateBaseModelMetadata(Player player, PacketStationDisplay display, dev.darkblade.croppy.api.station.visual.DisplayLayerConfig config, org.bukkit.inventory.ItemStack item, dev.darkblade.croppy.api.station.visual.DisplayTransform transformOverride) {
            updateBaseCallCount++;
            lastUpdateBaseTransform = transformOverride;
        }

        @Override
        public void spawnInteraction(Player player, PacketStationDisplay display, dev.darkblade.croppy.api.station.visual.StationInteractionBox box) {
            spawnInteraction(player, display, box, 0.0);
        }

        @Override
        public void spawnInteraction(Player player, PacketStationDisplay display, dev.darkblade.croppy.api.station.visual.StationInteractionBox box, double yOffset) {
            spawnInteractionCallCount++;
            lastSpawnInteractionBox = box;
            lastSpawnInteractionYOffset = yOffset;
        }

        @Override
        public void updateInteractionHitboxMetadata(Player player, PacketStationDisplay display, float width, float height) {
            updateInteractionCallCount++;
            lastUpdateInteractionWidth = width;
            lastUpdateInteractionHeight = height;
        }

        @Override
        public void destroyEntities(Player player, int... entityIds) {
            destroyCallCount++;
            lastDestroyedIds = entityIds;
        }

        @Override
        public void spawnTextDisplay(Player player, PacketStationDisplay display, dev.darkblade.croppy.api.station.visual.TextDisplayTemplate template, Component text) {
            spawnTextDisplay(player, display, template, text, null);
        }

        @Override
        public void spawnTextDisplay(Player player, PacketStationDisplay display, dev.darkblade.croppy.api.station.visual.TextDisplayTemplate template, Component text, dev.darkblade.croppy.api.station.visual.DisplayTransform transformOverride) {
            spawnTextCallCount++;
            lastSpawnedText = text;
            lastSpawnTextTransform = transformOverride;
        }

        @Override
        public void updateTextDisplayMetadata(Player player, PacketStationDisplay display, dev.darkblade.croppy.api.station.visual.TextDisplayTemplate template, Component text) {
            updateTextDisplayMetadata(player, display, template, text, null);
        }

        @Override
        public void updateTextDisplayMetadata(Player player, PacketStationDisplay display, dev.darkblade.croppy.api.station.visual.TextDisplayTemplate template, Component text, dev.darkblade.croppy.api.station.visual.DisplayTransform transformOverride) {
            updateTextCallCount++;
            lastUpdatedText = text;
            lastUpdateTextTransform = transformOverride;
        }

        @Override
        public void spawnSlotItem(Player player, PacketStationDisplay display, int slotIndex, dev.darkblade.croppy.api.station.visual.DisplayTransform slotTransform, org.bukkit.inventory.ItemStack item, int interpolation) {
            spawnSlotCallCount++;
            lastSlotIndex = slotIndex;
        }

        @Override
        public void updateSlotItemMetadata(Player player, PacketStationDisplay display, int slotIndex, dev.darkblade.croppy.api.station.visual.DisplayTransform slotTransform, org.bukkit.inventory.ItemStack item, int interpolation) {
            updateSlotCallCount++;
            lastSlotIndex = slotIndex;
        }
    }

    private TestRenderer testRenderer;
    private ItemFactory itemFactory;
    private StationViewerTracker tracker;
    private DefaultStationInstance station;

    @BeforeEach
    void setUp() {
        VirtualEntityIdGenerator.reset();
        testRenderer = new TestRenderer();
        itemFactory = new ItemFactory(null, new DefaultItemRegistry());
        // tracker with null server (so it safely ignores player lookups in offline test)
        tracker = new StationViewerTracker(
                createMockOrNullServer(),
                testRenderer,
                itemFactory,
                Logger.getLogger("test")
        );

        StationDefinition def = new StationDefinition(
                Key.of("croppy", "cooking_pot"),
                "Cooking Pot",
                "cauldron",
                StationInteractionType.HYBRID,
                6,
                2,
                true,
                List.of(),
                Map.of()
        );
        station = new DefaultStationInstance(def.key(), new BlockPosition("world", 10, 64, 20), def);
    }

    private org.bukkit.Server createMockOrNullServer() {
        // Return a proxy or null-safe instance
        return (org.bukkit.Server) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.Server.class},
                (proxy, method, args) -> null
        );
    }

    @Test
    void testGetOrCreateDisplay() {
        PacketStationDisplay display1 = tracker.getOrCreateDisplay(station);
        assertNotNull(display1);
        PacketStationDisplay display2 = tracker.getOrCreateDisplay(station);
        assertSame(display1, display2);
        assertEquals(1, tracker.getActiveDisplays().size());
    }

    @Test
    void testDestroyStationCleansUpTracking() {
        PacketStationDisplay display = tracker.getOrCreateDisplay(station);
        UUID playerId = UUID.randomUUID();
        display.addViewer(VisualTier.BASE_MODEL, playerId);

        tracker.destroyStation(station.getPosition());

        assertTrue(tracker.getActiveDisplays().isEmpty());
        assertTrue(display.getAllViewers().isEmpty());
    }

    @Test
    void testOnChunkUnloadDestroysStationsInChunk() {
        tracker.getOrCreateDisplay(station); // chunk: 10 >> 4 = 0, 20 >> 4 = 1
        assertEquals(1, tracker.getActiveDisplays().size());

        tracker.onChunkUnload("other_world", 0, 1);
        assertEquals(1, tracker.getActiveDisplays().size(), "Other world should not affect this station");

        tracker.onChunkUnload("world", 5, 5);
        assertEquals(1, tracker.getActiveDisplays().size(), "Other chunk coords should not affect this station");

        tracker.onChunkUnload("world", 0, 1);
        assertEquals(0, tracker.getActiveDisplays().size(), "Matching chunk should destroy the station display");
    }

    @Test
    void testGetDisplayByInteractionId() {
        PacketStationDisplay display = tracker.getOrCreateDisplay(station);
        int interactionId = display.getInteractionId();

        assertTrue(tracker.getDisplayByInteractionId(interactionId).isPresent());
        assertSame(display, tracker.getDisplayByInteractionId(interactionId).get());
        assertTrue(tracker.getDisplayByInteractionId(99999).isEmpty());
    }

    @Test
    void testOnPlayerQuitRemovesPlayerFromTracking() {
        PacketStationDisplay display = tracker.getOrCreateDisplay(station);
        UUID playerId = UUID.randomUUID();
        display.addViewer(VisualTier.BASE_MODEL, playerId);
        display.addViewer(VisualTier.TEXT_DISPLAY, playerId);

        Player dummyPlayer = (Player) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if ("getUniqueId".equals(method.getName())) return playerId;
                    return null;
                }
        );

        tracker.onPlayerQuit(dummyPlayer);

        assertFalse(display.isViewing(VisualTier.BASE_MODEL, playerId));
        assertFalse(display.isViewing(VisualTier.TEXT_DISPLAY, playerId));
    }

    @Test
    void testStateAwareHologramRenderingAndPacketSuppression() {
        dev.darkblade.croppy.core.station.component.DefaultDisplayComponent display =
                new dev.darkblade.croppy.core.station.component.DefaultDisplayComponent();
        station.setComponent(dev.darkblade.croppy.api.station.component.DisplayComponent.class, display);

        UUID playerId = UUID.randomUUID();
        Player dummyPlayer = (Player) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if ("getUniqueId".equals(method.getName())) return playerId;
                    if ("getLocation".equals(method.getName())) return new org.bukkit.Location(null, 10.5, 64.0, 20.5);
                    return null;
                }
        );

        org.bukkit.World dummyWorld = (org.bukkit.World) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.World.class},
                (proxy, method, args) -> {
                    if ("getPlayers".equals(method.getName())) return List.of(dummyPlayer);
                    if ("getName".equals(method.getName())) return "world";
                    return null;
                }
        );

        // 1. First sync while IDLE -> spawns text display with station name
        tracker.syncStation(station, dummyWorld, null);
        assertEquals(1, testRenderer.spawnTextCallCount);
        String text1 = PlainTextComponentSerializer.plainText().serialize(testRenderer.lastSpawnedText);
        assertTrue(text1.contains("Cooking Pot"));

        // 2. Second sync unchanged -> text suppression prevents update packet
        display.setDirty(false);
        tracker.syncStation(station, dummyWorld, null);
        assertEquals(0, testRenderer.updateTextCallCount, "Redundant packet should be suppressed when text unchanged");

        // 3. Process starts RUNNING with phase status text -> delegates to phase template
        display.setStatusText("<gray>Simmering: 50%</gray>");
        display.setDirty(true);
        dev.darkblade.croppy.core.process.DefaultProcessInstance process =
                new dev.darkblade.croppy.core.process.DefaultProcessInstance(Key.of("croppy", "soup_process"));
        process.setState(dev.darkblade.croppy.api.process.ProcessState.RUNNING);

        tracker.syncStation(station, dummyWorld, process);
        assertEquals(1, testRenderer.updateTextCallCount);
        String text2 = PlainTextComponentSerializer.plainText().serialize(testRenderer.lastUpdatedText);
        assertTrue(text2.contains("Simmering: 50%"), "Active process must delegate to phase status text");

        // 4. Same text ticked again with dirty=false -> packet suppressed
        display.setDirty(false);
        tracker.syncStation(station, dummyWorld, process);
        assertEquals(1, testRenderer.updateTextCallCount, "Should not resend packet when text component matches cached");
    }

    @Test
    void testHideWhenIdleDynamicCulling() {
        dev.darkblade.croppy.core.station.component.DefaultDisplayComponent display =
                new dev.darkblade.croppy.core.station.component.DefaultDisplayComponent();
        station.setComponent(dev.darkblade.croppy.api.station.component.DisplayComponent.class, display);

        dev.darkblade.croppy.core.station.component.DefaultThermalComponent thermal =
                new dev.darkblade.croppy.core.station.component.DefaultThermalComponent(20.0, 20.0, false);
        station.setComponent(dev.darkblade.croppy.api.station.component.ThermalComponent.class, thermal);

        // Create station with hide_when_idle = true
        StationDefinition defWithHide = new StationDefinition(
                Key.of("croppy", "cooking_pot"),
                "Cooking Pot",
                "cauldron",
                StationInteractionType.HYBRID,
                6, 2, null, true,
                List.of(), Map.of(),
                new dev.darkblade.croppy.api.station.visual.StationVisualDefinition(
                        null, null,
                        new dev.darkblade.croppy.api.station.visual.TextDisplayTemplate(
                                true, "<yellow>{recipe_name}</yellow>",
                                dev.darkblade.croppy.api.station.visual.DisplayTransform.DEFAULT,
                                dev.darkblade.croppy.api.station.visual.BillboardMode.CENTER,
                                8, 200, 0, false, true, true
                        )
                )
        );
        DefaultStationInstance idleStation = new DefaultStationInstance(defWithHide.key(), new BlockPosition("world", 10, 64, 20), defWithHide);
        idleStation.setComponent(dev.darkblade.croppy.api.station.component.DisplayComponent.class, display);
        idleStation.setComponent(dev.darkblade.croppy.api.station.component.ThermalComponent.class, thermal);

        UUID playerId = UUID.randomUUID();
        Player dummyPlayer = (Player) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if ("getUniqueId".equals(method.getName())) return playerId;
                    if ("getLocation".equals(method.getName())) return new org.bukkit.Location(null, 10.5, 64.0, 20.5);
                    return null;
                }
        );

        org.bukkit.World dummyWorld = (org.bukkit.World) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.World.class},
                (proxy, method, args) -> {
                    if ("getPlayers".equals(method.getName())) return List.of(dummyPlayer);
                    if ("getName".equals(method.getName())) return "world";
                    return null;
                }
        );

        // 1. Cold (20°C), empty, idle station -> text display NOT spawned
        tracker.syncStation(idleStation, dummyWorld, null);
        assertEquals(0, testRenderer.spawnTextCallCount, "Text display must not spawn when cold & idle with hide_when_idle=true");

        // 2. Station heats up to 80°C -> text display spawns
        thermal.setTemperature(80.0);
        display.setDirty(true);
        tracker.syncStation(idleStation, dummyWorld, null);
        assertEquals(1, testRenderer.spawnTextCallCount, "Text display must spawn when heated above ambient");

        // 3. Station cools back down to 20°C -> text display destroyed
        thermal.setTemperature(20.0);
        display.setDirty(true);
        tracker.syncStation(idleStation, dummyWorld, null);
        assertTrue(testRenderer.destroyCallCount > 0, "Text display must be destroyed when station cools to idle");
    }

    @Test
    void testStationStateDynamicModelTransformAndHitboxSwitching() {
        // Base config: transform (tx=0, ty=0.5, tz=0, sx=1, sy=1, sz=1), hitbox (0.8 x 0.8)
        dev.darkblade.croppy.api.station.visual.DisplayTransform baseTransform =
                dev.darkblade.croppy.api.station.visual.DisplayTransform.of(0.0, 0.5, 0.0, 1.0f, 1.0f, 1.0f);
        dev.darkblade.croppy.api.station.visual.StationInteractionBox baseHitbox =
                new dev.darkblade.croppy.api.station.visual.StationInteractionBox(0.8f, 0.8f);

        dev.darkblade.croppy.api.station.visual.DisplayLayerConfig baseConfig =
                new dev.darkblade.croppy.api.station.visual.DisplayLayerConfig(
                        true, "ITEM", Key.of("croppy", "cooking_pot"), null,
                        baseTransform, dev.darkblade.croppy.api.station.visual.BillboardMode.FIXED, 32, 0
                );

        // State "boiling": scale [1.5, 1.5, 1.5] and hitbox [1.2, 1.4]
        dev.darkblade.croppy.api.station.visual.DisplayTransform boilingTransform =
                baseTransform.withScale(1.5f, 1.5f, 1.5f);
        dev.darkblade.croppy.api.station.visual.StationInteractionBox boilingHitbox =
                new dev.darkblade.croppy.api.station.visual.StationInteractionBox(1.2f, 1.4f);

        dev.darkblade.croppy.api.station.StationStateDefinition boilingState =
                new dev.darkblade.croppy.api.station.StationStateDefinition(
                        "boiling", 20, "temperature > 100",
                        new dev.darkblade.croppy.api.station.visual.StationModelOverride(Key.of("croppy", "station/cooking_pot/boiling"), boilingTransform),
                        boilingHitbox
                );

        StationDefinition stateDef = new StationDefinition(
                Key.of("croppy", "cooking_pot"),
                "Cooking Pot",
                "cauldron",
                StationInteractionType.HYBRID,
                6, 2, null, true,
                List.of(), Map.of(),
                new dev.darkblade.croppy.api.station.visual.StationVisualDefinition(
                        baseConfig, null, null, false, baseHitbox
                ),
                dev.darkblade.croppy.api.species.RotationMode.CARDINAL_4,
                List.of(boilingState)
        );

        DefaultStationInstance potInstance = new DefaultStationInstance(stateDef.key(), new BlockPosition("world", 10, 64, 20), stateDef);
        dev.darkblade.croppy.core.station.component.DefaultDisplayComponent display =
                new dev.darkblade.croppy.core.station.component.DefaultDisplayComponent();
        potInstance.setComponent(dev.darkblade.croppy.api.station.component.DisplayComponent.class, display);

        dev.darkblade.croppy.core.station.component.DefaultThermalComponent thermal =
                new dev.darkblade.croppy.core.station.component.DefaultThermalComponent(20.0, 20.0, false);
        potInstance.setComponent(dev.darkblade.croppy.api.station.component.ThermalComponent.class, thermal);

        UUID playerId = UUID.randomUUID();
        Player dummyPlayer = (Player) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if ("getUniqueId".equals(method.getName())) return playerId;
                    if ("getLocation".equals(method.getName())) return new org.bukkit.Location(null, 10.5, 64.0, 20.5);
                    return null;
                }
        );

        org.bukkit.World dummyWorld = (org.bukkit.World) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.World.class},
                (proxy, method, args) -> {
                    if ("getPlayers".equals(method.getName())) return List.of(dummyPlayer);
                    if ("getName".equals(method.getName())) return "world";
                    return null;
                }
        );

        // 1. Initial sync at 20°C: not boiling -> spawns with base transform and base hitbox
        tracker.syncStation(potInstance, dummyWorld, null);
        assertEquals(1, testRenderer.spawnBaseCallCount);
        assertEquals(baseTransform, testRenderer.lastSpawnBaseTransform);
        assertEquals(1, testRenderer.spawnInteractionCallCount);
        assertEquals(baseHitbox, testRenderer.lastSpawnInteractionBox);
        assertEquals("default", potInstance.getActiveStateId());

        // 2. Heat station to 120°C: transitions to "boiling" state
        thermal.setTemperature(120.0);
        tracker.syncStation(potInstance, dummyWorld, null);

        assertEquals("boiling", potInstance.getActiveStateId());
        // Verify base model transform was updated via PacketEvents metadata
        assertEquals(1, testRenderer.updateBaseCallCount);
        assertNotNull(testRenderer.lastUpdateBaseTransform);
        assertEquals(1.5f, testRenderer.lastUpdateBaseTransform.scaleX(), 0.001f);
        assertEquals(1.5f, testRenderer.lastUpdateBaseTransform.scaleY(), 0.001f);
        assertEquals(0.5, testRenderer.lastUpdateBaseTransform.translationY(), 0.001);

        // Verify interaction entity bounding box was updated via PacketEvents metadata
        assertEquals(1, testRenderer.updateInteractionCallCount);
        assertEquals(1.2f, testRenderer.lastUpdateInteractionWidth, 0.001f);
        assertEquals(1.4f, testRenderer.lastUpdateInteractionHeight, 0.001f);

        // 3. Cool station back down to 20°C: transitions back to fallback default state
        thermal.setTemperature(20.0);
        tracker.syncStation(potInstance, dummyWorld, null);

        assertEquals("default", potInstance.getActiveStateId());
        // Verify base model transform restored to baseConfig.transform()
        assertEquals(2, testRenderer.updateBaseCallCount);
        assertEquals(baseTransform, testRenderer.lastUpdateBaseTransform);

        // Verify interaction hitbox restored to baseHitbox dimensions (0.8 x 0.8)
        assertEquals(2, testRenderer.updateInteractionCallCount);
        assertEquals(0.8f, testRenderer.lastUpdateInteractionWidth, 0.001f);
        assertEquals(0.8f, testRenderer.lastUpdateInteractionHeight, 0.001f);
    }

    @Test
    void testFlattenTextUtility() {
        String multiLine = "Line 1\nLine 2\nLine 3";
        String flat = StationViewerTracker.flattenText(multiLine, " • ");
        assertEquals("Line 1 • Line 2 • Line 3", flat);

        assertEquals("", StationViewerTracker.flattenText(null, " • "));
        assertEquals("Single", StationViewerTracker.flattenText("Single", " • "));
    }

    @Test
    void testAdaptiveHeadroomLayoutRules() {
        dev.darkblade.croppy.core.rule.DefaultRuleRegistry registry = new dev.darkblade.croppy.core.rule.DefaultRuleRegistry();
        dev.darkblade.croppy.core.rule.RuleEngine ruleEngine = new dev.darkblade.croppy.core.rule.RuleEngine(registry);

        registry.register(new dev.darkblade.croppy.api.rule.RuleDefinition(
                Key.of("croppy", "tight_headroom"),
                "Tight Headroom",
                dev.darkblade.croppy.api.rule.RuleTrigger.DISPLAY_LAYOUT,
                dev.darkblade.croppy.api.rule.RuleSeverity.INFO,
                50,
                dev.darkblade.croppy.api.rule.StationScope.all(),
                List.of("display.headroom < 0.85"),
                List.of(
                        dev.darkblade.croppy.api.rule.RuleAction.of("TEXT_DISPLAY_FIT"),
                        dev.darkblade.croppy.api.rule.RuleAction.of("TEXT_DISPLAY_SCALE", Map.of("scale", 0.75f, "format", "<yellow>{recipe_name}</yellow>"))
                )
        ));

        StationViewerTracker customTracker = new StationViewerTracker(
                createMockOrNullServer(),
                testRenderer,
                itemFactory,
                Logger.getLogger("test"),
                null,
                ruleEngine
        );

        dev.darkblade.croppy.api.station.visual.TextDisplayTemplate textDef = new dev.darkblade.croppy.api.station.visual.TextDisplayTemplate(
                true,
                "<green>{recipe_name}</green>",
                dev.darkblade.croppy.api.station.visual.DisplayTransform.of(0.0, 1.35, 0.0, 1.0f, 1.0f, 1.0f),
                dev.darkblade.croppy.api.station.visual.BillboardMode.CENTER,
                8,
                200,
                0,
                false,
                true
        );
        dev.darkblade.croppy.api.station.visual.StationVisualDefinition visual = new dev.darkblade.croppy.api.station.visual.StationVisualDefinition(
                null, null, textDef, false, null
        );

        StationDefinition def = new StationDefinition(
                Key.of("croppy", "cooking_pot"),
                "Cooking Pot",
                "barrier",
                StationInteractionType.HYBRID,
                6, 2, null, true, List.of(), Map.of(), visual
        );
        DefaultStationInstance pot = new DefaultStationInstance(def.key(), new BlockPosition("world", 10, 64, 20), def);
        pot.setComponent(dev.darkblade.croppy.api.station.component.DisplayComponent.class, new dev.darkblade.croppy.core.station.component.DefaultDisplayComponent());

        PacketStationDisplay disp = customTracker.getOrCreateDisplay(pot);
        // Simulate ceiling at Y+1 giving headroom = 0.45
        disp.setCachedHeadroom(0.45);

        Player dummyPlayer = (Player) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if ("getUniqueId".equals(method.getName())) return UUID.randomUUID();
                    if ("getLocation".equals(method.getName())) return new org.bukkit.Location(null, 10.5, 64.0, 20.5);
                    if ("isOnline".equals(method.getName())) return true;
                    return null;
                }
        );

        org.bukkit.World dummyWorld = (org.bukkit.World) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.World.class},
                (proxy, method, args) -> {
                    if ("getPlayers".equals(method.getName())) return List.of(dummyPlayer);
                    if ("getName".equals(method.getName())) return "world";
                    return null;
                }
        );

        customTracker.syncStation(pot, dummyWorld, null);

        assertEquals(1, testRenderer.spawnTextCallCount);
        assertNotNull(testRenderer.lastSpawnTextTransform);
        // Headroom 0.45 -> targetY = 0.55 + (0.45 / 2.0) = 0.775
        assertEquals(0.775, testRenderer.lastSpawnTextTransform.translationY(), 0.001);
        // Scale reduced to 0.75
        assertEquals(0.75f, testRenderer.lastSpawnTextTransform.scaleX(), 0.001f);
    }

    @Test
    void testCalculateHeadroomAndInvalidation() {
        org.bukkit.util.VoxelShape shape = (org.bukkit.util.VoxelShape) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.util.VoxelShape.class},
                (proxy, method, args) -> {
                    if ("getBoundingBoxes".equals(method.getName())) {
                        return List.of(new org.bukkit.util.BoundingBox(0.0, 0.2, 0.0, 1.0, 1.0, 1.0));
                    }
                    return null;
                }
        );

        org.bukkit.block.Block blockY1 = (org.bukkit.block.Block) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.block.Block.class},
                (proxy, method, args) -> {
                    if ("getCollisionShape".equals(method.getName())) return shape;
                    return null;
                }
        );

        org.bukkit.World testWorld = (org.bukkit.World) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.World.class},
                (proxy, method, args) -> {
                    if ("getBlockAt".equals(method.getName())) {
                        int y = (int) args[1];
                        if (y == 65) return blockY1;
                    }
                    return null;
                }
        );

        double headroom = tracker.calculateHeadroom(station, testWorld);
        assertEquals(0.65, headroom, 0.001);

        PacketStationDisplay display = tracker.getOrCreateDisplay(station);
        display.setCachedHeadroom(0.65);
        assertEquals(0.65, display.getCachedHeadroom());

        tracker.invalidateHeadroom(station.getPosition());
        assertNull(display.getCachedHeadroom());
    }

    @Test
    void testComputeAmbientBrightnessSamplesNonOccludingNeighborsAndUpdatesOnChange() {
        dev.darkblade.croppy.core.station.component.DefaultDisplayComponent displayComp =
                new dev.darkblade.croppy.core.station.component.DefaultDisplayComponent();
        station.setComponent(dev.darkblade.croppy.api.station.component.DisplayComponent.class, displayComp);

        dev.darkblade.croppy.api.station.visual.DisplayLayerConfig baseConfig =
                new dev.darkblade.croppy.api.station.visual.DisplayLayerConfig(
                        true, "ITEM", Key.of("croppy", "stove"), null,
                        dev.darkblade.croppy.api.station.visual.DisplayTransform.DEFAULT,
                        dev.darkblade.croppy.api.station.visual.BillboardMode.FIXED, 48, 0
                );
        StationDefinition stoveDef = new StationDefinition(
                Key.of("croppy", "stove"),
                "Stove",
                "minecraft:barrier",
                StationInteractionType.HYBRID,
                1, 0, null, true,
                List.of(), Map.of(),
                new dev.darkblade.croppy.api.station.visual.StationVisualDefinition(baseConfig, null, null, true, null)
        );
        DefaultStationInstance stove = new DefaultStationInstance(stoveDef.key(), new BlockPosition("world", 10, 64, 20), stoveDef);
        stove.setComponent(dev.darkblade.croppy.api.station.component.DisplayComponent.class, displayComp);

        final byte[] airBlockLight = {12};
        final byte[] airSkyLight = {8};

        org.bukkit.block.Block occludingCenter = (org.bukkit.block.Block) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.block.Block.class},
                (proxy, method, args) -> {
                    if ("getType".equals(method.getName())) return org.bukkit.Material.BLAST_FURNACE;
                    if ("getLightFromBlocks".equals(method.getName())) return (byte) 0;
                    if ("getLightFromSky".equals(method.getName())) return (byte) 0;
                    if ("getBlockData".equals(method.getName())) return null;
                    return null;
                }
        );

        org.bukkit.block.Block openAirAbove = (org.bukkit.block.Block) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.block.Block.class},
                (proxy, method, args) -> {
                    if ("getType".equals(method.getName())) return org.bukkit.Material.AIR;
                    if ("getLightFromBlocks".equals(method.getName())) return airBlockLight[0];
                    if ("getLightFromSky".equals(method.getName())) return airSkyLight[0];
                    return null;
                }
        );

        UUID playerId = UUID.randomUUID();
        Player dummyPlayer = (Player) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if ("getUniqueId".equals(method.getName())) return playerId;
                    if ("getLocation".equals(method.getName())) return new org.bukkit.Location(null, 10.5, 64.0, 20.5);
                    return null;
                }
        );

        org.bukkit.World testWorld = (org.bukkit.World) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.World.class},
                (proxy, method, args) -> {
                    if ("getPlayers".equals(method.getName())) return List.of(dummyPlayer);
                    if ("getName".equals(method.getName())) return "world";
                    if ("getBlockAt".equals(method.getName())) {
                        int x = (int) args[0];
                        int y = (int) args[1];
                        int z = (int) args[2];
                        if (x == 10 && y == 64 && z == 20) return occludingCenter;
                        if (x == 10 && y == 65 && z == 20) return openAirAbove;
                    }
                    return null;
                }
        );

        // 1. Initial sync spawns base model with ambient brightness from openAirAbove (12, 8)
        tracker.syncStation(stove, testWorld, null);
        PacketStationDisplay display = tracker.getDisplay(stove.getPosition()).orElseThrow();
        assertEquals(PacketEventsStationRenderer.packBrightness(12, 8), display.getLastBrightnessOverride());
        assertEquals(1, testRenderer.spawnBaseCallCount);
        assertEquals(0, testRenderer.updateBaseCallCount);

        // 2. Same ambient light -> no redundant base model metadata update
        tracker.syncStation(stove, testWorld, null);
        assertEquals(0, testRenderer.updateBaseCallCount);

        // 3. Ambient block light changes -> triggers metadata update with new packed brightness
        airBlockLight[0] = 4;
        tracker.syncStation(stove, testWorld, null);
        assertEquals(PacketEventsStationRenderer.packBrightness(4, 8), display.getLastBrightnessOverride());
        assertEquals(1, testRenderer.updateBaseCallCount);

        // 4. Burning heat source ensures minimum block light of 13
        dev.darkblade.croppy.core.station.component.DefaultHeatSourceComponent heat =
                new dev.darkblade.croppy.core.station.component.DefaultHeatSourceComponent();
        heat.setActive(true);
        heat.startBurn(100);
        stove.setComponent(dev.darkblade.croppy.api.station.component.HeatSourceComponent.class, heat);
        tracker.syncStation(stove, testWorld, null);
        assertEquals(PacketEventsStationRenderer.packBrightness(13, 8), display.getLastBrightnessOverride());
        assertEquals(2, testRenderer.updateBaseCallCount);
    }

    @Test
    void testTextDisplayReceivesAmbientBrightnessAndUpdatesOnLightChange() {
        dev.darkblade.croppy.core.station.component.DefaultDisplayComponent displayComp =
                new dev.darkblade.croppy.core.station.component.DefaultDisplayComponent();

        dev.darkblade.croppy.api.station.visual.TextDisplayTemplate textDef =
                new dev.darkblade.croppy.api.station.visual.TextDisplayTemplate(
                        true,
                        "<yellow>Aging Cask</yellow>",
                        dev.darkblade.croppy.api.station.visual.DisplayTransform.of(0.0, 1.35, 0.0, 1.0f, 1.0f, 1.0f),
                        dev.darkblade.croppy.api.station.visual.BillboardMode.VERTICAL,
                        8, 220, 0, false, true
                );
        StationDefinition barrelDef = new StationDefinition(
                Key.of("croppy", "aging_cask"),
                "Aging Cask",
                "minecraft:barrel",
                StationInteractionType.GUI,
                2, 2, null, true,
                List.of(), Map.of(),
                new dev.darkblade.croppy.api.station.visual.StationVisualDefinition(null, null, textDef, true, null)
        );
        DefaultStationInstance barrel = new DefaultStationInstance(barrelDef.key(), new BlockPosition("world", 10, 64, 20), barrelDef);
        barrel.setComponent(dev.darkblade.croppy.api.station.component.DisplayComponent.class, displayComp);

        final byte[] airBlockLight = {14};
        final byte[] airSkyLight = {15};

        org.bukkit.block.Block occludingCenter = (org.bukkit.block.Block) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.block.Block.class},
                (proxy, method, args) -> {
                    if ("getType".equals(method.getName())) return org.bukkit.Material.BARREL;
                    if ("getLightFromBlocks".equals(method.getName())) return (byte) 0;
                    if ("getLightFromSky".equals(method.getName())) return (byte) 0;
                    return null;
                }
        );

        org.bukkit.block.Block openAirAbove = (org.bukkit.block.Block) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.block.Block.class},
                (proxy, method, args) -> {
                    if ("getType".equals(method.getName())) return org.bukkit.Material.AIR;
                    if ("getLightFromBlocks".equals(method.getName())) return airBlockLight[0];
                    if ("getLightFromSky".equals(method.getName())) return airSkyLight[0];
                    return null;
                }
        );

        UUID playerId = UUID.randomUUID();
        Player dummyPlayer = (Player) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if ("getUniqueId".equals(method.getName())) return playerId;
                    if ("getLocation".equals(method.getName())) return new org.bukkit.Location(null, 10.5, 64.0, 20.5);
                    return null;
                }
        );

        org.bukkit.World testWorld = (org.bukkit.World) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.World.class},
                (proxy, method, args) -> {
                    if ("getPlayers".equals(method.getName())) return List.of(dummyPlayer);
                    if ("getName".equals(method.getName())) return "world";
                    if ("getBlockAt".equals(method.getName())) {
                        int x = (int) args[0];
                        int y = (int) args[1];
                        int z = (int) args[2];
                        if (x == 10 && y == 64 && z == 20) return occludingCenter;
                        if (x == 10 && y == 65 && z == 20) return openAirAbove;
                    }
                    return null;
                }
        );

        // 1. Initial sync spawns text display with ambient brightness cached on display
        tracker.syncStation(barrel, testWorld, null);
        PacketStationDisplay display = tracker.getDisplay(barrel.getPosition()).orElseThrow();
        assertEquals(PacketEventsStationRenderer.packBrightness(14, 15), display.getLastBrightnessOverride());
        assertEquals(1, testRenderer.spawnTextCallCount);
        assertEquals(0, testRenderer.updateTextCallCount);

        // 2. Unchanged light -> suppressed
        tracker.syncStation(barrel, testWorld, null);
        assertEquals(0, testRenderer.updateTextCallCount);

        // 3. Ambient light changes -> text display metadata updated with new brightness
        airBlockLight[0] = 6;
        tracker.syncStation(barrel, testWorld, null);
        assertEquals(PacketEventsStationRenderer.packBrightness(6, 15), display.getLastBrightnessOverride());
        assertEquals(1, testRenderer.updateTextCallCount);
    }

    @Test
    void testMultiSlotPerSlotDisplaysSpawnUpdateAndDestroy() {
        dev.darkblade.croppy.api.station.visual.DisplayTransform slot0 =
                dev.darkblade.croppy.api.station.visual.DisplayTransform.of(-0.22, 0.88, -0.22, 0.35f, 0.35f, 0.35f);
        dev.darkblade.croppy.api.station.visual.DisplayTransform slot1 =
                dev.darkblade.croppy.api.station.visual.DisplayTransform.of(0.22, 0.88, -0.22, 0.35f, 0.35f, 0.35f);
        dev.darkblade.croppy.api.station.visual.StationVisualDefinition visual =
                new dev.darkblade.croppy.api.station.visual.StationVisualDefinition(
                        null, null, null, false, null, List.of(slot0, slot1)
                );

        Key parrillaKey = Key.of("croppy_cuisine", "parrilla");
        StationDefinition parrillaDef = new StationDefinition(
                parrillaKey, "Parrilla", "minecraft:barrier", StationInteractionType.PHYSICAL,
                1, 0, null, true, List.of(), Map.of("multi_slot_count", "2"), visual
        );
        DefaultStationInstance parrilla = new DefaultStationInstance(parrillaKey, new BlockPosition("world", 10, 64, 20), parrillaDef);
        parrilla.setComponent(dev.darkblade.croppy.api.station.component.DisplayComponent.class,
                new dev.darkblade.croppy.core.station.component.DefaultDisplayComponent());
        dev.darkblade.croppy.core.station.component.DefaultMultiSlotComponent multi =
                new dev.darkblade.croppy.core.station.component.DefaultMultiSlotComponent(2);
        multi.getSlot(0).orElseThrow().setItem(dev.darkblade.croppy.api.station.StoredItem.of(Key.of("minecraft", "beef"), 1, 0));
        parrilla.setComponent(dev.darkblade.croppy.api.station.component.MultiSlotComponent.class, multi);

        UUID playerId = UUID.randomUUID();
        Player dummyPlayer = (Player) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if ("getUniqueId".equals(method.getName())) return playerId;
                    if ("getLocation".equals(method.getName())) return new org.bukkit.Location(null, 10.5, 64.0, 20.5);
                    return null;
                }
        );
        org.bukkit.World dummyWorld = (org.bukkit.World) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.World.class},
                (proxy, method, args) -> {
                    if ("getPlayers".equals(method.getName())) return List.of(dummyPlayer);
                    if ("getName".equals(method.getName())) return "world";
                    return null;
                }
        );

        // 1. Slot 0 occupied, Slot 1 empty -> spawns only slot 0
        tracker.syncStation(parrilla, dummyWorld, null);
        assertEquals(1, testRenderer.spawnSlotCallCount);
        assertEquals(0, testRenderer.lastSlotIndex);
        assertFalse(multi.isDirty());

        // 2. Mark dirty -> updates slot 0
        multi.setDirty(true);
        tracker.syncStation(parrilla, dummyWorld, null);
        assertEquals(1, testRenderer.updateSlotCallCount);

        // 3. Clear slot 0 -> destroys slot 0 display entity
        multi.clearSlot(0);
        tracker.syncStation(parrilla, dummyWorld, null);
        assertEquals(1, testRenderer.destroyCallCount);
    }

    @Test
    void testPerViewerStationHologramLocalizationPreservesGradients() {
        var catalog = new dev.darkblade.croppy.core.i18n.DefaultMessageCatalog(
                dev.darkblade.croppy.api.i18n.LocaleRef.EN_US, dev.darkblade.croppy.api.i18n.LocaleRef.EN_US);
        catalog.setNamespaceCatalogs("croppy_cuisine", Map.of(
                dev.darkblade.croppy.api.i18n.LocaleRef.EN_US, Map.of(
                        "station.parrilla.hologram", "<gradient:#ff6600:#ffcc33>Grill</gradient> <gray>({slots.occupied}/4)</gray>"
                ),
                dev.darkblade.croppy.api.i18n.LocaleRef.ES_ES, Map.of(
                        "station.parrilla.hologram", "<gradient:#ff6600:#ffcc33>Parrilla</gradient> <gray>({slots.occupied}/4)</gray>"
                )
        ));
        var msgService = new dev.darkblade.croppy.platform.paper.i18n.PaperMessageService(
                catalog, dev.darkblade.croppy.api.logging.NoOpCroppyLogger.INSTANCE);

        Map<UUID, Component> spawnedByPlayer = new java.util.HashMap<>();
        TestRenderer capturingRenderer = new TestRenderer() {
            @Override
            public void spawnTextDisplay(Player player, PacketStationDisplay display, dev.darkblade.croppy.api.station.visual.TextDisplayTemplate template, Component text, dev.darkblade.croppy.api.station.visual.DisplayTransform transformOverride) {
                super.spawnTextDisplay(player, display, template, text, transformOverride);
                spawnedByPlayer.put(player.getUniqueId(), text);
            }
        };

        var visual = new dev.darkblade.croppy.api.station.visual.StationVisualDefinition(
                null, null,
                new dev.darkblade.croppy.api.station.visual.TextDisplayTemplate(
                        true,
                        "<i18n:station.parrilla.hologram>",
                        dev.darkblade.croppy.api.station.visual.DisplayTransform.DEFAULT,
                        dev.darkblade.croppy.api.station.visual.BillboardMode.VERTICAL,
                        16,
                        200,
                        0,
                        false,
                        true,
                        false
                ),
                false,
                null,
                List.of()
        );
        StationDefinition def = new StationDefinition(
                Key.of("croppy_cuisine", "parrilla"),
                "Parrilla",
                "minecraft:barrier",
                StationInteractionType.PHYSICAL,
                0, 0,
                null, true, List.of(), Map.of("multi_slot_count", "4"), visual
        );
        DefaultStationInstance station = new DefaultStationInstance(def.key(), new BlockPosition("world", 0, 64, 0), def);
        station.setComponent(dev.darkblade.croppy.api.station.component.DisplayComponent.class,
                new dev.darkblade.croppy.core.station.component.DefaultDisplayComponent());
        station.setComponent(dev.darkblade.croppy.api.station.component.MultiSlotComponent.class,
                new dev.darkblade.croppy.core.station.component.DefaultMultiSlotComponent(4));

        UUID enId = UUID.randomUUID();
        UUID esId = UUID.randomUUID();
        Player enPlayer = (Player) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{Player.class},
                (p, m, a) -> switch (m.getName()) {
                    case "getUniqueId" -> enId;
                    case "getLocation" -> new org.bukkit.Location(null, 0.5, 64.0, 2.5);
                    case "locale" -> java.util.Locale.US;
                    default -> null;
                });
        Player esPlayer = (Player) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{Player.class},
                (p, m, a) -> switch (m.getName()) {
                    case "getUniqueId" -> esId;
                    case "getLocation" -> new org.bukkit.Location(null, 0.5, 64.0, 2.5);
                    case "locale" -> java.util.Locale.forLanguageTag("es-ES");
                    default -> null;
                });
        org.bukkit.World dummyWorld = (org.bukkit.World) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{org.bukkit.World.class},
                (p, m, a) -> switch (m.getName()) {
                    case "getPlayers" -> List.of(enPlayer, esPlayer);
                    case "getName" -> "world";
                    default -> null;
                });

        var itemFactory = new ItemFactory(null, new DefaultItemRegistry());
        var tracker = new StationViewerTracker(createMockOrNullServer(), capturingRenderer, itemFactory,
                dev.darkblade.croppy.api.logging.NoOpCroppyLogger.INSTANCE, null, null);
        tracker.setMessageService(msgService);

        tracker.syncStation(station, dummyWorld, null);

        assertEquals("Grill (0/4)", PlainTextComponentSerializer.plainText().serialize(spawnedByPlayer.get(enId)));
        assertEquals("Parrilla (0/4)", PlainTextComponentSerializer.plainText().serialize(spawnedByPlayer.get(esId)));
        String esMini = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().serialize(spawnedByPlayer.get(esId));
        assertTrue(esMini.toLowerCase().contains("gradient:#ff6600:#ffcc33"), "Gradient must be preserved per viewer: " + esMini);
    }

    @Test
    void testResolveEffectiveInteractionBoxBarrierClearanceRules() {
        float min = PacketEventsStationRenderer.MIN_BARRIER_INTERACTION_SIZE;
        assertEquals(1.0625f, min, 1e-6f);

        // hideBaseBlock = true clamps undersized boxes
        var clamped = StationViewerTracker.resolveEffectiveInteractionBox(
                new dev.darkblade.croppy.api.station.visual.StationInteractionBox(0.6f, 0.8f), true);
        assertEquals(min, clamped.width(), 1e-6f);
        assertEquals(min, clamped.height(), 1e-6f);

        // hideBaseBlock = true preserves oversized dimensions
        var oversized = StationViewerTracker.resolveEffectiveInteractionBox(
                new dev.darkblade.croppy.api.station.visual.StationInteractionBox(1.01f, 1.25f), true);
        assertEquals(min, oversized.width(), 1e-6f);
        assertEquals(1.25f, oversized.height(), 1e-6f);

        // hideBaseBlock = true falls back to 1.0625 x 1.0625 when omitted
        var fallback = StationViewerTracker.resolveEffectiveInteractionBox(null, true);
        assertNotNull(fallback);
        assertEquals(min, fallback.width(), 1e-6f);
        assertEquals(min, fallback.height(), 1e-6f);

        // hideBaseBlock = false preserves exact box or null
        var exact = new dev.darkblade.croppy.api.station.visual.StationInteractionBox(0.6f, 0.3f);
        assertSame(exact, StationViewerTracker.resolveEffectiveInteractionBox(exact, false));
        assertNull(StationViewerTracker.resolveEffectiveInteractionBox(null, false));
    }

    @Test
    void testHiddenBaseBlockStationClampsHitboxOffsetsYAndClampsStateUpdates() {
        dev.darkblade.croppy.api.station.visual.StationInteractionBox undersizedBase =
                new dev.darkblade.croppy.api.station.visual.StationInteractionBox(0.6f, 0.3f);
        dev.darkblade.croppy.api.station.visual.StationInteractionBox boilingStateHitbox =
                new dev.darkblade.croppy.api.station.visual.StationInteractionBox(0.9f, 1.2f);

        dev.darkblade.croppy.api.station.StationStateDefinition boilingState =
                new dev.darkblade.croppy.api.station.StationStateDefinition(
                        "boiling", 20, "temperature > 100", null, boilingStateHitbox
                );

        StationDefinition hiddenDef = new StationDefinition(
                Key.of("croppy", "hidden_pot"),
                "Hidden Pot",
                "minecraft:barrier",
                StationInteractionType.HYBRID,
                1, 1, null, true,
                List.of(), Map.of(),
                new dev.darkblade.croppy.api.station.visual.StationVisualDefinition(
                        null, null, null, true, undersizedBase
                ),
                dev.darkblade.croppy.api.species.RotationMode.CARDINAL_4,
                List.of(boilingState)
        );

        DefaultStationInstance station = new DefaultStationInstance(hiddenDef.key(), new BlockPosition("world", 10, 64, 20), hiddenDef);
        station.setComponent(dev.darkblade.croppy.api.station.component.DisplayComponent.class,
                new dev.darkblade.croppy.core.station.component.DefaultDisplayComponent());
        var thermal = new dev.darkblade.croppy.core.station.component.DefaultThermalComponent(20.0, 20.0, false);
        station.setComponent(dev.darkblade.croppy.api.station.component.ThermalComponent.class, thermal);

        UUID playerId = UUID.randomUUID();
        Player dummyPlayer = (Player) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if ("getUniqueId".equals(method.getName())) return playerId;
                    if ("getLocation".equals(method.getName())) return new org.bukkit.Location(null, 10.5, 64.0, 20.5);
                    return null;
                }
        );
        org.bukkit.World dummyWorld = (org.bukkit.World) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.World.class},
                (proxy, method, args) -> {
                    if ("getPlayers".equals(method.getName())) return List.of(dummyPlayer);
                    if ("getName".equals(method.getName())) return "world";
                    return null;
                }
        );

        // 1. Initial spawn with hideBaseBlock=true clamps to 1.0625 x 1.0625 and offsets Y by -0.03125
        tracker.syncStation(station, dummyWorld, null);
        assertEquals(1, testRenderer.spawnInteractionCallCount);
        assertEquals(1.0625f, testRenderer.lastSpawnInteractionBox.width(), 1e-6f);
        assertEquals(1.0625f, testRenderer.lastSpawnInteractionBox.height(), 1e-6f);
        assertEquals(-0.03125, testRenderer.lastSpawnInteractionYOffset, 1e-6);

        // 2. State transition clamps width (0.9 -> 1.0625) while preserving taller height (1.2)
        thermal.setTemperature(120.0);
        tracker.syncStation(station, dummyWorld, null);
        assertEquals(1, testRenderer.updateInteractionCallCount);
        assertEquals(1.0625f, testRenderer.lastUpdateInteractionWidth, 1e-6f);
        assertEquals(1.2f, testRenderer.lastUpdateInteractionHeight, 1e-6f);
    }

    @Test
    void testHiddenBaseBlockWithoutExplicitInteractionBoxSpawnsDefaultClearanceHitbox() {
        StationDefinition omittedBoxDef = new StationDefinition(
                Key.of("croppy", "hidden_no_box"),
                "Hidden No Box",
                "minecraft:barrier",
                StationInteractionType.HYBRID,
                1, 1, null, true,
                List.of(), Map.of(),
                new dev.darkblade.croppy.api.station.visual.StationVisualDefinition(
                        null, null, null, true, null
                ),
                dev.darkblade.croppy.api.species.RotationMode.CARDINAL_4,
                List.of()
        );

        DefaultStationInstance station = new DefaultStationInstance(omittedBoxDef.key(), new BlockPosition("world", 10, 64, 20), omittedBoxDef);
        station.setComponent(dev.darkblade.croppy.api.station.component.DisplayComponent.class,
                new dev.darkblade.croppy.core.station.component.DefaultDisplayComponent());

        UUID playerId = UUID.randomUUID();
        Player dummyPlayer = (Player) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if ("getUniqueId".equals(method.getName())) return playerId;
                    if ("getLocation".equals(method.getName())) return new org.bukkit.Location(null, 10.5, 64.0, 20.5);
                    return null;
                }
        );
        org.bukkit.World dummyWorld = (org.bukkit.World) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[]{org.bukkit.World.class},
                (proxy, method, args) -> {
                    if ("getPlayers".equals(method.getName())) return List.of(dummyPlayer);
                    if ("getName".equals(method.getName())) return "world";
                    return null;
                }
        );

        tracker.syncStation(station, dummyWorld, null);
        assertEquals(1, testRenderer.spawnInteractionCallCount);
        assertEquals(1.0625f, testRenderer.lastSpawnInteractionBox.width(), 1e-6f);
        assertEquals(1.0625f, testRenderer.lastSpawnInteractionBox.height(), 1e-6f);
        assertEquals(-0.03125, testRenderer.lastSpawnInteractionYOffset, 1e-6);
    }
}
