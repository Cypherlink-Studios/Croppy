package dev.darkblade.croppy.integration.decorate;

import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.decorate.api.model.CustomModelDataSpec;
import dev.decorate.api.model.DisplayTransformType;
import dev.decorate.api.model.ItemInspection;
import dev.decorate.api.model.PlacementProfile;
import dev.decorate.api.model.PoseMode;
import dev.decorate.api.model.SurfaceFace;
import dev.decorate.api.spi.ProfileSource;
import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CroppyDecorAteIntegrationTest {

    @Test
    @DisplayName("Profile source matches calibrated upright profiles for clean and dirty plates")
    void profileSourceMatchesPlatesAndIgnoresOtherItems() {
        CroppyDecorAteProfileSource source = new CroppyDecorAteProfileSource();
        assertEquals("croppy:custom_profiles", source.sourceId());
        List<ProfileSource.ProfileEntry> entries = source.loadProfiles();

        PlacementProfile cleanProfile = resolve(entries, "croppy:plate_clean");
        assertEquals("croppy:plate_group", cleanProfile.id());
        assertEquals(DisplayTransformType.FIXED, cleanProfile.displayTransform());
        assertEquals(PoseMode.UPRIGHT, cleanProfile.defaultPose());
        assertTrue(cleanProfile.allowsFace(SurfaceFace.UP));
        assertFalse(cleanProfile.allowsFace(SurfaceFace.NORTH));
        assertEquals(0.85f, cleanProfile.scale().x(), 1e-4f);
        assertEquals(0.0, cleanProfile.normalOffset(), 1e-4);
        assertEquals(0.68f, cleanProfile.hitboxWidth(), 1e-4f);
        assertEquals(0.20f, cleanProfile.hitboxHeight(), 1e-4f);

        PlacementProfile dirtyProfile = resolve(entries, "croppy:plate_dirty");
        assertEquals("croppy:plate_group", dirtyProfile.id());

        PlacementProfile tomatoProfile = resolve(entries, "croppy:tomato");
        assertEquals(PlacementProfile.DEFAULT.id(), tomatoProfile.id());
    }

    @Test
    @DisplayName("Display transformer maps plate item models to croppy:display/* keys")
    void displayTransformerResolvesPlateDisplayModels() {
        CroppyDisplayItemTransformer transformer = new CroppyDisplayItemTransformer();
        assertEquals(Optional.of("croppy:display/plate_clean"),
                transformer.resolveDisplayModelKey("croppy:plate_clean"));
        assertEquals(Optional.of("croppy:display/plate_dirty"),
                transformer.resolveDisplayModelKey("croppy:plate_dirty"));

        assertTrue(transformer.resolveDisplayModelKey("croppy:display/plate_clean").isEmpty());
        assertTrue(transformer.resolveDisplayModelKey("croppy:tomato").isEmpty());
        assertTrue(transformer.resolveDisplayModelKey("minecraft:apple").isEmpty());
        assertNull(transformer.transform(null, null));
    }

    @Test
    @DisplayName("Display transformer resolves additional display assets from resourcepack directory")
    void displayTransformerReadsResourcePackDirectory(@org.junit.jupiter.api.io.TempDir Path tempDir) throws Exception {
        Path customDisplay = tempDir.resolve("assets/croppy/items/display/fried_egg.json");
        Files.createDirectories(customDisplay.getParent());
        Files.writeString(customDisplay, "{}");

        CroppyDisplayItemTransformer transformer = new CroppyDisplayItemTransformer(tempDir);
        assertEquals(Optional.of("croppy:display/fried_egg"),
                transformer.resolveDisplayModelKey("croppy:fried_egg"));
        assertEquals(Optional.of("croppy:display/plate_clean"),
                transformer.resolveDisplayModelKey("croppy:plate_clean"));
    }

    @Test
    @DisplayName("DecorAteIntegration safely reports unavailable in headless environment or when disabled")
    void integrationReportsUnavailableSafelyWithoutServer() {
        DecorAteIntegration disabled = new DecorAteIntegration(NoOpCroppyLogger.INSTANCE, null, false);
        assertEquals("decorate", disabled.id());
        assertFalse(disabled.isAvailable());
        assertDoesNotThrow(disabled::onEnable);
        assertDoesNotThrow(disabled::onDisable);

        DecorAteIntegration enabledNoServer = new DecorAteIntegration(NoOpCroppyLogger.INSTANCE, null, true);
        assertFalse(enabledNoServer.isAvailable());
        assertDoesNotThrow(enabledNoServer::onEnable);
    }

    private static PlacementProfile resolve(List<ProfileSource.ProfileEntry> entries, String itemModelKey) {
        ItemInspection inspection = new ItemInspection(Material.PAPER, itemModelKey, CustomModelDataSpec.EMPTY);
        for (ProfileSource.ProfileEntry entry : entries) {
            if (entry.matcher().matches(inspection, null)) {
                return entry.profile();
            }
        }
        return PlacementProfile.DEFAULT;
    }
}
