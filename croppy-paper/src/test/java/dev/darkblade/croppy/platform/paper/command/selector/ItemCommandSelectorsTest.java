package dev.darkblade.croppy.platform.paper.command.selector;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ItemCommandSelectorsTest {

    @Test
    void playerSelectorResolvesAllStandardSelectorsAndEnforcesSingleMode() {
        Player steve = mockPlayer("Steve");
        Player alex = mockPlayer("Alex");
        List<Player> online = List.of(steve, alex);

        var allA = PlayerSelectorResolver.resolve(steve, "@a", online, true);
        assertTrue(allA.isSuccess());
        assertEquals(2, allA.players().size());

        var allAlias = PlayerSelectorResolver.resolve(steve, "@all", online, true);
        assertTrue(allAlias.isSuccess());
        assertEquals(2, allAlias.players().size());

        var singleRejected = PlayerSelectorResolver.resolve(steve, "@a", online, false);
        assertFalse(singleRejected.isSuccess());

        var self = PlayerSelectorResolver.resolve(steve, "@s", online, false);
        assertTrue(self.isSuccess());
        assertEquals(List.of(steve), self.players());

        CommandSender console = (CommandSender) Proxy.newProxyInstance(
                CommandSender.class.getClassLoader(),
                new Class<?>[]{CommandSender.class},
                (p, m, a) -> "CONSOLE"
        );
        assertFalse(PlayerSelectorResolver.resolve(console, "@s", online, false).isSuccess());

        var byName = PlayerSelectorResolver.resolve(console, "alex", online, false);
        assertTrue(byName.isSuccess());
        assertEquals(List.of(alex), byName.players());

        var random = PlayerSelectorResolver.resolve(console, "@r", online, false);
        assertTrue(random.isSuccess());
        assertEquals(1, random.players().size());

        assertFalse(PlayerSelectorResolver.resolve(console, "OfflineBob", online, true).isSuccess());
    }

    @Test
    void itemFilterSelectorResolvesExactKeyAllHandCategoryAndNamespace() {
        DefaultItemRegistry registry = new DefaultItemRegistry();
        Key tomato = Key.of("croppy", "tomato");
        Key wine = Key.of("brewery", "small_bottle");
        registry.register(new ItemDefinition(tomato, "ingredients", "minecraft:apple", 0, "Tomato", List.of(), Map.of()));
        registry.register(new ItemDefinition(wine, "beverages", "minecraft:glass_bottle", 0, "Wine", List.of(), Map.of()));

        var exact = ItemFilterSelectorResolver.resolve("croppy:tomato", registry, null);
        assertTrue(exact.isSuccess());
        assertFalse(exact.handOnly());
        assertTrue(exact.filter().test(tomato));
        assertFalse(exact.filter().test(wine));

        var all = ItemFilterSelectorResolver.resolve("@all", registry, null);
        assertTrue(all.isSuccess());
        assertTrue(all.filter().test(tomato));
        assertTrue(all.filter().test(wine));

        var hand = ItemFilterSelectorResolver.resolve("@hand", registry, null);
        assertTrue(hand.isSuccess());
        assertTrue(hand.handOnly());

        var cat = ItemFilterSelectorResolver.resolve("@beverages", registry, null);
        assertTrue(cat.isSuccess());
        assertFalse(cat.filter().test(tomato));
        assertTrue(cat.filter().test(wine));

        var ns = ItemFilterSelectorResolver.resolve("@brewery", registry, null);
        assertTrue(ns.isSuccess());
        assertFalse(ns.filter().test(tomato));
        assertTrue(ns.filter().test(wine));

        assertFalse(ItemFilterSelectorResolver.resolve("@unknown_thing", registry, null).isSuccess());
        assertFalse(ItemFilterSelectorResolver.resolve("croppy:missing", registry, null).isSuccess());
    }

    @Test
    void inventorySlotRefParsesAliasesAndNumericBounds() {
        assertEquals(InventorySlotRef.MAIN_HAND, InventorySlotRef.parse(null).orElseThrow());
        assertEquals(InventorySlotRef.MAIN_HAND, InventorySlotRef.parse("").orElseThrow());
        assertEquals(InventorySlotRef.MAIN_HAND, InventorySlotRef.parse("mainhand").orElseThrow());
        assertEquals(InventorySlotRef.OFF_HAND, InventorySlotRef.parse("offhand").orElseThrow());
        assertEquals(InventorySlotRef.HELMET, InventorySlotRef.parse("helmet").orElseThrow());
        assertEquals(InventorySlotRef.CHESTPLATE, InventorySlotRef.parse("chestplate").orElseThrow());
        assertEquals(InventorySlotRef.LEGGINGS, InventorySlotRef.parse("leggings").orElseThrow());
        assertEquals(InventorySlotRef.BOOTS, InventorySlotRef.parse("boots").orElseThrow());

        var slot0 = InventorySlotRef.parse("0").orElseThrow();
        assertEquals(0, slot0.numericIndex());
        var slot40 = InventorySlotRef.parse("40").orElseThrow();
        assertEquals(40, slot40.numericIndex());

        assertTrue(InventorySlotRef.parse("-1").isEmpty());
        assertTrue(InventorySlotRef.parse("41").isEmpty());
        assertTrue(InventorySlotRef.parse("invalid").isEmpty());
    }

    private static Player mockPlayer(String name) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> "getName".equals(method.getName()) ? name : null
        );
    }
}
