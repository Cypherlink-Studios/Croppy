package dev.darkblade.croppy.api.sound;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.registry.Service;
import dev.darkblade.croppy.api.world.BlockPosition;

import java.util.UUID;

/**
 * Platform port for dispatching logical and raw sound effects with per-player resource pack
 * fallback resolution.
 */
public interface SoundService extends Service {

    /**
     * Plays a registered logical sound (or direct sound key) personally to a specific player.
     *
     * @param playerId target player UUID
     * @param soundKey registered logical sound key or direct sound identifier
     */
    void playToPlayer(UUID playerId, Key soundKey);

    /**
     * Plays a registered logical sound (or direct sound key) personally to a specific player
     * with explicit volume and pitch overrides (pass negative values to inherit definition defaults).
     *
     * @param playerId       target player UUID
     * @param soundKey       registered logical sound key or direct sound identifier
     * @param volumeOverride explicit volume, or {@code <= 0} to use the definition default
     * @param pitchOverride  explicit pitch, or {@code <= 0} to use the definition default
     */
    void playToPlayer(UUID playerId, Key soundKey, float volumeOverride, float pitchOverride);

    /**
     * Broadcasts a registered logical sound (or direct sound key) spatially at a world block position.
     *
     * @param position world block coordinate
     * @param soundKey registered logical sound key or direct sound identifier
     */
    void playAt(BlockPosition position, Key soundKey);

    /**
     * Broadcasts a registered logical sound (or direct sound key) spatially at a world block position
     * with explicit volume and pitch overrides (pass negative values to inherit definition defaults).
     *
     * @param position       world block coordinate
     * @param soundKey       registered logical sound key or direct sound identifier
     * @param volumeOverride explicit volume, or {@code <= 0} to use the definition default
     * @param pitchOverride  explicit pitch, or {@code <= 0} to use the definition default
     */
    void playAt(BlockPosition position, Key soundKey, float volumeOverride, float pitchOverride);

    /**
     * Plays a raw YAML sound string (namespaced custom key, vanilla key, or legacy uppercase enum name)
     * personally to a player, resolving it through {@link SoundRegistry} if registered.
     *
     * @param playerId target player UUID
     * @param rawSound raw sound identifier string
     * @param volume   explicit volume override, or {@code <= 0} to inherit default
     * @param pitch    explicit pitch override, or {@code <= 0} to inherit default
     */
    void playRawToPlayer(UUID playerId, String rawSound, float volume, float pitch);

    /**
     * Plays a raw YAML sound string (namespaced custom key, vanilla key, or legacy uppercase enum name)
     * spatially at a block position, resolving it through {@link SoundRegistry} if registered.
     *
     * @param position world block coordinate
     * @param rawSound raw sound identifier string
     * @param volume   explicit volume override, or {@code <= 0} to inherit default
     * @param pitch    explicit pitch override, or {@code <= 0} to inherit default
     */
    void playRawAt(BlockPosition position, String rawSound, float volume, float pitch);

    /**
     * @return the active {@link SoundPlaybackMode}
     */
    default SoundPlaybackMode getPlaybackMode() {
        return SoundPlaybackMode.AUTO;
    }
}
