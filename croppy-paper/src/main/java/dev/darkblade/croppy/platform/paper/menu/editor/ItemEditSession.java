package dev.darkblade.croppy.platform.paper.menu.editor;

import dev.darkblade.croppy.platform.paper.command.selector.InventorySlotRef;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/**
 * Working-copy editing session for the interactive GUI item editor.
 * Holds an immutable snapshot of the original target item, a mutable working copy,
 * active sub-screen state, and conflict detection on save.
 */
public final class ItemEditSession {

    public enum Screen {
        HUB,
        LORE,
        VISUALS,
        CROPPY_CORE,
        ADDON_DATA,
        PDC_INSPECTOR,
        VANILLA_META
    }

    public enum SaveOutcome {
        SAVED,
        TARGET_OFFLINE,
        CONFLICT_CONFIRM_REQUIRED
    }

    private final UUID editorPlayerId;
    private final UUID targetPlayerId;
    private final String targetPlayerName;
    private final InventorySlotRef slotRef;
    private final ItemStack originalSnapshot;

    private ItemStack workingCopy;
    private Screen currentScreen = Screen.HUB;
    private int page = 0;
    private boolean overwriteConfirmPending = false;
    private boolean awaitingChatPrompt = false;

    public ItemEditSession(
            UUID editorPlayerId,
            UUID targetPlayerId,
            String targetPlayerName,
            InventorySlotRef slotRef,
            ItemStack targetItem
    ) {
        this.editorPlayerId = Objects.requireNonNull(editorPlayerId, "editorPlayerId cannot be null");
        this.targetPlayerId = Objects.requireNonNull(targetPlayerId, "targetPlayerId cannot be null");
        this.targetPlayerName = targetPlayerName != null ? targetPlayerName : targetPlayerId.toString();
        this.slotRef = Objects.requireNonNull(slotRef, "slotRef cannot be null");
        Objects.requireNonNull(targetItem, "targetItem cannot be null");
        this.originalSnapshot = targetItem.clone();
        this.workingCopy = targetItem.clone();
    }

    public UUID getEditorPlayerId() {
        return editorPlayerId;
    }

    public UUID getTargetPlayerId() {
        return targetPlayerId;
    }

    public String getTargetPlayerName() {
        return targetPlayerName;
    }

    public InventorySlotRef getSlotRef() {
        return slotRef;
    }

    public ItemStack getOriginalSnapshot() {
        return originalSnapshot.clone();
    }

    public ItemStack getWorkingCopy() {
        return workingCopy;
    }

    public void setWorkingCopy(ItemStack updated) {
        this.workingCopy = Objects.requireNonNull(updated, "updated working copy cannot be null");
        this.overwriteConfirmPending = false;
    }

    public void undoAll() {
        this.workingCopy = originalSnapshot.clone();
        this.overwriteConfirmPending = false;
    }

    public Screen getCurrentScreen() {
        return currentScreen;
    }

    public void setCurrentScreen(Screen screen) {
        this.currentScreen = screen != null ? screen : Screen.HUB;
        this.page = 0;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = Math.max(0, page);
    }

    public boolean isOverwriteConfirmPending() {
        return overwriteConfirmPending;
    }

    public boolean isAwaitingChatPrompt() {
        return awaitingChatPrompt;
    }

    public void setAwaitingChatPrompt(boolean awaitingChatPrompt) {
        this.awaitingChatPrompt = awaitingChatPrompt;
    }

    /**
     * Attempts to save {@link #workingCopy} back to the target player's slot.
     * If the target player is offline, returns {@link SaveOutcome#TARGET_OFFLINE}.
     * If the target slot no longer matches {@link #originalSnapshot} and confirmation is not yet pending,
     * sets {@link #overwriteConfirmPending} and returns {@link SaveOutcome#CONFLICT_CONFIRM_REQUIRED}.
     */
    public SaveOutcome save(Function<UUID, Player> playerLookup) {
        Objects.requireNonNull(playerLookup, "playerLookup cannot be null");
        Player target = playerLookup.apply(targetPlayerId);
        if (target == null || !target.isOnline()) {
            return SaveOutcome.TARGET_OFFLINE;
        }
        PlayerInventory inv = target.getInventory();
        ItemStack liveItem = slotRef.getItem(inv);
        boolean slotChanged = !itemsEqual(liveItem, originalSnapshot);
        if (slotChanged && !overwriteConfirmPending) {
            overwriteConfirmPending = true;
            return SaveOutcome.CONFLICT_CONFIRM_REQUIRED;
        }
        slotRef.setItem(inv, workingCopy.clone());
        overwriteConfirmPending = false;
        return SaveOutcome.SAVED;
    }

    private static boolean itemsEqual(ItemStack a, ItemStack b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        return a.equals(b);
    }
}
