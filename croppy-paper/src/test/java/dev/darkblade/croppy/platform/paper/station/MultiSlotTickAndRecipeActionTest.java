package dev.darkblade.croppy.platform.paper.station;

import dev.darkblade.croppy.api.addon.AddonDescription;
import dev.darkblade.croppy.api.expression.Expression;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.menu.ClickTypeFilter;
import dev.darkblade.croppy.api.menu.MenuAction;
import dev.darkblade.croppy.api.menu.MenuActionType;
import dev.darkblade.croppy.api.menu.MenuDefinition;
import dev.darkblade.croppy.api.menu.SlotDefinition;
import dev.darkblade.croppy.api.menu.SlotType;
import dev.darkblade.croppy.api.process.FailurePolicy;
import dev.darkblade.croppy.api.process.PhaseDefinition;
import dev.darkblade.croppy.api.process.PhaseDisplay;
import dev.darkblade.croppy.api.process.PhaseEffects;
import dev.darkblade.croppy.api.process.PhaseType;
import dev.darkblade.croppy.api.process.ProcessDefinition;
import dev.darkblade.croppy.api.process.ProcessState;
import dev.darkblade.croppy.api.recipe.HintDefinition;
import dev.darkblade.croppy.api.recipe.RecipeDefinition;
import dev.darkblade.croppy.api.station.StationDefinition;
import dev.darkblade.croppy.api.station.StationInteractionType;
import dev.darkblade.croppy.api.station.StationTickListener;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.api.station.component.MultiSlotComponent;
import dev.darkblade.croppy.api.station.component.ProcessComponent;
import dev.darkblade.croppy.api.station.component.StorageComponent;
import dev.darkblade.croppy.api.world.BlockPosition;
import dev.darkblade.croppy.core.CroppyCore;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import dev.darkblade.croppy.core.process.ProcessEngine;
import dev.darkblade.croppy.core.rule.RuleEngine;
import dev.darkblade.croppy.core.station.DefaultStationInstance;
import dev.darkblade.croppy.core.station.component.DefaultMultiSlotComponent;
import dev.darkblade.croppy.core.station.component.DefaultStorageComponent;
import dev.darkblade.croppy.platform.paper.addon.PaperAddonContext;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import dev.darkblade.croppy.platform.paper.menu.PaperMenuHolder;
import dev.darkblade.croppy.platform.paper.menu.PaperMenuListener;
import dev.darkblade.croppy.platform.paper.menu.PaperMenuRenderer;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class MultiSlotTickAndRecipeActionTest {

    private Plugin createMockPlugin() {
        return (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[]{Plugin.class},
                (proxy, method, args) -> {
                    if ("isEnabled".equals(method.getName())) return false;
                    if ("getName".equals(method.getName())) return "Croppy";
                    return null;
                }
        );
    }

    private Player createMockPlayer(UUID uuid) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if ("getUniqueId".equals(method.getName())) return uuid;
                    if ("getLocation".equals(method.getName())) return new Location(null, 0, 0, 0);
                    return null;
                }
        );
    }

    private World createMockWorld() {
        Block mockBlock = (Block) Proxy.newProxyInstance(
                Block.class.getClassLoader(),
                new Class<?>[]{Block.class},
                (proxy, method, args) -> {
                    if ("getLightLevel".equals(method.getName())) return (byte) 15;
                    return null;
                }
        );
        return (World) Proxy.newProxyInstance(
                World.class.getClassLoader(),
                new Class<?>[]{World.class},
                (proxy, method, args) -> {
                    if ("getName".equals(method.getName())) return "world";
                    if ("getTime".equals(method.getName())) return 100L;
                    if ("getBlockAt".equals(method.getName())) return mockBlock;
                    if ("getPlayers".equals(method.getName())) return List.of();
                    if ("isChunkLoaded".equals(method.getName())) return true;
                    return null;
                }
        );
    }

    @Test
    void addonStationTickListenerDispatchesAndUnregistersOnShutdown() {
        CroppyCore core = new CroppyCore(NoOpCroppyLogger.INSTANCE);
        core.initialize();

        AddonDescription desc = new AddonDescription(
                "croppy-cuisine", "Croppy Cuisine", "0.1.0", "croppy_cuisine",
                java.util.Optional.empty(), List.of("DarkBladeDev"), "Cuisine", List.of("croppy"), List.of()
        );
        PaperAddonContext context = new PaperAddonContext(desc, Path.of("build/tmp-addon"), NoOpCroppyLogger.INSTANCE, createMockPlugin(), core);

        Key parrillaKey = Key.of("croppy_cuisine", "parrilla");
        AtomicInteger ticks = new AtomicInteger(0);
        StationTickListener listener = (station, delta) -> ticks.incrementAndGet();
        context.registerStationTickListener(parrillaKey, listener);

        StationDefinition def = new StationDefinition(
                parrillaKey, "Parrilla", "minecraft:barrier", StationInteractionType.PHYSICAL,
                1, 0, false, List.of(), Map.of("self_heat", "true", "multi_slot_count", "4")
        );
        DefaultStationInstance station = new DefaultStationInstance(parrillaKey, BlockPosition.of("world", 0, 64, 0), def);
        station.setComponent(MultiSlotComponent.class, new DefaultMultiSlotComponent(4));

        PaperStationTicker ticker = new PaperStationTicker(
                createMockPlugin(),
                core.getStationManager(),
                core.getProcessEngine(),
                new PaperThermalEvaluator(core.getStationManager()),
                new RuleEngine(core.getRuleRegistry()),
                null,
                new ItemFactory(null, new DefaultItemRegistry()),
                null,
                null,
                core.getProcessRegistry(),
                core.getStationTickRegistry(),
                20L,
                NoOpCroppyLogger.INSTANCE
        );

        World world = createMockWorld();
        ticker.tickStation(station, world);
        assertEquals(1, ticks.get());

        context.shutdownExecutor();
        ticker.tickStation(station, world);
        assertEquals(1, ticks.get(), "Unregistered addon tick listener must not fire after shutdown");
    }

    @Test
    void menuListenerHandlesSelectRecipeActionIntoAwaitingInput() throws Exception {
        CroppyCore core = new CroppyCore(NoOpCroppyLogger.INSTANCE);
        core.initialize();

        Key boardKey = Key.of("croppy_cuisine", "cutting_board");
        Key cutProcKey = Key.of("croppy_cuisine", "knife_cut");
        Key vacioRecipeKey = Key.of("croppy_cuisine", "cut_vacio");
        Key beefKey = Key.of("minecraft", "beef");

        PhaseDefinition knifePhase = new PhaseDefinition(
                "slice", PhaseType.MANUAL_INTERACTION, 0L, 0L,
                Expression.ALWAYS_TRUE, Key.of("croppy_cuisine", "kitchen_knife"), 1,
                FailurePolicy.CANCEL, null, "<gray>Slice with knife</gray>",
                PhaseDisplay.DEFAULT, PhaseEffects.EMPTY, false, Map.of()
        );
        core.getProcessRegistry().register(new ProcessDefinition(
                cutProcKey, "Knife Cut", boardKey, List.of(), Expression.ALWAYS_TRUE,
                List.of(knifePhase), null, null, 1, Map.of()
        ));
        core.getRecipeRegistry().register(new RecipeDefinition(
                vacioRecipeKey, "Vacio", Key.of("croppy_cuisine", "cuts"), boardKey, cutProcKey,
                List.of(StoredItem.of(beefKey, 1, 0)), Key.of("croppy_cuisine", "vacio_raw"), 1,
                HintDefinition.DEFAULT, false, List.of(), Map.of()
        ));

        StationDefinition boardDef = new StationDefinition(
                boardKey, "Cutting Board", "minecraft:barrier", StationInteractionType.HYBRID,
                2, 1, true, List.of(), Map.of("explicit_recipe_selection", "true")
        );
        DefaultStationInstance board = new DefaultStationInstance(boardKey, BlockPosition.of("world", 2, 64, 2), boardDef);
        DefaultStorageComponent storage = new DefaultStorageComponent(2, 1);
        storage.addInput(StoredItem.of(beefKey, 1, 0));
        board.setComponent(StorageComponent.class, storage);

        ItemFactory itemFactory = new ItemFactory(null, new DefaultItemRegistry());
        PaperMenuRenderer renderer = new PaperMenuRenderer(itemFactory);
        PaperMenuListener listener = new PaperMenuListener(createMockPlugin(), core.getProcessEngine(), itemFactory, renderer);

        MenuDefinition menuDef = new MenuDefinition(
                Key.of("croppy_cuisine", "cutting_board"), "Board", 3,
                List.of("XXXXXXXXX", "X.......X", "XXXXXXXXX"), Map.of(), Map.of()
        );
        Inventory inv = (Inventory) Proxy.newProxyInstance(
                Inventory.class.getClassLoader(),
                new Class<?>[]{Inventory.class},
                (p, m, a) -> {
                    if ("getSize".equals(m.getName())) return 27;
                    return null;
                }
        );
        PaperMenuHolder holder = new PaperMenuHolder(menuDef, board, dev.darkblade.croppy.api.expression.EvaluationContext.empty());
        holder.setInventory(inv);

        Method exec = PaperMenuListener.class.getDeclaredMethod("executeAction", Player.class, PaperMenuHolder.class, MenuAction.class);
        exec.setAccessible(true);
        exec.invoke(listener, createMockPlayer(UUID.randomUUID()), holder,
                new MenuAction(ClickTypeFilter.ALL, MenuActionType.STATION_ACTION, "SELECT_RECIPE:croppy_cuisine:cut_vacio", null));

        ProcessComponent procComp = board.getComponent(ProcessComponent.class).orElseThrow();
        assertTrue(procComp.hasActiveProcess());
        assertEquals(ProcessState.AWAITING_INPUT, procComp.getActiveProcess().orElseThrow().getState());
        assertEquals(vacioRecipeKey.asString(), procComp.getActiveProcess().orElseThrow().getContextVariables().get("recipe_key"));
    }
}
