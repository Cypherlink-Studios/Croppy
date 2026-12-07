package dev.darkblade.croppy.api.sound;

import dev.darkblade.croppy.api.registry.Registry;
import dev.darkblade.croppy.api.registry.Service;

/**
 * Thread-safe registry managing declarative {@link SoundDefinition} entries from core and addons.
 */
public interface SoundRegistry extends Registry<SoundDefinition>, Service {
}
