package dev.darkblade.croppy.core.painting;

import dev.darkblade.croppy.api.painting.PaintingDefinition;
import dev.darkblade.croppy.api.painting.PaintingRegistry;
import dev.darkblade.croppy.core.registry.SimpleRegistry;

/**
 * Thread-safe default in-memory implementation of {@link PaintingRegistry}.
 */
public final class DefaultPaintingRegistry extends SimpleRegistry<PaintingDefinition> implements PaintingRegistry {
}
