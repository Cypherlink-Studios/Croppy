package dev.darkblade.croppy.platform.paper.command;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.item.ItemUpdateOptions;
import dev.darkblade.croppy.api.item.ItemUpdateResult;
import dev.darkblade.croppy.api.item.ItemUpdateStatus;
import dev.darkblade.croppy.core.item.DefaultItemMetadataRegistry;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import dev.darkblade.croppy.platform.paper.command.selector.InventorySlotRef;
import dev.darkblade.croppy.platform.paper.config.PluginConfig;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import dev.darkblade.croppy.platform.paper.item.PaperItemUpdateService;
import dev.darkblade.croppy.platform.paper.menu.editor.ItemEditSession;
import dev.darkblade.croppy.platform.paper.menu.editor.ItemEditorMenuController;
import dev.darkblade.croppy.platform.paper.service.CropInspectorService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

class ItemUpdateAndEditCommandsTest {

    @Test
    void updateItemsRespectsSilentFlagAndNotifiesSenderAndPlayer() {
        DefaultItemRegistry registry = new DefaultItemRegistry();
        registry.register(new ItemDefinition(Key.of("croppy", "tomato"), "ingredients", "minecraft:apple", 0, "Tomato", List.of(), Map.of()));
        ItemFactory factory = new ItemFactory(null, registry, new DefaultItemMetadataRegistry(), null);

        PaperItemUpdateService stubUpdater = new PaperItemUpdateService(null, factory, registry, null, null) {
            @Override
            public ItemUpdateResult updatePlayerInventory(Player player, Predicate<Key> filter, boolean handOnly, ItemUpdateOptions options) {
                return ItemUpdateResult.single(ItemUpdateStatus.UPDATED);
            }
        };

        CroppyCommands commands = createCommands(factory, registry);
        commands.setItemUpdateService(stubUpdater);

        List<String> adminMsgs = new ArrayList<>();
        List<String> steveMsgs = new ArrayList<>();
        Player admin = mockPlayer("Admin", adminMsgs, null);
        Player steve = mockPlayer("Steve", steveMsgs, null);

        // Non-silent: Steve receives notification
        commands.updateItems(admin, "Steve", "croppy:tomato", false, List.of(admin, steve));
        assertEquals(1, adminMsgs.size());
        assertEquals(1, steveMsgs.size());
        assertTrue(adminMsgs.get(0).contains("1"));

        // Silent: Steve receives NO notification
        adminMsgs.clear();
        steveMsgs.clear();
        commands.updateItems(admin, "Steve", "@all", true, List.of(admin, steve));
        assertEquals(1, adminMsgs.size());
        assertTrue(steveMsgs.isEmpty());
    }

    @Test
    void editItemRejectsConsoleAndEmptySlotAndOpensEditorOnValidSlot() {
        DefaultItemRegistry registry = new DefaultItemRegistry();
        ItemFactory factory = new ItemFactory(null, registry, new DefaultItemMetadataRegistry(), null);
        CroppyCommands commands = createCommands(factory, registry);

        AtomicBoolean opened = new AtomicBoolean(false);
        ItemEditorMenuController stubEditor = new ItemEditorMenuController(factory, null, null, null, null) {
            @Override
            public ItemEditSession openEditor(Player editor, Player target, InventorySlotRef slotRef, ItemStack targetItem) {
                opened.set(true);
                return null;
            }
        };
        commands.setItemEditorController(stubEditor);

        // Console rejected
        List<String> consoleMsgs = new ArrayList<>();
        CommandSender console = mockConsole(consoleMsgs);
        commands.editItem(console, "Steve", null, List.of());
        assertFalse(opened.get());
        assertEquals(1, consoleMsgs.size());

        // Empty slot rejected
        ItemStack[] hand = new ItemStack[]{null};
        PlayerInventory inv = mockInventory(hand);
        List<String> adminMsgs = new ArrayList<>();
        Player admin = mockPlayer("Admin", adminMsgs, inv);
        commands.editItem(admin, "@s", "mainhand", List.of(admin));
        assertFalse(opened.get());
        assertEquals(1, adminMsgs.size());

        // Non-air vanilla item opens editor
        hand[0] = new ItemStack(Material.DIAMOND_SWORD, 1) {
            @Override
            public Material getType() {
                return Material.DIAMOND_SWORD;
            }
        };
        commands.editItem(admin, "@s", null, List.of(admin));
        assertTrue(opened.get());
    }

    private static CroppyCommands createCommands(ItemFactory factory, DefaultItemRegistry registry) {
        var speciesReg = (dev.darkblade.croppy.api.species.SpeciesRegistry) Proxy.newProxyInstance(
                dev.darkblade.croppy.api.species.SpeciesRegistry.class.getClassLoader(),
                new Class<?>[]{dev.darkblade.croppy.api.species.SpeciesRegistry.class},
                (p, m, a) -> null
        );
        var cropMgr = new dev.darkblade.croppy.core.crop.CropManager();
        dev.darkblade.croppy.api.growth.EnvironmentProvider envProvider = pos -> null;
        CropInspectorService inspector = new CropInspectorService(cropMgr, speciesReg, envProvider);
        PluginConfig config = new PluginConfig();
        return new CroppyCommands(null, inspector, config, null, null, null, factory, registry);
    }

    private static PlayerInventory mockInventory(ItemStack[] mainHand) {
        return (PlayerInventory) Proxy.newProxyInstance(
                PlayerInventory.class.getClassLoader(),
                new Class<?>[]{PlayerInventory.class},
                (p, m, a) -> "getItemInMainHand".equals(m.getName()) ? mainHand[0] : null
        );
    }

    private static Player mockPlayer(String name, List<String> received, PlayerInventory inv) {
        UUID id = UUID.randomUUID();
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getName" -> name;
                    case "getInventory" -> inv;
                    case "locale" -> java.util.Locale.US;
                    case "sendMessage" -> {
                        if (args != null && args.length > 0 && args[0] instanceof Component c) {
                            received.add(PlainTextComponentSerializer.plainText().serialize(c));
                        }
                        yield null;
                    }
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> id.hashCode();
                    default -> null;
                }
        );
    }

    private static CommandSender mockConsole(List<String> received) {
        return (CommandSender) Proxy.newProxyInstance(
                CommandSender.class.getClassLoader(),
                new Class<?>[]{CommandSender.class},
                (proxy, method, args) -> {
                    if ("sendMessage".equals(method.getName()) && args != null && args.length > 0 && args[0] instanceof Component c) {
                        received.add(PlainTextComponentSerializer.plainText().serialize(c));
                    }
                    return null;
                }
        );
    }
}
