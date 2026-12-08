package dev.darkblade.croppy.platform.paper.menu.editor;

import dev.darkblade.croppy.platform.paper.command.selector.InventorySlotRef;
import dev.darkblade.croppy.platform.paper.prompt.ChatPromptService;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ChatPromptAndEditSessionTest {

    @Test
    void chatPromptServiceHandlesEditorValueInputAndCancellation() {
        Plugin fakePlugin = (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[]{Plugin.class},
                (p, m, a) -> "isEnabled".equals(m.getName()) ? false : null
        );
        ChatPromptService promptService = new ChatPromptService(fakePlugin, null);
        UUID playerId = UUID.randomUUID();
        Player player = mockPlayer(playerId, "Admin", true, null);

        AtomicReference<String> received = new AtomicReference<>();
        AtomicBoolean cancelled = new AtomicBoolean(false);

        promptService.startValuePrompt(player, "<yellow>Enter display name</yellow>", received::set, () -> cancelled.set(true));
        assertTrue(promptService.hasActivePrompt(playerId));

        assertTrue(promptService.processInput(player, "<gold>Custom Name</gold>"));
        assertEquals("<gold>Custom Name</gold>", received.get());
        assertFalse(cancelled.get());
        assertFalse(promptService.hasActivePrompt(playerId));

        // Now test cancel
        promptService.startValuePrompt(player, "<yellow>Enter value</yellow>", received::set, () -> cancelled.set(true));
        assertTrue(promptService.processInput(player, "cancel"));
        assertTrue(cancelled.get());
        assertFalse(promptService.hasActivePrompt(playerId));
    }

    @Test
    void itemEditSessionHandlesSaveUndoOfflineAndSlotConflict() {
        UUID adminId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();

        StubStack original = new StubStack(Material.APPLE, 1);
        ItemStack[] slotHolder = new ItemStack[]{original};
        PlayerInventory inv = mockInventory(slotHolder);
        Player onlineTarget = mockPlayer(targetId, "Steve", true, inv);

        ItemEditSession session = new ItemEditSession(adminId, targetId, "Steve", InventorySlotRef.MAIN_HAND, original);

        // Mutate working copy and verify Undo restores snapshot
        session.setWorkingCopy(new StubStack(Material.GOLDEN_APPLE, 5));
        assertEquals(Material.GOLDEN_APPLE, session.getWorkingCopy().getType());
        assertEquals(Material.APPLE, slotHolder[0].getType(), "Live slot must remain untouched until Save");

        session.undoAll();
        assertEquals(Material.APPLE, session.getWorkingCopy().getType());

        // Edit again and test offline target
        session.setWorkingCopy(new StubStack(Material.DIAMOND, 2));
        assertEquals(ItemEditSession.SaveOutcome.TARGET_OFFLINE, session.save(id -> null));
        assertEquals(Material.DIAMOND, session.getWorkingCopy().getType(), "Working copy preserved when target offline");

        // Simulate target player swapping item in main hand -> conflict detection
        slotHolder[0] = new StubStack(Material.STICK, 1);
        assertEquals(ItemEditSession.SaveOutcome.CONFLICT_CONFIRM_REQUIRED, session.save(id -> onlineTarget));
        assertTrue(session.isOverwriteConfirmPending());
        assertEquals(Material.STICK, slotHolder[0].getType(), "Must not overwrite on first click");

        // Second save click confirms overwrite
        assertEquals(ItemEditSession.SaveOutcome.SAVED, session.save(id -> onlineTarget));
        assertFalse(session.isOverwriteConfirmPending());
        assertEquals(Material.DIAMOND, slotHolder[0].getType());
        assertEquals(2, slotHolder[0].getAmount());
    }

    private static PlayerInventory mockInventory(ItemStack[] mainHandHolder) {
        return (PlayerInventory) Proxy.newProxyInstance(
                PlayerInventory.class.getClassLoader(),
                new Class<?>[]{PlayerInventory.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getItemInMainHand" -> mainHandHolder[0];
                    case "setItemInMainHand" -> {
                        mainHandHolder[0] = (ItemStack) args[0];
                        yield null;
                    }
                    default -> null;
                }
        );
    }

    private static Player mockPlayer(UUID id, String name, boolean online, PlayerInventory inv) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getUniqueId" -> id;
                    case "getName" -> name;
                    case "isOnline" -> online;
                    case "getInventory" -> inv;
                    default -> null;
                }
        );
    }

    private static class StubStack extends ItemStack {
        private final Material mat;
        private final int amount;

        StubStack(Material mat, int amount) {
            this.mat = mat;
            this.amount = amount;
        }

        @Override
        public Material getType() {
            return mat;
        }

        @Override
        public int getAmount() {
            return amount;
        }

        @Override
        public ItemStack clone() {
            return new StubStack(mat, amount);
        }

        @Override
        public boolean equals(Object obj) {
            return obj instanceof StubStack other && other.mat == this.mat && other.amount == this.amount;
        }
    }
}
