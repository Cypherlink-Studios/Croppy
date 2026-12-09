package dev.darkblade.croppy.platform.paper.item;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ItemFactoryTest {

    private DefaultItemRegistry registry;
    private ItemFactory itemFactory;

    @BeforeEach
    void setUp() {
        registry = new DefaultItemRegistry();
        itemFactory = new ItemFactory(null, registry);
    }

    @Test
    @DisplayName("Verify NamespacedKey creation and ItemDefinition integration")
    void testItemDefinitionIntegration() {
        ItemDefinition def = new ItemDefinition(
                Key.of("croppy", "growth_fertilizer"),
                "fertilizers",
                "minecraft:bone_meal",
                101,
                "<green>Growth Fertilizer</green>",
                List.of("<gray>Growth booster</gray>"),
                Map.of("speed_multiplier", "1.25")
        );
        registry.register(def);

        assertEquals(1, registry.size());
        assertEquals("fertilizers", registry.get(Key.of("croppy", "growth_fertilizer")).get().category());

        NamespacedKey itemIdKey = new NamespacedKey("croppy", "item_id");
        NamespacedKey categoryKey = new NamespacedKey("croppy", "category");
        assertEquals("croppy:item_id", itemIdKey.toString());
        assertEquals("croppy:category", categoryKey.toString());
        assertEquals(itemIdKey, itemFactory.getItemIdKey());
        assertEquals(categoryKey, itemFactory.getCategoryKey());
    }

    @Test
    @DisplayName("applyToMeta sets both customModelData and native itemModel when present")
    void testApplyToMetaWithBothCmdAndItemModel() {
        ItemDefinition def = new ItemDefinition(
                Key.of("croppy", "copper_can"),
                "watering_cans",
                "minecraft:copper_ingot",
                2002,
                Key.of("croppy", "copper_can"),
                "<red>Copper Can</red>",
                List.of("<gray>Watering can</gray>"),
                Map.of("capacity", "40")
        );

        AtomicInteger cmdSet = new AtomicInteger(-1);
        AtomicReference<NamespacedKey> itemModelSet = new AtomicReference<>();
        AtomicReference<Component> nameSet = new AtomicReference<>();
        AtomicReference<List<Component>> loreSet = new AtomicReference<>();
        Map<NamespacedKey, Object> pdcMap = new HashMap<>();

        ItemMeta metaProxy = createMockItemMeta(cmdSet, itemModelSet, nameSet, loreSet, pdcMap);

        itemFactory.applyToMeta(metaProxy, def);

        assertEquals(2002, cmdSet.get(), "Custom model data should be applied");
        assertNotNull(itemModelSet.get(), "Item model should be applied");
        assertEquals(new NamespacedKey("croppy", "copper_can"), itemModelSet.get());
        assertNotNull(nameSet.get(), "Display name should be set");
        assertNotNull(loreSet.get(), "Lore should be set");
        assertEquals(1, loreSet.get().size());
        assertEquals("croppy:copper_can", pdcMap.get(new NamespacedKey("croppy", "item_id")));
        assertEquals("watering_cans", pdcMap.get(new NamespacedKey("croppy", "category")));
        assertEquals("40", pdcMap.get(new NamespacedKey("croppy", "capacity")));
    }

    @Test
    @DisplayName("applyToMeta does not set itemModel when null on definition")
    void testApplyToMetaWithoutItemModel() {
        ItemDefinition def = new ItemDefinition(
                Key.of("croppy", "growth_fertilizer"),
                "fertilizers",
                "minecraft:bone_meal",
                101,
                "<green>Growth Fertilizer</green>",
                List.of("<gray>Growth booster</gray>"),
                Map.of()
        );

        AtomicInteger cmdSet = new AtomicInteger(-1);
        AtomicReference<NamespacedKey> itemModelSet = new AtomicReference<>();
        Map<NamespacedKey, Object> pdcMap = new HashMap<>();

        ItemMeta metaProxy = createMockItemMeta(cmdSet, itemModelSet, new AtomicReference<>(), new AtomicReference<>(), pdcMap);

        itemFactory.applyToMeta(metaProxy, def);

        assertEquals(101, cmdSet.get());
        assertNull(itemModelSet.get(), "Item model should NOT be set when null");
    }

    @Test
    @DisplayName("applyToMeta sets only itemModel when customModelData is 0")
    void testApplyToMetaWithOnlyItemModel() {
        ItemDefinition def = new ItemDefinition(
                Key.of("croppy", "modern_crop"),
                "crops",
                "minecraft:wheat",
                0,
                Key.of("croppy", "modern_crop"),
                "Modern Crop",
                List.of(),
                Map.of()
        );

        AtomicInteger cmdSet = new AtomicInteger(-1);
        AtomicReference<NamespacedKey> itemModelSet = new AtomicReference<>();
        Map<NamespacedKey, Object> pdcMap = new HashMap<>();

        ItemMeta metaProxy = createMockItemMeta(cmdSet, itemModelSet, new AtomicReference<>(), new AtomicReference<>(), pdcMap);

        itemFactory.applyToMeta(metaProxy, def);

        assertEquals(-1, cmdSet.get(), "Custom model data should NOT be set when 0");
        assertNotNull(itemModelSet.get(), "Item model should be set");
        assertEquals(new NamespacedKey("croppy", "modern_crop"), itemModelSet.get());
    }

    @Test
    @DisplayName("createBukkitItem cleanly routes vanilla items without altering metadata")
    void testCreateBukkitItemVanillaUntouched() {
        AtomicReference<Material> vanillaMaterialCreated = new AtomicReference<>();
        AtomicInteger vanillaAmountCreated = new AtomicInteger();
        AtomicReference<ItemDefinition> customDefCreated = new AtomicReference<>();

        ItemFactory testFactory = new ItemFactory(null, null, registry) {
            @Override
            public ItemStack createItemStack(ItemDefinition definition, int amount) {
                customDefCreated.set(definition);
                return null;
            }

            @Override
            public ItemStack createRawVanillaItemStack(Material material, int amount) {
                vanillaMaterialCreated.set(material);
                vanillaAmountCreated.set(amount);
                return null;
            }
        };

        dev.darkblade.croppy.api.station.StoredItem stored = dev.darkblade.croppy.api.station.StoredItem.of(Key.of("minecraft", "apple"), 5);
        testFactory.createBukkitItem(stored);

        // Vanilla item must route straight to createRawVanillaItemStack with Material.APPLE and amount 5
        assertEquals(Material.APPLE, vanillaMaterialCreated.get());
        assertEquals(5, vanillaAmountCreated.get());
        assertNull(customDefCreated.get(), "Vanilla item must never be wrapped in a synthetic ItemDefinition");
    }

    @Test
    @DisplayName("createBukkitItem resolves custom registered item with definition")
    void testCreateBukkitItemCustomRegistered() {
        ItemDefinition customDef = new ItemDefinition(
                Key.of("croppy", "grape_wine"),
                "artisan",
                "minecraft:potion",
                501,
                "<purple>Grape Wine</purple>",
                List.of("<gray>Fine vintage</gray>"),
                Map.of("quality", "gold")
        );
        registry.register(customDef);

        AtomicReference<ItemDefinition> customDefCreated = new AtomicReference<>();
        AtomicInteger customAmountCreated = new AtomicInteger();
        AtomicReference<Material> vanillaMaterialCreated = new AtomicReference<>();

        ItemFactory testFactory = new ItemFactory(null, null, registry) {
            @Override
            public ItemStack createItemStack(ItemDefinition definition, int amount) {
                customDefCreated.set(definition);
                customAmountCreated.set(amount);
                return null;
            }

            @Override
            public ItemStack createRawVanillaItemStack(Material material, int amount) {
                vanillaMaterialCreated.set(material);
                return null;
            }
        };

        dev.darkblade.croppy.api.station.StoredItem stored = dev.darkblade.croppy.api.station.StoredItem.of(Key.of("croppy", "grape_wine"), 2);
        testFactory.createBukkitItem(stored);

        assertEquals(customDef, customDefCreated.get());
        assertEquals(2, customAmountCreated.get());
        assertNull(vanillaMaterialCreated.get());
    }

    @Test
    @DisplayName("resolveItemStack correctly resolves custom registered items")
    void testResolveItemStackCustom() {
        ItemDefinition grapesDef = new ItemDefinition(
                Key.of("croppy", "grapes"),
                "ingredients",
                "minecraft:sweet_berries",
                1001,
                "<purple>Sweet Grapes</purple>",
                List.of("<gray>Fresh grapes</gray>"),
                Map.of()
        );
        registry.register(grapesDef);

        AtomicReference<ItemDefinition> customDefCalled = new AtomicReference<>();
        AtomicInteger customAmountCalled = new AtomicInteger();

        ItemFactory testFactory = new ItemFactory(null, null, registry) {
            @Override
            public ItemStack createItemStack(ItemDefinition definition, int amount) {
                customDefCalled.set(definition);
                customAmountCalled.set(amount);
                return null;
            }
        };

        testFactory.resolveItemStack("croppy:grapes", 3);
        assertEquals(grapesDef, customDefCalled.get());
        assertEquals(3, customAmountCalled.get());
    }

    @Test
    @DisplayName("resolveItemStack cleanly resolves vanilla materials")
    void testResolveItemStackVanilla() {
        AtomicReference<Material> vanillaMaterialCalled = new AtomicReference<>();
        AtomicInteger vanillaAmountCalled = new AtomicInteger();

        ItemFactory testFactory = new ItemFactory(null, null, registry) {
            @Override
            public ItemStack createRawVanillaItemStack(Material material, int amount) {
                vanillaMaterialCalled.set(material);
                vanillaAmountCalled.set(amount);
                return null;
            }
        };

        testFactory.resolveItemStack("minecraft:oak_fence", 2);
        assertEquals(Material.OAK_FENCE, vanillaMaterialCalled.get());
        assertEquals(2, vanillaAmountCalled.get());

        testFactory.resolveItemStack("wheat", 4);
        assertEquals(Material.WHEAT, vanillaMaterialCalled.get());
        assertEquals(4, vanillaAmountCalled.get());
    }

    @Test
    @DisplayName("resolveItemStack returns empty for invalid, unknown, or non-positive arguments")
    void testResolveItemStackEdgeCases() {
        ItemFactory testFactory = new ItemFactory(null, null, registry) {
            @Override
            public ItemStack createItemStack(ItemDefinition definition, int amount) {
                return null;
            }

            @Override
            public ItemStack createRawVanillaItemStack(Material material, int amount) {
                return null;
            }
        };

        assertTrue(testFactory.resolveItemStack(null, 1).isEmpty());
        assertTrue(testFactory.resolveItemStack("", 1).isEmpty());
        assertTrue(testFactory.resolveItemStack("   ", 1).isEmpty());
        assertTrue(testFactory.resolveItemStack("croppy:grapes", 0).isEmpty());
        assertTrue(testFactory.resolveItemStack("croppy:grapes", -2).isEmpty());
        assertTrue(testFactory.resolveItemStack("croppy:nonexistent_item_xyz", 1).isEmpty());
        assertTrue(testFactory.resolveItemStack("not_a_valid_material_12345", 1).isEmpty());
        assertTrue(testFactory.resolveItemStack("minecraft:air", 1).isEmpty());
        assertTrue(testFactory.resolveItemStack("air", 1).isEmpty());
    }

    @Test
    @DisplayName("resolveBase64Texture handles raw base64, Mojang URLs, and hash formats")
    void testResolveBase64TextureFormats() {
        String base64 = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTIzIn19fQ==";
        assertEquals(base64, itemFactory.resolveBase64Texture(base64));

        String url = "http://textures.minecraft.net/texture/abcdef123456";
        String encodedUrl = itemFactory.resolveBase64Texture(url);
        assertNotNull(encodedUrl);
        String decodedUrl = new String(Base64.getDecoder().decode(encodedUrl), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(decodedUrl.contains("http://textures.minecraft.net/texture/abcdef123456"));

        String hash = "1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef";
        String encodedHash = itemFactory.resolveBase64Texture(hash);
        assertNotNull(encodedHash);
        String decodedHash = new String(Base64.getDecoder().decode(encodedHash), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(decodedHash.contains("http://textures.minecraft.net/texture/" + hash));
    }

    @Test
    @DisplayName("createProfileFromTexture generates deterministic UUID and textures property via server")
    void testCreateProfileFromTexture() {
        AtomicReference<UUID> profileUuid = new AtomicReference<>();
        List<ProfileProperty> capturedProps = new ArrayList<>();

        Server mockServer = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> {
                    if ("createProfile".equals(method.getName())) {
                        UUID uuid = (UUID) args[0];
                        profileUuid.set(uuid);
                        return Proxy.newProxyInstance(
                                PlayerProfile.class.getClassLoader(),
                                new Class<?>[]{PlayerProfile.class},
                                (pProxy, pMethod, pArgs) -> {
                                    if ("getId".equals(pMethod.getName())) return uuid;
                                    if ("setProperty".equals(pMethod.getName())) {
                                        capturedProps.add((ProfileProperty) pArgs[0]);
                                        return null;
                                    }
                                    if ("getProperties".equals(pMethod.getName())) return Set.copyOf(capturedProps);
                                    return null;
                                }
                        );
                    }
                    return null;
                }
        );

        ItemFactory testFactory = new ItemFactory(null, mockServer, registry);
        String base64 = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTk5In19fQ==";
        PlayerProfile profile = testFactory.createProfileFromTexture(base64);

        assertNotNull(profile);
        UUID expectedUuid = UUID.nameUUIDFromBytes(base64.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(expectedUuid, profileUuid.get());

        boolean hasTextureProp = capturedProps.stream()
                .anyMatch(p -> "textures".equals(p.getName()) && base64.equals(p.getValue()));
        assertTrue(hasTextureProp, "PlayerProfile must contain 'textures' property with base64 payload");
    }

    @Test
    @DisplayName("applyStoredMetadataToMeta applies contributor itemModel, displayName, PDC tags, and lore")
    void testApplyStoredMetadataContributorOverrides() {
        dev.darkblade.croppy.core.item.DefaultItemMetadataRegistry metaRegistry =
                new dev.darkblade.croppy.core.item.DefaultItemMetadataRegistry();
        metaRegistry.register(new dev.darkblade.croppy.api.item.ItemMetadataContributor() {
            @Override
            public Key getKey() {
                return Key.of("brewery", "test_contributor");
            }

            @Override
            public boolean supports(dev.darkblade.croppy.api.station.StoredItem item) {
                return item.properties().containsKey("beverage");
            }

            @Override
            public Optional<Key> resolveItemModel(dev.darkblade.croppy.api.station.StoredItem item) {
                return Optional.of(Key.of("brewery", "item/apple_cider_small"));
            }

            @Override
            public Optional<String> resolveDisplayName(dev.darkblade.croppy.api.station.StoredItem item) {
                return Optional.of("<gold>Artisanal Apple Cider</gold>");
            }

            @Override
            public Map<String, String> serializeMetadata(dev.darkblade.croppy.api.station.StoredItem item) {
                return Map.of("brewery:beverage_key", "brewery:apple_cider");
            }

            @Override
            public List<String> formatLore(dev.darkblade.croppy.api.station.StoredItem item) {
                return List.of("<gray>Volume: <aqua>250 mL</aqua></gray>");
            }
        });

        ItemFactory factoryWithContributors = new ItemFactory(null, registry, metaRegistry,
                dev.darkblade.croppy.api.logging.NoOpCroppyLogger.INSTANCE);

        AtomicInteger cmdSet = new AtomicInteger(-1);
        AtomicReference<NamespacedKey> itemModelSet = new AtomicReference<>();
        AtomicReference<Component> nameSet = new AtomicReference<>();
        AtomicReference<List<Component>> loreSet = new AtomicReference<>();
        Map<NamespacedKey, Object> pdcMap = new HashMap<>();

        ItemMeta metaProxy = createMockItemMeta(cmdSet, itemModelSet, nameSet, loreSet, pdcMap);
        dev.darkblade.croppy.api.station.StoredItem stored = new dev.darkblade.croppy.api.station.StoredItem(
                Key.of("brewery", "small_bottle"), 1, 2, Map.of("beverage", "apple_cider"));

        factoryWithContributors.applyStoredMetadataToMeta(metaProxy, stored);

        assertEquals(new NamespacedKey("brewery", "item/apple_cider_small"), itemModelSet.get());
        assertNotNull(nameSet.get());
        assertNotNull(loreSet.get());
        assertEquals(1, loreSet.get().size());
        assertEquals(2, pdcMap.get(new NamespacedKey("croppy", "quality")));
        assertEquals("brewery:apple_cider", pdcMap.get(new NamespacedKey("brewery", "beverage_key")));
    }

    @Test
    @DisplayName("applyToMeta appends opt-in auto-lore scaled by quality when enabled")
    void testAutoLoreFormattingAndToggle() {
        var props = new dev.darkblade.croppy.api.item.ConsumableProperties(
                new dev.darkblade.croppy.api.item.FoodProperties(
                        4, 2.0f, true, new dev.darkblade.croppy.api.item.QualityScaling(0.25, 0.25, 0.2)),
                1.2f,
                dev.darkblade.croppy.api.item.UseAnimation.DRINK,
                null,
                true,
                null,
                null,
                List.of(new dev.darkblade.croppy.api.item.ConsumeEffectSpec(
                        Key.of("croppy", "potion"), 1.0, 1, null, Map.of("effect", "minecraft:speed")))
        );
        ItemDefinition def = new ItemDefinition(
                Key.of("croppy", "test_drink"), "drinks", "POTION", 0,
                null, null, "<gold>Drink</gold>", List.of("<gray>Base lore</gray>"), Map.of(), props
        );

        AtomicReference<List<Component>> disabledLore = new AtomicReference<>();
        itemFactory.setAutoLoreEnabled(false);
        itemFactory.applyToMeta(createMockItemMeta(new AtomicInteger(), new AtomicReference<>(), new AtomicReference<>(), disabledLore, new HashMap<>()), def, 2);
        assertEquals(1, disabledLore.get().size());

        AtomicReference<List<Component>> enabledLore = new AtomicReference<>();
        itemFactory.setAutoLoreEnabled(true);
        itemFactory.applyToMeta(createMockItemMeta(new AtomicInteger(), new AtomicReference<>(), new AtomicReference<>(), enabledLore, new HashMap<>()), def, 2);
        assertEquals(3, enabledLore.get().size());
        String nutritionPlain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(enabledLore.get().get(1));
        assertTrue(nutritionPlain.contains("6"), "Gold quality (2) should scale base hunger 4 -> 6: " + nutritionPlain);
    }

    @Test
    @DisplayName("createBukkitItem resolves dynamic ConsumableProperties from ItemMetadataContributor")
    void testCreateBukkitItemDynamicContributorConsumableProperties() {
        var metaRegistry = new dev.darkblade.croppy.core.item.DefaultItemMetadataRegistry();
        var dynamicProps = new dev.darkblade.croppy.api.item.ConsumableProperties(
                new dev.darkblade.croppy.api.item.FoodProperties(
                        3, 2.4f, true, new dev.darkblade.croppy.api.item.QualityScaling(0.15, 0.15, 0.25)),
                1.6f,
                dev.darkblade.croppy.api.item.UseAnimation.DRINK,
                null,
                false,
                Key.of("brewery", "small_bottle"),
                null,
                List.of()
        );
        metaRegistry.register(new dev.darkblade.croppy.api.item.ItemMetadataContributor() {
            @Override public Key getKey() { return Key.of("brewery", "test_consumables"); }
            @Override public boolean supports(dev.darkblade.croppy.api.station.StoredItem item) {
                return item.properties().containsKey("batch_id");
            }
            @Override public Optional<dev.darkblade.croppy.api.item.ConsumableProperties> resolveConsumableProperties(
                    dev.darkblade.croppy.api.station.StoredItem item) {
                return Optional.of(dynamicProps);
            }
        });

        ItemDefinition emptyBottleDef = new ItemDefinition(
                Key.of("brewery", "small_bottle"), "containers", "minecraft:glass_bottle", 0,
                Key.of("brewery", "item/small_bottle"), null, "<white>Small Bottle</white>", List.of(), Map.of(), null
        );
        registry.register(emptyBottleDef);

        List<dev.darkblade.croppy.api.item.ConsumableProperties> appliedProps = new ArrayList<>();
        List<Key> appliedGroups = new ArrayList<>();
        List<Integer> appliedQualities = new ArrayList<>();

        ItemFactory testFactory = new ItemFactory(null, null, registry, metaRegistry,
                dev.darkblade.croppy.api.logging.NoOpCroppyLogger.INSTANCE) {
            @Override
            public ItemStack createItemStack(ItemDefinition definition, int amount, int quality) {
                return new ItemStack() {
                    @Override
                    public ItemMeta getItemMeta() {
                        return null;
                    }
                };
            }

            @Override
            public void applyConsumableDataComponents(
                    ItemStack item,
                    dev.darkblade.croppy.api.item.ConsumableProperties props,
                    Key fallbackCooldownGroup,
                    int quality
            ) {
                appliedProps.add(props);
                appliedGroups.add(fallbackCooldownGroup);
                appliedQualities.add(quality);
            }
        };

        // 1. Filled container (even at quality 0) receives contributor's dynamic ConsumableProperties
        var filledStored = new dev.darkblade.croppy.api.station.StoredItem(
                Key.of("brewery", "small_bottle"), 1, 0, Map.of("batch_id", "abc"));
        testFactory.createBukkitItem(filledStored);
        assertEquals(1, appliedProps.size());
        assertSame(dynamicProps, appliedProps.get(0));
        assertEquals(Key.of("brewery", "small_bottle"), appliedGroups.get(0));
        assertEquals(0, appliedQualities.get(0));

        // 2. Empty container without batch metadata receives NO consumable properties
        appliedProps.clear();
        appliedGroups.clear();
        appliedQualities.clear();
        var emptyStored = dev.darkblade.croppy.api.station.StoredItem.of(Key.of("brewery", "small_bottle"), 1);
        testFactory.createBukkitItem(emptyStored);
        assertTrue(appliedProps.isEmpty(), "Empty container must not receive FOOD or CONSUMABLE components");

        // 3. Static ItemDefinition consumable still applies with quality scaling when no contributor overrides it
        var staticProps = new dev.darkblade.croppy.api.item.ConsumableProperties(
                new dev.darkblade.croppy.api.item.FoodProperties(2, 1.0f),
                1.0f, dev.darkblade.croppy.api.item.UseAnimation.EAT, null, true, null, null, List.of());
        ItemDefinition staticDef = new ItemDefinition(
                Key.of("croppy", "berry_tart"), "food", "minecraft:cookie", 0,
                null, null, "<gold>Berry Tart</gold>", List.of(), Map.of(), staticProps);
        registry.register(staticDef);

        var staticStored = new dev.darkblade.croppy.api.station.StoredItem(
                Key.of("croppy", "berry_tart"), 1, 2, Map.of());
        testFactory.createBukkitItem(staticStored);
        assertEquals(1, appliedProps.size());
        assertSame(staticProps, appliedProps.get(0));
        assertEquals(Key.of("croppy", "berry_tart"), appliedGroups.get(0));
        assertEquals(2, appliedQualities.get(0));
    }

    @Test
    @DisplayName("createBukkitItem applies contributor resolveMaxStackSize clamped to [1, 99] and skips when absent")
    void testCreateBukkitItemDynamicMaxStackSize() {
        var metaRegistry = new dev.darkblade.croppy.core.item.DefaultItemMetadataRegistry();
        metaRegistry.register(new dev.darkblade.croppy.api.item.ItemMetadataContributor() {
            @Override public Key getKey() { return Key.of("brewery", "stack_size_test"); }
            @Override public boolean supports(dev.darkblade.croppy.api.station.StoredItem item) {
                return item.properties().containsKey("max_stack_override");
            }
            @Override public Optional<Integer> resolveMaxStackSize(dev.darkblade.croppy.api.station.StoredItem item) {
                return Optional.of((Integer) item.properties().get("max_stack_override"));
            }
        });

        ItemDefinition bottleDef = new ItemDefinition(
                Key.of("brewery", "small_bottle"), "containers", "minecraft:glass_bottle", 0,
                null, null, "<white>Small Bottle</white>", List.of(), Map.of(), null
        );
        registry.register(bottleDef);

        List<Integer> appliedMaxStacks = new ArrayList<>();
        ItemFactory testFactory = new ItemFactory(null, null, registry, metaRegistry,
                dev.darkblade.croppy.api.logging.NoOpCroppyLogger.INSTANCE) {
            @Override
            public ItemStack createItemStack(ItemDefinition definition, int amount, int quality) {
                return new ItemStack() {
                    @Override public ItemMeta getItemMeta() { return null; }
                };
            }

            @Override
            public void applyMaxStackSizeComponent(ItemStack item, int maxStackSize) {
                appliedMaxStacks.add(maxStackSize);
            }
        };

        testFactory.createBukkitItem(new dev.darkblade.croppy.api.station.StoredItem(
                Key.of("brewery", "small_bottle"), 1, 0, Map.of("max_stack_override", 1)));
        testFactory.createBukkitItem(new dev.darkblade.croppy.api.station.StoredItem(
                Key.of("brewery", "small_bottle"), 1, 0, Map.of("max_stack_override", 250)));
        testFactory.createBukkitItem(new dev.darkblade.croppy.api.station.StoredItem(
                Key.of("brewery", "small_bottle"), 1, 0, Map.of()));

        assertEquals(List.of(1, 99), appliedMaxStacks);
    }

    @Test
    @DisplayName("resolveMaxStackSize honors contributor overrides, custom ItemDefinition material, and vanilla limits")
    void testResolveMaxStackSize() {
        var metaRegistry = new dev.darkblade.croppy.core.item.DefaultItemMetadataRegistry();
        metaRegistry.register(new dev.darkblade.croppy.api.item.ItemMetadataContributor() {
            @Override public Key getKey() { return Key.of("brewery", "stack_resolver_test"); }
            @Override public boolean supports(dev.darkblade.croppy.api.station.StoredItem item) {
                return item.properties().containsKey("brewery_batch_id");
            }
            @Override public Optional<Integer> resolveMaxStackSize(dev.darkblade.croppy.api.station.StoredItem item) {
                return Optional.of(1);
            }
        });
        registry.register(new ItemDefinition(
                Key.of("brewery", "small_bottle"), "containers", "minecraft:paper", 0,
                null, null, "<white>Small Bottle</white>", List.of(), Map.of(), null));
        registry.register(new ItemDefinition(
                Key.of("croppy", "vegetable_stew"), "ingredients", "MUSHROOM_STEW", 0,
                null, null, "<white>Stew</white>", List.of(), Map.of(), null));

        ItemFactory factory = new ItemFactory(null, null, registry, metaRegistry,
                dev.darkblade.croppy.api.logging.NoOpCroppyLogger.INSTANCE);

        assertEquals(1, factory.resolveMaxStackSize(new dev.darkblade.croppy.api.station.StoredItem(
                Key.of("brewery", "small_bottle"), 1, 0, Map.of("brewery_batch_id", "b1"))));
        assertEquals(64, factory.resolveMaxStackSize(
                dev.darkblade.croppy.api.station.StoredItem.of(Key.of("brewery", "small_bottle"), 1)));
        assertEquals(1, factory.resolveMaxStackSize(
                dev.darkblade.croppy.api.station.StoredItem.of(Key.of("croppy", "vegetable_stew"), 1)));
        assertEquals(1, factory.resolveMaxStackSize(
                dev.darkblade.croppy.api.station.StoredItem.of(Key.of("minecraft", "water_bucket"), 1)));
        assertEquals(16, factory.resolveMaxStackSize(
                dev.darkblade.croppy.api.station.StoredItem.of(Key.of("minecraft", "egg"), 1)));
        assertEquals(64, factory.resolveMaxStackSize(
                dev.darkblade.croppy.api.station.StoredItem.of(Key.of("minecraft", "wheat"), 1)));
    }

    private ItemMeta createMockItemMeta(
            AtomicInteger cmdRef,
            AtomicReference<NamespacedKey> modelRef,
            AtomicReference<Component> nameRef,
            AtomicReference<List<Component>> loreRef,
            Map<NamespacedKey, Object> pdcMap
    ) {
        PersistentDataContainer pdcProxy = (PersistentDataContainer) Proxy.newProxyInstance(
                PersistentDataContainer.class.getClassLoader(),
                new Class<?>[]{PersistentDataContainer.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("set".equals(name)) {
                        pdcMap.put((NamespacedKey) args[0], args[2]);
                        return null;
                    } else if ("get".equals(name)) {
                        return pdcMap.get((NamespacedKey) args[0]);
                    } else if ("has".equals(name)) {
                        return pdcMap.containsKey((NamespacedKey) args[0]);
                    }
                    return null;
                }
        );

        return (ItemMeta) Proxy.newProxyInstance(
                ItemMeta.class.getClassLoader(),
                new Class<?>[]{ItemMeta.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    switch (name) {
                        case "setCustomModelData" -> {
                            cmdRef.set((Integer) args[0]);
                            return null;
                        }
                        case "setItemModel" -> {
                            modelRef.set((NamespacedKey) args[0]);
                            return null;
                        }
                        case "hasItemModel" -> {
                            return modelRef.get() != null;
                        }
                        case "getItemModel" -> {
                            return modelRef.get();
                        }
                        case "getPersistentDataContainer" -> {
                            return pdcProxy;
                        }
                        case "displayName" -> {
                            if (args != null && args.length > 0 && args[0] instanceof Component c) {
                                nameRef.set(c);
                            }
                            return null;
                        }
                        case "lore" -> {
                            if (args != null && args.length > 0 && args[0] instanceof List<?> list) {
                                @SuppressWarnings("unchecked")
                                List<Component> clist = (List<Component>) list;
                                loreRef.set(clist);
                            }
                            return null;
                        }
                        default -> {
                            return null;
                        }
                    }
                }
        );
    }

    @Test
    @DisplayName("ItemFactory supports SERVER_DEFAULT and HYBRID_RESOURCE_PACK item localization modes and passes LocaleRef to contributors")
    void testDualItemLocalizationModesAndContributorLocale() {
        var catalog = new dev.darkblade.croppy.core.i18n.DefaultMessageCatalog(
                dev.darkblade.croppy.api.i18n.LocaleRef.ES_ES, dev.darkblade.croppy.api.i18n.LocaleRef.EN_US);
        catalog.setNamespaceCatalogs("croppy_cuisine", Map.of(
                dev.darkblade.croppy.api.i18n.LocaleRef.ES_ES, Map.of(
                        "content.item.parrilla.name", "<gradient:#ff6600:#ffcc33>Parrilla Argentina</gradient>",
                        "content.item.parrilla.lore", "<gray>Línea Uno</gray>\n<gold>Línea Dos</gold>"
                )
        ));
        var msgService = new dev.darkblade.croppy.platform.paper.i18n.PaperMessageService(
                catalog, dev.darkblade.croppy.api.logging.NoOpCroppyLogger.INSTANCE);

        dev.darkblade.croppy.core.item.DefaultItemMetadataRegistry metaRegistry =
                new dev.darkblade.croppy.core.item.DefaultItemMetadataRegistry();
        AtomicReference<dev.darkblade.croppy.api.i18n.LocaleRef> seenContributorLocale = new AtomicReference<>();
        metaRegistry.register(new dev.darkblade.croppy.api.item.ItemMetadataContributor() {
            @Override
            public Key getKey() {
                return Key.of("croppy_cuisine", "test_contrib");
            }

            @Override
            public boolean supports(dev.darkblade.croppy.api.station.StoredItem item) {
                return item.itemKey().equals(Key.of("croppy_cuisine", "parrilla"));
            }

            @Override
            public List<String> formatLore(dev.darkblade.croppy.api.station.StoredItem item, dev.darkblade.croppy.api.i18n.LocaleRef locale) {
                seenContributorLocale.set(locale);
                return List.of("<aqua>Extra (" + locale + ")</aqua>");
            }
        });

        ItemFactory localizedFactory = new ItemFactory(null, null, registry, metaRegistry,
                dev.darkblade.croppy.api.logging.NoOpCroppyLogger.INSTANCE);
        localizedFactory.setMessageService(msgService);

        ItemDefinition parrilla = new ItemDefinition(
                Key.of("croppy_cuisine", "parrilla"),
                "stations",
                "minecraft:barrier",
                0,
                "<white>Literal</white>",
                List.of(),
                Map.of()
        );

        // 1. SERVER_DEFAULT mode
        localizedFactory.setItemLocaleMode(dev.darkblade.croppy.api.i18n.ItemLocaleMode.SERVER_DEFAULT);
        AtomicReference<Component> nameRef = new AtomicReference<>();
        AtomicReference<List<Component>> loreRef = new AtomicReference<>();
        ItemMeta metaServer = createMockItemMeta(new AtomicInteger(), new AtomicReference<>(), nameRef, loreRef, new HashMap<>());
        localizedFactory.applyToMeta(metaServer, parrilla, 0);
        assertEquals("Parrilla Argentina",
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(nameRef.get()));
        assertEquals(2, loreRef.get().size());

        // Contributor receives server default LocaleRef
        localizedFactory.applyStoredMetadataToMeta(metaServer,
                new dev.darkblade.croppy.api.station.StoredItem(parrilla.key(), 1, 0, Map.of()));
        assertEquals(dev.darkblade.croppy.api.i18n.LocaleRef.ES_ES, seenContributorLocale.get());

        // 2. HYBRID_RESOURCE_PACK mode
        localizedFactory.setItemLocaleMode(dev.darkblade.croppy.api.i18n.ItemLocaleMode.HYBRID_RESOURCE_PACK);
        AtomicReference<Component> hybridName = new AtomicReference<>();
        AtomicReference<List<Component>> hybridLore = new AtomicReference<>();
        ItemMeta metaHybrid = createMockItemMeta(new AtomicInteger(), new AtomicReference<>(), hybridName, hybridLore, new HashMap<>());
        localizedFactory.applyToMeta(metaHybrid, parrilla, 0);

        assertInstanceOf(net.kyori.adventure.text.TranslatableComponent.class, hybridName.get());
        var tc = (net.kyori.adventure.text.TranslatableComponent) hybridName.get();
        assertEquals("croppy_cuisine.content.item.parrilla.name", tc.key());
        assertEquals("Parrilla Argentina", tc.fallback());
        // Leading color of <gradient:#ff6600:#ffcc33> preserved on translatable style
        assertNotNull(tc.style().color());
        assertEquals(0xff6600, tc.style().color().value());

        assertEquals(2, hybridLore.get().size());
        assertInstanceOf(net.kyori.adventure.text.TranslatableComponent.class, hybridLore.get().get(0));
        assertEquals("croppy_cuisine.content.item.parrilla.lore.0",
                ((net.kyori.adventure.text.TranslatableComponent) hybridLore.get().get(0)).key());
        assertEquals("croppy_cuisine.content.item.parrilla.lore.1",
                ((net.kyori.adventure.text.TranslatableComponent) hybridLore.get().get(1)).key());
    }

    @Test
    @DisplayName("applyToMeta persists paintingVariant in PDC and extractPaintingVariant reads it back")
    void testApplyToMetaPersistsAndExtractsPaintingVariant() {
        Key paintingKey = Key.of("winery", "vineyard_harvest");
        ItemDefinition def = new ItemDefinition(
                Key.of("winery", "harvest_painting"),
                "misc",
                "minecraft:painting",
                0,
                null,
                null,
                "<gold>Vineyard Harvest</gold>",
                List.of(),
                Map.of(),
                null,
                paintingKey
        );

        Map<NamespacedKey, Object> pdcMap = new HashMap<>();
        ItemMeta metaProxy = createMockItemMeta(
                new AtomicInteger(), new AtomicReference<>(), new AtomicReference<>(), new AtomicReference<>(), pdcMap);

        itemFactory.applyToMeta(metaProxy, def);

        assertEquals("winery:vineyard_harvest", pdcMap.get(itemFactory.getPaintingVariantKey()));
        assertEquals(paintingKey, itemFactory.extractPaintingVariant(metaProxy).orElseThrow());
    }

    @Test
    @DisplayName("shouldStripUndeclaredConsumable respects consumable properties and VanillaInteractionPolicy overrides")
    void testShouldStripUndeclaredConsumable() {
        Key grapeKey = Key.of("brewery", "grape");
        ItemDefinition nonConsumable = new ItemDefinition(
                grapeKey, "ingredients", "minecraft:sweet_berries", 0, null, null,
                "Orchard Grapes", List.of(), Map.of(), null, null, Map.of()
        );
        ItemDefinition yamlAllowed = new ItemDefinition(
                grapeKey, "ingredients", "minecraft:sweet_berries", 0, null, null,
                "Orchard Grapes", List.of(), Map.of(), null, null,
                Map.of(dev.darkblade.croppy.api.item.VanillaInteractionType.UNDECLARED_CONSUME, false)
        );
        ItemDefinition declaredConsumable = new ItemDefinition(
                Key.of("croppy_cuisine", "garlic"), "ingredients", "minecraft:potato", 0, null, null,
                "Garlic", List.of(), Map.of(),
                new dev.darkblade.croppy.api.item.ConsumableProperties(
                        new dev.darkblade.croppy.api.item.FoodProperties(1, 0.5f, false,
                                dev.darkblade.croppy.api.item.QualityScaling.NONE),
                        1.6f, dev.darkblade.croppy.api.item.UseAnimation.EAT, null, true, null, null, List.of()
                ),
                null, Map.of()
        );

        assertTrue(itemFactory.shouldStripUndeclaredConsumable(nonConsumable));
        assertFalse(itemFactory.shouldStripUndeclaredConsumable(yamlAllowed));
        assertFalse(itemFactory.shouldStripUndeclaredConsumable(declaredConsumable));

        itemFactory.setVanillaInteractionPolicy(new dev.darkblade.croppy.core.item.VanillaInteractionPolicy(
                Map.of(dev.darkblade.croppy.api.item.VanillaInteractionType.UNDECLARED_CONSUME, false),
                Map.of()
        ));
        assertFalse(itemFactory.shouldStripUndeclaredConsumable(nonConsumable));
    }
}
