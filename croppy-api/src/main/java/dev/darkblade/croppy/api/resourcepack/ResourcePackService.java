package dev.darkblade.croppy.api.resourcepack;

import dev.darkblade.croppy.api.identifier.Key;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Service contract managing resource pack compilation, state retrieval, and player delivery.
 */
public interface ResourcePackService {

    /**
     * Asynchronously compiles the unified resource pack merging all active addons.
     *
     * @return a CompletableFuture yielding the build result
     */
    CompletableFuture<PackBuildResult> buildPackAsync();

    /**
     * Gets the most recently compiled resource pack result, if available.
     *
     * @return an Optional containing the active build result
     */
    Optional<PackBuildResult> getActivePack();

    /**
     * Dispatches the active companion resource pack prompt to a specific player.
     *
     * @param playerUniqueId the unique identifier of the target player
     * @return true if the dispatch request was successfully issued, false if player is offline or pack unavailable
     */
    boolean sendPack(UUID playerUniqueId);

    /**
     * Dispatches the active companion resource pack prompt to all online players.
     *
     * @return total number of players to whom the pack prompt was dispatched
     */
    int sendPackToAll();

    /**
     * Checks whether the specified player has successfully loaded the companion resource pack.
     *
     * @param playerUniqueId the unique identifier of the player
     * @return true if the player has confirmed loading the pack, false otherwise
     */
    default boolean hasLoadedPack(UUID playerUniqueId) {
        return false;
    }

    /**
     * Checks whether the active compiled companion resource pack contains a valid
     * {@code sounds.json} entry with existing {@code .ogg} asset(s) for the given custom sound key.
     *
     * @param soundKey custom namespaced sound key (e.g., {@code croppy:station.skillet.sizzle})
     * @return true if the sound is verified available in the active compiled pack
     */
    default boolean hasAvailableSound(Key soundKey) {
        return false;
    }
}
