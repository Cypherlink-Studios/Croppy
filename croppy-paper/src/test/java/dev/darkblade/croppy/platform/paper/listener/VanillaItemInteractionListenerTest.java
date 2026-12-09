package dev.darkblade.croppy.platform.paper.listener;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ConsumableProperties;
import dev.darkblade.croppy.api.item.FoodProperties;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.item.QualityScaling;
import dev.darkblade.croppy.api.item.UseAnimation;
import dev.darkblade.croppy.api.item.VanillaInteractionType;
import dev.darkblade.croppy.api.species.CropDisplay;
import dev.darkblade.croppy.api.species.CropRequirements;
import dev.darkblade.croppy.api.species.HarvestDefinition;
import dev.darkblade.croppy.api.species.RotationMode;
import dev.darkblade.croppy.api.species.SpatialFootprint;
import dev.darkblade.croppy.api.species.StageDefinition;
import dev.darkblade.croppy.api.station.StationDefinition;
import dev.darkblade.croppy.api.station.StationInteractionType;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import dev.darkblade.croppy.core.item.VanillaInteractionPolicy;
import dev.darkblade.croppy.core.species.DefaultSpeciesRegistry;
import dev.darkblade.croppy.core.species.SpeciesDefinition;
import dev.darkblade.croppy.core.station.DefaultStationRegistry;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanillaItemInteractionListenerTest {

    private static final sun.misc.Unsafe UNSAFE;
    static {
        try {
            Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            UNSAFE = (sun.misc.Unsafe) f.get(null);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static class TestItemStack extends ItemStack {
        private Material type = Material.AIR;

        @Override
        public Material getType() {
            return type;
        }

        @Override
        public ItemStack clone() {
            return this;
        }
    }

    private static class StubItemFactory extends ItemFactory {
        private final Map<ItemStack, Key> itemIds = new IdentityHashMap<>();
        private final Map<ItemStack, Key> paintingVariants = new IdentityHashMap<>();
        private final Map<ItemStack, StoredItem> storedItems = new IdentityHashMap<>();
        private final Map<StoredItem, ConsumableProperties> dynamicConsumables = new HashMap<>();

        StubItemFactory(DefaultItemRegistry registry) {
            super(null, registry);
        }

        @Override
        public Optional<Key> getItemId(ItemStack item) {
            return Optional.ofNullable(itemIds.get(item));
        }

        @Override
        public Optional<Key> extractPaintingVariant(ItemStack stack) {
            return Optional.ofNullable(paintingVariants.get(stack));
        }

        @Override
        public Optional<StoredItem> toStoredItem(ItemStack item) {
            return Optional.ofNullable(storedItems.get(item));
        }

        @Override
        public Optional<ConsumableProperties> resolveContributorConsumableProperties(StoredItem stored) {
            return Optional.ofNullable(dynamicConsumables.get(stored));
        }
    }

    private DefaultItemRegistry itemRegistry;
    private DefaultSpeciesRegistry speciesRegistry;
    private DefaultStationRegistry stationRegistry;
    private StubItemFactory itemFactory;
    private AtomicReference<VanillaInteractionPolicy> policyRef;
    private VanillaItemInteractionListener listener;

    @BeforeEach
    void setUp() {
        itemRegistry = new DefaultItemRegistry();
        speciesRegistry = new DefaultSpeciesRegistry();
        stationRegistry = new DefaultStationRegistry();
        itemFactory = new StubItemFactory(itemRegistry);
        policyRef = new AtomicReference<>(VanillaInteractionPolicy.defaults());

        listener = new VanillaItemInteractionListener(
                itemFactory, itemRegistry, speciesRegistry, stationRegistry, policyRef::get);
    }

    @Test
    void blocksPlacementOfNonSeedNonStationCustomItemLikeBreweryGrape() {
        Key grapeKey = Key.of("brewery", "grape");
        itemRegistry.register(simpleDef(grapeKey, "minecraft:sweet_berries", Map.of()));
        ItemStack stack = customStack(grapeKey, Material.SWEET_BERRIES);

        BlockPlaceEvent event = createBlockPlaceEvent(stack);
        listener.onBlockPlace(event);
        assertTrue(event.isCancelled());
    }

    @Test
    void allowsPlacementOfRegisteredCropSeed() {
        Key seedKey = Key.of("brewery", "grape_seeds");
        itemRegistry.register(simpleDef(seedKey, "minecraft:melon_seeds", Map.of()));
        speciesRegistry.register(new SpeciesDefinition(
                Key.of("brewery", "grape_vine"),
                "Grape Vine",
                new CropDisplay("model_3d", "minecraft:wheat", "brewery:grape_seeds", RotationMode.values()[0]),
                List.of(new StageDefinition("minecraft:air", 100.0, 0)),
                new CropRequirements(9, 0),
                new HarvestDefinition(List.of(), Optional.empty()),
                SpatialFootprint.SINGLE_BLOCK
        ));
        ItemStack stack = customStack(seedKey, Material.MELON_SEEDS);

        BlockPlaceEvent event = createBlockPlaceEvent(stack);
        listener.onBlockPlace(event);
        assertFalse(event.isCancelled());
    }

    @Test
    void allowsPlacementOfRegisteredStation() {
        Key stationKey = Key.of("croppy", "cooking_pot");
        itemRegistry.register(simpleDef(stationKey, "minecraft:cauldron", Map.of()));
        stationRegistry.register(new StationDefinition(
                stationKey, "Cooking Pot", "minecraft:cauldron", StationInteractionType.values()[0],
                4, 1, null, false, List.of(), Map.of(), null, RotationMode.values()[0], List.of(), List.of(), Map.of()
        ));
        ItemStack stack = customStack(stationKey, Material.CAULDRON);

        BlockPlaceEvent event = createBlockPlaceEvent(stack);
        listener.onBlockPlace(event);
        assertFalse(event.isCancelled());
    }

    @Test
    void allowsPlacementWhenOverriddenInItemYamlAndIgnoresVanillaItems() {
        Key potKey = Key.of("myaddon", "decor_pot");
        itemRegistry.register(simpleDef(potKey, "minecraft:flower_pot",
                Map.of(VanillaInteractionType.PLACE, false)));
        ItemStack potStack = customStack(potKey, Material.FLOWER_POT);

        BlockPlaceEvent customEvent = createBlockPlaceEvent(potStack);
        listener.onBlockPlace(customEvent);
        assertFalse(customEvent.isCancelled());

        ItemStack vanillaStack = rawStack(Material.SWEET_BERRIES);
        BlockPlaceEvent vanillaEvent = createBlockPlaceEvent(vanillaStack);
        listener.onBlockPlace(vanillaEvent);
        assertFalse(vanillaEvent.isCancelled());
    }

    @Test
    void allowsCustomPaintingHangingPlaceAndBlocksNonPaintingHangingPlace() {
        Key paintingKey = Key.of("croppy", "harvest_painting");
        ItemStack paintingStack = customStack(paintingKey, Material.PAINTING);
        itemFactory.paintingVariants.put(paintingStack, Key.of("croppy", "harvest"));

        HangingPlaceEvent paintingEvent = new HangingPlaceEvent(
                proxy(Hanging.class), proxy(Player.class), mockBlock(Material.STONE, false),
                BlockFace.NORTH, EquipmentSlot.HAND, paintingStack);
        listener.onHangingPlace(paintingEvent);
        assertFalse(paintingEvent.isCancelled());

        Key nonPaintingKey = Key.of("croppy", "frame_item");
        ItemStack nonPaintingStack = customStack(nonPaintingKey, Material.ITEM_FRAME);
        HangingPlaceEvent blockedEvent = new HangingPlaceEvent(
                proxy(Hanging.class), proxy(Player.class), mockBlock(Material.STONE, false),
                BlockFace.NORTH, EquipmentSlot.HAND, nonPaintingStack);
        listener.onHangingPlace(blockedEvent);
        assertTrue(blockedEvent.isCancelled());
    }

    @Test
    void blocksThrowingCustomSnowballItem() {
        Key affogatoKey = Key.of("croppy_cuisine", "affogato");
        itemRegistry.register(simpleDef(affogatoKey, "minecraft:snowball", Map.of()));
        ItemStack stack = customStack(affogatoKey, Material.SNOWBALL);

        PlayerLaunchProjectileEvent event = new PlayerLaunchProjectileEvent(
                proxy(Player.class), stack, proxy(Projectile.class));
        listener.onLaunchProjectile(event);
        assertTrue(event.isCancelled());
    }

    @Test
    void blocksVanillaToolUseAndComposterWithoutBlockingChestInteraction() {
        Player player = proxy(Player.class);

        // 1. Bone meal on grass -> denies useItemInHand
        Key fertKey = Key.of("croppy", "growth_fertilizer");
        ItemStack fertStack = customStack(fertKey, Material.BONE_MEAL);
        PlayerInteractEvent boneMealEvent = new PlayerInteractEvent(
                player, Action.RIGHT_CLICK_BLOCK, fertStack, mockBlock(Material.GRASS_BLOCK, false),
                BlockFace.UP, EquipmentSlot.HAND);
        listener.onPlayerInteract(boneMealEvent);
        assertEquals(Event.Result.DENY, boneMealEvent.useItemInHand());

        // 2. Glass bottle on waterlogged block -> denies useItemInHand
        Key oilKey = Key.of("croppy_cuisine", "olive_oil");
        ItemStack oilStack = customStack(oilKey, Material.GLASS_BOTTLE);
        PlayerInteractEvent bottleEvent = new PlayerInteractEvent(
                player, Action.RIGHT_CLICK_BLOCK, oilStack, mockBlock(Material.OAK_SLAB, true),
                BlockFace.UP, EquipmentSlot.HAND);
        listener.onPlayerInteract(bottleEvent);
        assertEquals(Event.Result.DENY, bottleEvent.useItemInHand());

        // 3. Custom item on composter -> cancels event
        Key grapeKey = Key.of("brewery", "grape");
        ItemStack grapeStack = customStack(grapeKey, Material.SWEET_BERRIES);
        PlayerInteractEvent composterEvent = new PlayerInteractEvent(
                player, Action.RIGHT_CLICK_BLOCK, grapeStack, mockBlock(Material.COMPOSTER, false),
                BlockFace.UP, EquipmentSlot.HAND);
        listener.onPlayerInteract(composterEvent);
        assertTrue(composterEvent.isCancelled());

        // 4. Non-tool custom item clicking chest -> does not cancel or deny block use
        PlayerInteractEvent chestEvent = new PlayerInteractEvent(
                player, Action.RIGHT_CLICK_BLOCK, grapeStack, mockBlock(Material.CHEST, false),
                BlockFace.NORTH, EquipmentSlot.HAND);
        listener.onPlayerInteract(chestEvent);
        assertFalse(chestEvent.isCancelled());
        assertEquals(Event.Result.ALLOW, chestEvent.useInteractedBlock());
    }

    @Test
    void blocksEntityInteractWithCustomItemUnlessOverridden() {
        Key barleyKey = Key.of("brewery", "barley");
        itemRegistry.register(simpleDef(barleyKey, "minecraft:wheat", Map.of()));
        ItemStack barleyStack = customStack(barleyKey, Material.WHEAT);

        Player player = playerWithMainHand(barleyStack);
        PlayerInteractEntityEvent event = new PlayerInteractEntityEvent(
                player, proxy(Entity.class), EquipmentSlot.HAND);
        listener.onPlayerInteractEntity(event);
        assertTrue(event.isCancelled());

        policyRef.set(new VanillaInteractionPolicy(
                Map.of(VanillaInteractionType.ENTITY_INTERACT, false), Map.of()));
        PlayerInteractEntityEvent allowedEvent = new PlayerInteractEntityEvent(
                player, proxy(Entity.class), EquipmentSlot.HAND);
        listener.onPlayerInteractEntity(allowedEvent);
        assertFalse(allowedEvent.isCancelled());
    }

    @Test
    void blocksUndeclaredConsumeButAllowsStaticAndDynamicConsumables() {
        Player player = proxy(Player.class);

        // 1. Undeclared consumable -> blocked
        Key grapeKey = Key.of("brewery", "grape");
        itemRegistry.register(simpleDef(grapeKey, "minecraft:sweet_berries", Map.of()));
        ItemStack grapeStack = customStack(grapeKey, Material.SWEET_BERRIES);
        itemFactory.storedItems.put(grapeStack, new StoredItem(grapeKey, 1, 0, Map.of()));

        PlayerItemConsumeEvent blockedConsume = new PlayerItemConsumeEvent(player, grapeStack, EquipmentSlot.HAND);
        listener.onPlayerItemConsume(blockedConsume);
        assertTrue(blockedConsume.isCancelled());

        // 2. Declared static consumable -> allowed
        Key garlicKey = Key.of("croppy_cuisine", "garlic");
        ConsumableProperties garlicConsumable = new ConsumableProperties(
                new FoodProperties(1, 0.5f, false, QualityScaling.NONE),
                1.6f, UseAnimation.EAT, null, true, null, null, List.of());
        itemRegistry.register(new ItemDefinition(
                garlicKey, "ingredients", "minecraft:potato", 0, null, null,
                "Garlic", List.of(), Map.of(), garlicConsumable, null, Map.of()));
        ItemStack garlicStack = customStack(garlicKey, Material.POTATO);

        PlayerItemConsumeEvent staticAllowed = new PlayerItemConsumeEvent(player, garlicStack, EquipmentSlot.HAND);
        listener.onPlayerItemConsume(staticAllowed);
        assertFalse(staticAllowed.isCancelled());

        // 3. Dynamic contributor consumable -> allowed
        Key brewKey = Key.of("brewery", "fermented_brew");
        itemRegistry.register(simpleDef(brewKey, "minecraft:paper", Map.of()));
        ItemStack brewStack = customStack(brewKey, Material.PAPER);
        StoredItem brewStored = new StoredItem(brewKey, 1, 0, Map.of("drink", "wine"));
        itemFactory.storedItems.put(brewStack, brewStored);
        itemFactory.dynamicConsumables.put(brewStored, garlicConsumable);

        PlayerItemConsumeEvent dynamicAllowed = new PlayerItemConsumeEvent(player, brewStack, EquipmentSlot.HAND);
        listener.onPlayerItemConsume(dynamicAllowed);
        assertFalse(dynamicAllowed.isCancelled());
    }

    private ItemStack customStack(Key key, Material material) {
        ItemStack stack = rawStack(material);
        itemFactory.itemIds.put(stack, key);
        return stack;
    }

    private static ItemStack rawStack(Material material) {
        try {
            TestItemStack stack = (TestItemStack) UNSAFE.allocateInstance(TestItemStack.class);
            stack.type = material;
            return stack;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static BlockPlaceEvent createBlockPlaceEvent(ItemStack handItem) {
        return new BlockPlaceEvent(
                mockBlock(Material.SWEET_BERRY_BUSH, false),
                proxy(BlockState.class),
                mockBlock(Material.DIRT, false),
                handItem,
                proxy(Player.class),
                true,
                EquipmentSlot.HAND
        );
    }

    private static Block mockBlock(Material type, boolean waterlogged) {
        BlockData data = waterlogged
                ? (Waterlogged) Proxy.newProxyInstance(
                        Waterlogged.class.getClassLoader(),
                        new Class<?>[]{Waterlogged.class},
                        (p, m, args) -> "isWaterlogged".equals(m.getName()) ? true : defaultReturn(m.getReturnType()))
                : proxy(BlockData.class);
        return (Block) Proxy.newProxyInstance(
                Block.class.getClassLoader(),
                new Class<?>[]{Block.class},
                (p, m, args) -> switch (m.getName()) {
                    case "getType" -> type;
                    case "getBlockData" -> data;
                    default -> defaultReturn(m.getReturnType());
                }
        );
    }

    private static Player playerWithMainHand(ItemStack mainHand) {
        PlayerInventory inv = (PlayerInventory) Proxy.newProxyInstance(
                PlayerInventory.class.getClassLoader(),
                new Class<?>[]{PlayerInventory.class},
                (p, m, args) -> "getItemInMainHand".equals(m.getName()) ? mainHand : defaultReturn(m.getReturnType())
        );
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (p, m, args) -> "getInventory".equals(m.getName()) ? inv : defaultReturn(m.getReturnType())
        );
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> iface) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                (p, m, args) -> defaultReturn(m.getReturnType())
        );
    }

    private static Object defaultReturn(Class<?> returnType) {
        if (returnType == boolean.class) return false;
        if (returnType == int.class) return 0;
        if (returnType == long.class) return 0L;
        if (returnType == double.class) return 0.0;
        if (returnType == float.class) return 0.0f;
        return null;
    }

    private static ItemDefinition simpleDef(Key key, String material, Map<VanillaInteractionType, Boolean> overrides) {
        return new ItemDefinition(
                key, "ingredients", material, 0, null, null,
                key.value(), List.of(), Map.of(), null, null, overrides
        );
    }
}
