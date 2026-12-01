package dev.darkblade.croppy.api.station;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.registry.Service;
import dev.darkblade.croppy.api.world.BlockPosition;

import java.util.Optional;
import java.util.UUID;

/**
 * Pure-domain service exposing safe station lookup, process initiation, manual interaction,
 * and display invalidation to addons without leaking internal core or platform classes.
 */
public interface StationService extends Service {

    /**
     * Resolves a loaded station instance at the given block coordinate.
     *
     * @param position block position
     * @return station instance if present
     */
    Optional<StationInstance> getStationAt(BlockPosition position);

    /**
     * Starts an explicitly selected recipe on the target station.
     *
     * @param station   target station instance
     * @param recipeKey recipe definition key
     * @param playerId  optional acting player UUID
     * @return true if the recipe started
     */
    boolean startProcess(StationInstance station, Key recipeKey, UUID playerId);

    /**
     * Advances a station process currently in {@code AWAITING_INPUT}.
     *
     * @param station target station instance
     * @param itemKey item key used in the manual interaction
     * @param amount  available stack amount
     * @return true if the manual interaction advanced the process
     */
    boolean handleManualInteraction(StationInstance station, Key itemKey, int amount);

    /**
     * Marks the station's display and multi-slot components dirty for visual synchronization.
     *
     * @param station target station instance
     */
    void markDisplayDirty(StationInstance station);
}
