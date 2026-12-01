package dev.darkblade.croppy.platform.paper.listener;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.protection.ProtectionAction;
import dev.darkblade.croppy.api.protection.ProtectionPort;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class PlateWashListenerTest {

    private static final sun.misc.Unsafe UNSAFE;

    static {
        try {
            var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            UNSAFE = (sun.misc.Unsafe) f.get(null);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static class StubItemStack extends ItemStack {
        private final Key itemKey;
        private int amount;

        public StubItemStack(Key itemKey, int amount) {
            this.itemKey = itemKey;
            this.amount = amount;
        }

        @Override
        public int getAmount() {
            return amount;
        }

        @Override
        public void setAmount(int amount) {
            this.amount = amount;
        }

        public Key key() {
            return itemKey;
        }
    }

    private StubItemStack makeStack(Key key, int amount) {
        try {
            StubItemStack s = (StubItemStack) UNSAFE.allocateInstance(StubItemStack.class);
            var keyField = StubItemStack.class.getDeclaredField("itemKey");
            keyField.setAccessible(true);
            keyField.set(s, key);
            var amtField = StubItemStack.class.getDeclaredField("amount");
            amtField.setAccessible(true);
            amtField.setInt(s, amount);
            return s;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private List<String> playedSounds;
    private List<Particle> spawnedParticles;
    private World mockWorld;
    private ItemFactory mockItemFactory;

    @BeforeEach
    void setUp() {
        playedSounds = new ArrayList<>();
        spawnedParticles = new ArrayList<>();

        mockWorld = (World) Proxy.newProxyInstance(
                World.class.getClassLoader(),
                new Class<?>[]{World.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getName" -> "world";
                    case "playSound" -> {
                        playedSounds.add(String.valueOf(args[1]));
                        yield null;
                    }
                    case "spawnParticle" -> {
                        spawnedParticles.add((Particle) args[0]);
                        yield null;
                    }
                    case "dropItemNaturally" -> null;
                    default -> null;
                }
        );

        mockItemFactory = new ItemFactory(null, null, new DefaultItemRegistry()) {
            @Override
            public boolean isItem(ItemStack item, Key key) {
                return item instanceof StubItemStack stub && key.equals(stub.key());
            }

            @Override
            public Optional<ItemStack> resolveItemStack(String identifier, int amount) {
                if ("croppy:plate_clean".equals(identifier)) {
                    return Optional.of(makeStack(PlateWashListener.PLATE_CLEAN_KEY, amount));
                }
                return Optional.empty();
            }
        };
    }

    private Block mockCauldron(AtomicInteger levelRef, AtomicReference<Material> typeRef) {
        Levelled levelled = (Levelled) Proxy.newProxyInstance(
                Levelled.class.getClassLoader(),
                new Class<?>[]{Levelled.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getLevel" -> levelRef.get();
                    case "setLevel" -> {
                        levelRef.set((Integer) args[0]);
                        yield null;
                    }
                    default -> null;
                }
        );
        return mockBlock(typeRef, levelled);
    }

    private Block mockWaterBlock() {
        Levelled levelled = (Levelled) Proxy.newProxyInstance(
                Levelled.class.getClassLoader(),
                new Class<?>[]{Levelled.class},
                (proxy, method, args) -> "getLevel".equals(method.getName()) ? 0 : null
        );
        return mockBlock(new AtomicReference<>(Material.WATER), levelled);
    }

    private Block mockBlock(AtomicReference<Material> typeRef, BlockData data) {
        Location loc = new Location(mockWorld, 10, 64, 10);
        return (Block) Proxy.newProxyInstance(
                Block.class.getClassLoader(),
                new Class<?>[]{Block.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getType" -> typeRef.get();
                    case "setType" -> {
                        typeRef.set((Material) args[0]);
                        yield null;
                    }
                    case "getBlockData" -> data;
                    case "setBlockData" -> null;
                    case "getLocation" -> loc;
                    case "getX" -> 10;
                    case "getY" -> 64;
                    case "getZ" -> 10;
                    case "getWorld" -> mockWorld;
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> null;
                }
        );
    }

    private Player mockPlayer(boolean sneaking, Block rayHitBlock, AtomicReference<ItemStack> mainHand, List<ItemStack> added) {
        PlayerInventory inv = (PlayerInventory) Proxy.newProxyInstance(
                PlayerInventory.class.getClassLoader(),
                new Class<?>[]{PlayerInventory.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "setItemInMainHand" -> {
                        mainHand.set((ItemStack) args[0]);
                        yield null;
                    }
                    case "addItem" -> {
                        for (Object o : (Object[]) args[0]) {
                            added.add((ItemStack) o);
                        }
                        yield new HashMap<Integer, ItemStack>();
                    }
                    default -> null;
                }
        );

        UUID id = UUID.randomUUID();
        RayTraceResult ray = rayHitBlock != null
                ? new RayTraceResult(new Vector(10.5, 64.8, 10.5), rayHitBlock, BlockFace.UP)
                : null;

        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "isSneaking" -> sneaking;
                    case "getWorld" -> mockWorld;
                    case "getLocation" -> new Location(mockWorld, 10, 65, 10);
                    case "rayTraceBlocks" -> ray;
                    case "getInventory" -> inv;
                    case "sendActionBar" -> null;
                    default -> null;
                }
        );
    }

    @Test
    @DisplayName("Wash single dirty plate in water cauldron and decrement cauldron water level")
    void washSinglePlateInCauldron() {
        AtomicInteger cauldronLevel = new AtomicInteger(3);
        AtomicReference<Material> cauldronType = new AtomicReference<>(Material.WATER_CAULDRON);
        Block cauldron = mockCauldron(cauldronLevel, cauldronType);

        StubItemStack heldDirty = makeStack(PlateWashListener.PLATE_DIRTY_KEY, 4);
        AtomicReference<ItemStack> mainHand = new AtomicReference<>(heldDirty);
        List<ItemStack> added = new ArrayList<>();
        Player player = mockPlayer(false, cauldron, mainHand, added);

        PlateWashListener listener = new PlateWashListener(mockItemFactory);
        PlayerInteractEvent event = new PlayerInteractEvent(
                player, Action.RIGHT_CLICK_BLOCK, heldDirty, cauldron, BlockFace.UP, EquipmentSlot.HAND);
        listener.onPlayerInteract(event);

        assertTrue(event.isCancelled());
        assertEquals(2, cauldronLevel.get());
        assertEquals(Material.WATER_CAULDRON, cauldronType.get());
        assertEquals(3, heldDirty.getAmount());
        assertEquals(1, added.size());
        assertEquals(PlateWashListener.PLATE_CLEAN_KEY, ((StubItemStack) added.get(0)).key());
        assertEquals(1, added.get(0).getAmount());
        assertFalse(playedSounds.isEmpty());
        assertTrue(spawnedParticles.contains(Particle.SPLASH));
    }

    @Test
    @DisplayName("Cauldron empties to Material.CAULDRON when last water level is consumed")
    void cauldronEmptiesWhenLevelReachesZero() {
        AtomicInteger cauldronLevel = new AtomicInteger(2);
        AtomicReference<Material> cauldronType = new AtomicReference<>(Material.WATER_CAULDRON);
        Block cauldron = mockCauldron(cauldronLevel, cauldronType);

        StubItemStack heldDirty = makeStack(PlateWashListener.PLATE_DIRTY_KEY, 5);
        AtomicReference<ItemStack> mainHand = new AtomicReference<>(heldDirty);
        List<ItemStack> added = new ArrayList<>();
        Player player = mockPlayer(true, cauldron, mainHand, added);

        PlateWashListener listener = new PlateWashListener(mockItemFactory);
        PlayerInteractEvent event = new PlayerInteractEvent(
                player, Action.RIGHT_CLICK_BLOCK, heldDirty, cauldron, BlockFace.UP, EquipmentSlot.HAND);
        listener.onPlayerInteract(event);

        assertTrue(event.isCancelled());
        assertEquals(Material.CAULDRON, cauldronType.get(), "Cauldron must become empty when all levels are used");
        assertEquals(3, heldDirty.getAmount(), "Only 2 plates should be washed up to cauldron level");
        assertEquals(1, added.size());
        assertEquals(2, added.get(0).getAmount());
    }

    @Test
    @DisplayName("Sneak-right-click on open water washes entire stack and replaces main hand")
    void washFullStackInOpenWater() {
        Block water = mockWaterBlock();
        StubItemStack heldDirty = makeStack(PlateWashListener.PLATE_DIRTY_KEY, 6);
        AtomicReference<ItemStack> mainHand = new AtomicReference<>(heldDirty);
        List<ItemStack> added = new ArrayList<>();
        Player player = mockPlayer(true, water, mainHand, added);

        PlateWashListener listener = new PlateWashListener(mockItemFactory);
        PlayerInteractEvent event = new PlayerInteractEvent(
                player, Action.RIGHT_CLICK_AIR, heldDirty, null, null, EquipmentSlot.HAND);
        listener.onPlayerInteract(event);

        assertTrue(event.isCancelled());
        StubItemStack result = assertInstanceOf(StubItemStack.class, mainHand.get());
        assertEquals(PlateWashListener.PLATE_CLEAN_KEY, result.key());
        assertEquals(6, result.getAmount());
        assertTrue(added.isEmpty());
    }

    @Test
    @DisplayName("Deny plate washing inside protected region")
    void denyWashingWhenProtectionBlocksWaterAction() {
        AtomicInteger cauldronLevel = new AtomicInteger(3);
        AtomicReference<Material> cauldronType = new AtomicReference<>(Material.WATER_CAULDRON);
        Block cauldron = mockCauldron(cauldronLevel, cauldronType);

        StubItemStack heldDirty = makeStack(PlateWashListener.PLATE_DIRTY_KEY, 2);
        AtomicReference<ItemStack> mainHand = new AtomicReference<>(heldDirty);
        List<ItemStack> added = new ArrayList<>();
        Player player = mockPlayer(false, cauldron, mainHand, added);

        ProtectionPort denyWater = (playerId, position, action) -> action != ProtectionAction.WATER;
        PlateWashListener listener = new PlateWashListener(mockItemFactory, null, denyWater);
        PlayerInteractEvent event = new PlayerInteractEvent(
                player, Action.RIGHT_CLICK_BLOCK, heldDirty, cauldron, BlockFace.UP, EquipmentSlot.HAND);
        listener.onPlayerInteract(event);

        assertTrue(event.isCancelled());
        assertEquals(3, cauldronLevel.get());
        assertEquals(2, heldDirty.getAmount());
        assertTrue(added.isEmpty());
    }
}
