package dev.darkblade.croppy.api.item;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.registry.Service;

import java.util.UUID;
import java.util.function.Predicate;

/**
 * Platform-independent service port for synchronizing existing Croppy items in online player
 * inventories against their current {@link ItemDefinition}s while preserving runtime state.
 */
public interface ItemUpdateService extends Service {

    /**
     * Updates matching Croppy items in an online player's inventory.
     *
     * @param playerId   target online player UUID
     * @param itemFilter predicate matching Croppy item keys to update
     * @param handOnly   when {@code true}, only inspects the player's main-hand slot;
     *                   when {@code false}, scans hotbar, storage, offhand, and armor slots
     * @param options    preservation options
     * @return immutable summary of scanned, updated, unchanged, skipped, and failed stacks
     */
    ItemUpdateResult updatePlayerInventory(
            UUID playerId,
            Predicate<Key> itemFilter,
            boolean handOnly,
            ItemUpdateOptions options
    );

    default ItemUpdateResult updatePlayerInventory(UUID playerId, Predicate<Key> itemFilter, boolean handOnly) {
        return updatePlayerInventory(playerId, itemFilter, handOnly, ItemUpdateOptions.DEFAULT);
    }

    default ItemUpdateResult updatePlayerInventory(UUID playerId, Predicate<Key> itemFilter) {
        return updatePlayerInventory(playerId, itemFilter, false, ItemUpdateOptions.DEFAULT);
    }
}
