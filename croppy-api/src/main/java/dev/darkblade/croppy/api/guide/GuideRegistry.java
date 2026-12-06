package dev.darkblade.croppy.api.guide;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.registry.Registry;
import dev.darkblade.croppy.api.registry.Service;

import java.util.List;

/**
 * Registry managing all declarative Compendium {@link GuideDefinition} chapters across core and addons.
 */
public interface GuideRegistry extends Registry<GuideDefinition>, Service {

    /**
     * Returns all registered guides sorted deterministically by ascending {@code order}, then {@link Key}.
     *
     * @return immutable ordered list of all guides
     */
    List<GuideDefinition> getOrdered();

    /**
     * Returns all registered guides belonging to the specified category key, sorted deterministically.
     *
     * @param categoryKey guide category key
     * @return immutable ordered list of matching guides
     */
    List<GuideDefinition> getByCategory(Key categoryKey);
}
