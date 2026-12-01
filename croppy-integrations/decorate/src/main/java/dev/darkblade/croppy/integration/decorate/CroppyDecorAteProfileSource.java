package dev.darkblade.croppy.integration.decorate;

import dev.decorate.api.model.DisplayTransformType;
import dev.decorate.api.model.ItemInspection;
import dev.decorate.api.model.PlacementProfile;
import dev.decorate.api.model.PoseMode;
import dev.decorate.api.model.SurfaceFace;
import dev.decorate.api.model.Vec3f;
import dev.decorate.api.spi.ProfileMatcher;
import dev.decorate.api.spi.ProfileSource;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Programmatic {@link ProfileSource} supplying calibrated surface-placement profiles
 * for Croppy serving plates ({@code croppy:plate_clean} and {@code croppy:plate_dirty}).
 */
public final class CroppyDecorAteProfileSource implements ProfileSource {

    public static final String SOURCE_ID = "croppy:custom_profiles";

    private static final Set<SurfaceFace> TOP_ONLY = EnumSet.of(SurfaceFace.UP);

    @Override
    public String sourceId() {
        return SOURCE_ID;
    }

    @Override
    public List<ProfileEntry> loadProfiles() {
        return List.of(
                new ProfileEntry(
                        new ExactModelMatcher(620, Set.of("croppy:plate_clean", "croppy:plate_dirty")),
                        new PlacementProfile(
                                "croppy:plate_group",
                                620,
                                true,
                                TOP_ONLY,
                                DisplayTransformType.FIXED,
                                new Vec3f(0.85f, 0.85f, 0.85f),
                                0.0,
                                0.0f,
                                PoseMode.UPRIGHT,
                                0.68f,
                                0.20f,
                                null,
                                null,
                                null
                        )
                )
        );
    }

    private static final class ExactModelMatcher implements ProfileMatcher {

        private final int priority;
        private final Set<String> normalizedModels;

        private ExactModelMatcher(int priority, Set<String> models) {
            this.priority = priority;
            this.normalizedModels = models.stream()
                    .filter(Objects::nonNull)
                    .map(m -> m.trim().toLowerCase(Locale.ROOT))
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
        }

        @Override
        public int priority() {
            return priority;
        }

        @Override
        public boolean matches(ItemInspection inspection, @Nullable ItemStack item) {
            String key = inspection.itemModelKey();
            if (key == null || key.isBlank()) {
                return false;
            }
            return normalizedModels.contains(key.trim().toLowerCase(Locale.ROOT));
        }
    }
}
