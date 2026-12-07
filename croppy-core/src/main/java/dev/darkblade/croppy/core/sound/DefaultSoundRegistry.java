package dev.darkblade.croppy.core.sound;

import dev.darkblade.croppy.api.sound.SoundDefinition;
import dev.darkblade.croppy.api.sound.SoundRegistry;
import dev.darkblade.croppy.core.registry.SimpleRegistry;

/**
 * Thread-safe default in-memory implementation of {@link SoundRegistry}.
 */
public final class DefaultSoundRegistry extends SimpleRegistry<SoundDefinition> implements SoundRegistry {
}
