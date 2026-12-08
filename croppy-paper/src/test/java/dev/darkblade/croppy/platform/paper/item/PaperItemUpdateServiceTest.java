package dev.darkblade.croppy.platform.paper.item;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.item.ItemMetadataContributor;
import dev.darkblade.croppy.api.item.ItemUpdateOptions;
import dev.darkblade.croppy.api.item.ItemUpdateResult;
import dev.darkblade.croppy.api.item.ItemUpdateStatus;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.core.item.DefaultItemMetadataRegistry;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import dev.darkblade.croppy.core.item.DurabilityMetadataContributor;
import dev.darkblade.croppy.platform.paper.watering.WateringCanMetadataContributor;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class PaperItemUpdateServiceTest {

    private DefaultItemRegistry itemRegistry;
    private DefaultItemMetadataRegistry metadataRegistry;
    private TestableItemFactory itemFactory;
    private PaperItemUpdateService updateService;

    @BeforeEach
    void setUp() {
        itemRegistry = new DefaultItemRegistry();
        metadataRegistry = new DefaultItemMetadataRegistry();
        metadataRegistry.register(new DurabilityMetadataContributor());
        metadataRegistry.register(new WateringCanMetadataContributor(null));
        itemFactory = new TestableItemFactory(itemRegistry, metadataRegistry);
        updateService = new PaperItemUpdateService(null, itemFactory, itemRegistry, metadataRegistry, null);
    }

    @Test
    void skipsVanillaAndUnregisteredItemsSafely() {
        ItemStack vanilla = new TestItemStack(Material.DIAMOND_SWORD, 1, new LinkedHashMap<>(), Map.of(), null);
        var vanillaOutcome = updateService.updateItemStack(vanilla, ItemUpdateOptions.DEFAULT);
        assertEquals(ItemUpdateStatus.SKIPPED_NOT_CROPPY, vanillaOutcome.status());
        assertSame(vanilla, vanillaOutcome.resultStack());

        Map<NamespacedKey, Object> orphanPdc = new LinkedHashMap<>();
        orphanPdc.put(new NamespacedKey("croppy", "item_id"), "removed_addon:ghost_item");
        ItemStack orphan = new TestItemStack(Material.PAPER, 1, orphanPdc, Map.of(), null);
        var orphanOutcome = updateService.updateItemStack(orphan, ItemUpdateOptions.DEFAULT);
        assertEquals(ItemUpdateStatus.SKIPPED_UNREGISTERED, orphanOutcome.status());
        assertSame(orphan, orphanOutcome.resultStack());
    }

    @Test
    void updatesDefinitionAndPreservesQualityContributorVanillaAndForeignPdc() {
        metadataRegistry.register(new ItemMetadataContributor() {
            @Override
            public Key getKey() {
                return Key.of("brewery", "batch_metadata");
            }

            @Override
            public boolean supports(StoredItem item) {
                return item.properties().containsKey("batch_id");
            }

            @Override
            public Map<String, String> serializeMetadata(StoredItem item) {
                return Map.of(
                        "brewery:batch_id", String.valueOf(item.properties().get("batch_id")),
                        "brewery:aging_tier", String.valueOf(item.properties().get("aging_tier"))
                );
            }

            @Override
            public Map<String, Object> deserializeMetadata(Key itemKey, Map<String, String> pdcTags) {
                if (!pdcTags.containsKey("brewery:batch_id")) return Map.of();
                return Map.of(
                        "batch_id", pdcTags.get("brewery:batch_id"),
                        "aging_tier", pdcTags.getOrDefault("brewery:aging_tier", "vintage")
                );
            }

            @Override
            public List<String> formatLore(StoredItem item) {
                return List.of("<gold>Aging: " + item.properties().get("aging_tier") + "</gold>");
            }
        });

        Key bottleKey = Key.of("brewery", "small_bottle");
        itemRegistry.register(new ItemDefinition(
                bottleKey,
                "beverages",
                "minecraft:glass_bottle",
                0,
                Key.of("brewery", "item/wine_small"),
                "<gold>Updated Wine Bottle</gold>",
                List.of("<gray>Updated base lore</gray>"),
                Map.of("croppy:static_tag", "v2")
        ));

        Map<NamespacedKey, Object> oldPdc = new LinkedHashMap<>();
        oldPdc.put(new NamespacedKey("croppy", "item_id"), "brewery:small_bottle");
        oldPdc.put(new NamespacedKey("croppy", "category"), "beverages");
        oldPdc.put(new NamespacedKey("croppy", "quality"), 3);
        oldPdc.put(new NamespacedKey("croppy", "durability"), 14);
        oldPdc.put(new NamespacedKey("brewery", "batch_id"), "batch-uuid-123");
        oldPdc.put(new NamespacedKey("brewery", "aging_tier"), "vintage");
        oldPdc.put(new NamespacedKey("otherplugin", "soulbound"), (byte) 1);
        oldPdc.put(new NamespacedKey("otherplugin", "shop_id"), 77);

        TestItemStack oldStack = new TestItemStack(Material.PAPER, 2, oldPdc, Map.of(), 5);

        var outcome = updateService.updateItemStack(oldStack, ItemUpdateOptions.DEFAULT);
        assertEquals(ItemUpdateStatus.UPDATED, outcome.status());
        ItemStack rebuilt = outcome.resultStack();
        assertNotNull(rebuilt);
        assertEquals(Material.GLASS_BOTTLE, rebuilt.getType());
        assertEquals(2, rebuilt.getAmount());

        PersistentDataContainer newPdc = rebuilt.getItemMeta().getPersistentDataContainer();
        assertEquals("brewery:small_bottle", newPdc.get(new NamespacedKey("croppy", "item_id"), PersistentDataType.STRING));
        assertEquals("v2", newPdc.get(new NamespacedKey("croppy", "static_tag"), PersistentDataType.STRING));
        assertEquals(3, newPdc.get(new NamespacedKey("croppy", "quality"), PersistentDataType.INTEGER));
        assertEquals(14, newPdc.get(new NamespacedKey("croppy", "durability"), PersistentDataType.INTEGER));
        assertEquals("batch-uuid-123", newPdc.get(new NamespacedKey("brewery", "batch_id"), PersistentDataType.STRING));
        assertEquals("vintage", newPdc.get(new NamespacedKey("brewery", "aging_tier"), PersistentDataType.STRING));
        assertEquals((byte) 1, newPdc.get(new NamespacedKey("otherplugin", "soulbound"), PersistentDataType.BYTE));
        assertEquals(77, newPdc.get(new NamespacedKey("otherplugin", "shop_id"), PersistentDataType.INTEGER));
    }

    @Test
    void updatesPlayerInventoryRespectingFilterAndHandOnly() {
        Key tomatoKey = Key.of("croppy", "tomato");
        itemRegistry.register(new ItemDefinition(
                tomatoKey, "ingredients", "minecraft:apple", 0, "<red>Tomato v2</red>", List.of(), Map.of()
        ));

        Map<NamespacedKey, Object> tomatoPdc = new LinkedHashMap<>();
        tomatoPdc.put(new NamespacedKey("croppy", "item_id"), "croppy:tomato");
        ItemStack heldTomato = new TestItemStack(Material.PAPER, 3, tomatoPdc, Map.of(), null);
        ItemStack offhandTomato = new TestItemStack(Material.PAPER, 1, new LinkedHashMap<>(tomatoPdc), Map.of(), null);
        ItemStack vanillaStick = new TestItemStack(Material.STICK, 1, new LinkedHashMap<>(), Map.of(), null);

        ItemStack[] slots = new ItemStack[41];
        slots[0] = heldTomato;
        slots[5] = vanillaStick;
        slots[40] = offhandTomato;

        PlayerInventory inv = (PlayerInventory) Proxy.newProxyInstance(
                PlayerInventory.class.getClassLoader(),
                new Class<?>[]{PlayerInventory.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getSize" -> slots.length;
                    case "getHeldItemSlot" -> 0;
                    case "getItem" -> slots[(int) args[0]];
                    case "setItem" -> {
                        slots[(int) args[0]] = (ItemStack) args[1];
                        yield null;
                    }
                    default -> null;
                }
        );

        Player player = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> "getInventory".equals(method.getName()) ? inv : null
        );

        // Hand-only updates only slot 0
        ItemUpdateResult handRes = updateService.updatePlayerInventory(player, k -> true, true, ItemUpdateOptions.DEFAULT);
        assertEquals(1, handRes.updated());
        assertEquals(Material.APPLE, slots[0].getType());
        assertEquals(Material.PAPER, slots[40].getType());

        // Full inventory scan updates offhand too and skips vanilla stick
        ItemUpdateResult fullRes = updateService.updatePlayerInventory(player, k -> true, false, ItemUpdateOptions.DEFAULT);
        assertEquals(1, fullRes.updated());
        assertEquals(1, fullRes.skippedNotCroppy());
        assertEquals(Material.APPLE, slots[40].getType());
    }

    private static class TestableItemFactory extends ItemFactory {
        TestableItemFactory(DefaultItemRegistry registry, DefaultItemMetadataRegistry metaReg) {
            super(null, registry, metaReg, null);
        }

        @Override
        public ItemStack createItemStack(ItemDefinition definition, int amount, int quality) {
            Material mat = Material.matchMaterial(definition.materialKey().replace("minecraft:", "").toUpperCase(Locale.ROOT));
            if (mat == null) mat = Material.PAPER;
            TestItemStack stack = new TestItemStack(mat, Math.max(1, amount), new LinkedHashMap<>(), new LinkedHashMap<>(), null);
            applyToMeta(stack.getItemMeta(), definition, quality);
            return stack;
        }
    }

    @SuppressWarnings("unchecked")
    private static class TestItemStack extends ItemStack {
        private final Material material;
        private int amount;
        private final Map<NamespacedKey, Object> pdcStore;
        private final Map<Enchantment, Integer> enchants;
        private ItemMeta meta;

        TestItemStack(Material material, int amount, Map<NamespacedKey, Object> pdcStore,
                      Map<Enchantment, Integer> initialEnchants, Integer initialDamage) {
            this.material = material;
            this.amount = amount;
            this.pdcStore = pdcStore;
            this.enchants = new LinkedHashMap<>(initialEnchants);
            this.meta = createMetaProxy(pdcStore, this.enchants, initialDamage);
        }

        @Override
        public Material getType() {
            return material;
        }

        @Override
        public int getAmount() {
            return amount;
        }

        @Override
        public void setAmount(int amount) {
            this.amount = amount;
        }

        @Override
        public boolean hasItemMeta() {
            return meta != null;
        }

        @Override
        public ItemMeta getItemMeta() {
            return meta;
        }

        @Override
        public boolean setItemMeta(ItemMeta itemMeta) {
            this.meta = itemMeta;
            return true;
        }

        @Override
        public void addUnsafeEnchantments(Map<Enchantment, Integer> enchantments) {
            this.enchants.putAll(enchantments);
        }

        @Override
        public int getEnchantmentLevel(Enchantment ench) {
            return this.enchants.getOrDefault(ench, 0);
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof TestItemStack other)) return false;
            return this.material == other.material
                    && this.amount == other.amount
                    && this.pdcStore.equals(other.pdcStore)
                    && this.enchants.equals(other.enchants);
        }

        private static ItemMeta createMetaProxy(Map<NamespacedKey, Object> pdcStore,
                                                Map<Enchantment, Integer> enchants,
                                                Integer initialDamage) {
            PersistentDataContainer pdc = (PersistentDataContainer) Proxy.newProxyInstance(
                    PersistentDataContainer.class.getClassLoader(),
                    new Class<?>[]{PersistentDataContainer.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "set" -> {
                            pdcStore.put((NamespacedKey) args[0], args[2]);
                            yield null;
                        }
                        case "get" -> {
                            Object v = pdcStore.get(args[0]);
                            PersistentDataType<?, ?> type = (PersistentDataType<?, ?>) args[1];
                            yield (v != null && type.getComplexType().isInstance(v)) ? v : null;
                        }
                        case "has" -> {
                            Object v = pdcStore.get(args[0]);
                            if (args.length == 1) yield v != null;
                            PersistentDataType<?, ?> type = (PersistentDataType<?, ?>) args[1];
                            yield v != null && type.getComplexType().isInstance(v);
                        }
                        case "getKeys" -> pdcStore.keySet();
                        default -> null;
                    }
            );
            final Component[] displayName = new Component[]{null};
            final List<Component>[] lore = new List[]{null};
            final Integer[] damage = new Integer[]{initialDamage};
            final NamespacedKey[] itemModel = new NamespacedKey[]{null};

            return (ItemMeta) Proxy.newProxyInstance(
                    ItemMeta.class.getClassLoader(),
                    new Class<?>[]{ItemMeta.class, Damageable.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getPersistentDataContainer" -> pdc;
                        case "getEnchants" -> enchants;
                        case "hasDamage" -> damage[0] != null && damage[0] > 0;
                        case "getDamage" -> damage[0] != null ? damage[0] : 0;
                        case "setDamage" -> {
                            damage[0] = (Integer) args[0];
                            yield null;
                        }
                        case "displayName" -> {
                            if (args != null && args.length == 1) {
                                displayName[0] = (Component) args[0];
                                yield null;
                            }
                            yield displayName[0];
                        }
                        case "lore" -> {
                            if (args != null && args.length == 1) {
                                lore[0] = (List<Component>) args[0];
                                yield null;
                            }
                            yield lore[0];
                        }
                        case "setItemModel" -> {
                            itemModel[0] = (NamespacedKey) args[0];
                            yield null;
                        }
                        case "getItemModel" -> itemModel[0];
                        default -> null;
                    }
            );
        }
    }
}
