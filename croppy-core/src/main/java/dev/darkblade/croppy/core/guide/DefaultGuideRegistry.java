package dev.darkblade.croppy.core.guide;

import dev.darkblade.croppy.api.guide.GuideDefinition;
import dev.darkblade.croppy.api.guide.GuideRegistry;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.core.registry.SimpleRegistry;

import java.util.Comparator;
import java.util.List;

/**
 * Thread-safe default in-memory implementation of {@link GuideRegistry}.
 */
public final class DefaultGuideRegistry extends SimpleRegistry<GuideDefinition> implements GuideRegistry {

    private static final Comparator<GuideDefinition> GUIDE_ORDER = Comparator
            .comparingInt(GuideDefinition::order)
            .thenComparing(GuideDefinition::getKey);

    @Override
    public List<GuideDefinition> getOrdered() {
        return values().stream()
                .sorted(GUIDE_ORDER)
                .toList();
    }

    @Override
    public List<GuideDefinition> getByCategory(Key categoryKey) {
        if (categoryKey == null) {
            return List.of();
        }
        return values().stream()
                .filter(g -> categoryKey.equals(g.category()))
                .sorted(GUIDE_ORDER)
                .toList();
    }
}
