package dev.darkblade.croppy.api.sound;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.identifier.Keyed;

import java.util.Objects;
import java.util.Optional;

/**
 * Immutable declarative definition for a logical sound event registered in {@link SoundRegistry}.
 *
 * @param key           unique logical identifier (e.g. {@code croppy:station.skillet.sizzle})
 * @param sound         primary sound key dispatched when custom audio is active
 * @param fallback      optional vanilla fallback sound key used when a player lacks the pack or asset
 * @param category      sound mixer category (defaults to {@link SoundCategory#BLOCKS})
 * @param volume        base playback volume (strictly positive)
 * @param pitch         base playback pitch within {@code [0.5, 2.0]}
 * @param pitchVariance optional symmetric random pitch jitter within {@code [0.0, 0.5]}
 * @param spatial       {@code true} to broadcast spatially at a world coordinate, {@code false} for personal playback
 */
public record SoundDefinition(
        Key key,
        Key sound,
        Key fallback,
        SoundCategory category,
        float volume,
        float pitch,
        float pitchVariance,
        boolean spatial
) implements Keyed {

    public static final float DEFAULT_VOLUME = 1.0f;
    public static final float DEFAULT_PITCH = 1.0f;
    public static final float DEFAULT_PITCH_VARIANCE = 0.0f;
    public static final float MIN_PITCH = 0.5f;
    public static final float MAX_PITCH = 2.0f;
    public static final float MAX_PITCH_VARIANCE = 0.5f;

    public SoundDefinition {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(sound, "sound cannot be null");
        category = (category == null) ? SoundCategory.BLOCKS : category;
        if (!Float.isFinite(volume) || volume <= 0.0f) {
            throw new IllegalArgumentException("Sound '" + key + "' volume must be > 0, got " + volume);
        }
        if (!Float.isFinite(pitch) || pitch < MIN_PITCH || pitch > MAX_PITCH) {
            throw new IllegalArgumentException(
                    "Sound '" + key + "' pitch must be in [" + MIN_PITCH + ", " + MAX_PITCH + "], got " + pitch);
        }
        if (!Float.isFinite(pitchVariance) || pitchVariance < 0.0f || pitchVariance > MAX_PITCH_VARIANCE) {
            throw new IllegalArgumentException(
                    "Sound '" + key + "' pitchVariance must be in [0.0, " + MAX_PITCH_VARIANCE + "], got " + pitchVariance);
        }
    }

    @Override
    public Key getKey() {
        return key;
    }

    /**
     * @return optional vanilla fallback sound key
     */
    public Optional<Key> getFallback() {
        return Optional.ofNullable(fallback);
    }

    /**
     * @return {@code true} when {@link #sound()} belongs to a non-vanilla namespace
     */
    public boolean isCustomSound() {
        return !"minecraft".equals(sound.namespace());
    }
}
