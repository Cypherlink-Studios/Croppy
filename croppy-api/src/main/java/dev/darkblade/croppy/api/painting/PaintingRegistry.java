package dev.darkblade.croppy.api.painting;

import dev.darkblade.croppy.api.registry.Registry;
import dev.darkblade.croppy.api.registry.Service;

/**
 * Registry managing all custom {@link PaintingDefinition}s registered during server bootstrap.
 */
public interface PaintingRegistry extends Registry<PaintingDefinition>, Service {
}
