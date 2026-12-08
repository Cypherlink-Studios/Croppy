package dev.darkblade.croppy.platform.paper.menu.editor;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Dedicated {@link InventoryHolder} identifying Croppy's interactive GUI Item Editor views.
 */
public final class ItemEditorInventoryHolder implements InventoryHolder {

    private final ItemEditSession session;
    private Inventory inventory;

    public ItemEditorInventoryHolder(ItemEditSession session) {
        this.session = Objects.requireNonNull(session, "session cannot be null");
    }

    public ItemEditSession getSession() {
        return session;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
