package dev.darkblade.croppy.platform.paper.sound;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.sound.SoundDefinition;
import dev.darkblade.croppy.core.sound.DefaultSoundRegistry;
import dev.darkblade.croppy.core.sound.YamlSoundLoader;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CoreSoundCatalogTest {

    @Test
    void bundledCoreSoundCatalogsLoadCleanlyAndContainAllRequiredEvents() {
        YamlSoundLoader loader = new YamlSoundLoader();
        DefaultSoundRegistry registry = new DefaultSoundRegistry();

        for (String resource : List.of("sounds/stations.yml", "sounds/gameplay.yml")) {
            InputStream in = getClass().getClassLoader().getResourceAsStream(resource);
            assertNotNull(in, "Missing bundled sound catalog resource: " + resource);
            List<SoundDefinition> defs = loader.load(in, resource, Key.DEFAULT_NAMESPACE);
            assertFalse(defs.isEmpty(), "Expected sound definitions in " + resource);
            for (SoundDefinition def : defs) {
                registry.register(def);
                assertTrue(def.getFallback().isPresent(),
                        "Core sound '" + def.key() + "' must define a vanilla fallback for zero-silence AUTO mode");
            }
        }

        Set<String> requiredKeys = Set.of(
                "croppy:station.place",
                "croppy:station.break",
                "croppy:station.insert",
                "croppy:station.extract",
                "croppy:station.serve",
                "croppy:station.manual_step",
                "croppy:station.empty",
                "croppy:station.inspect",
                "croppy:station.cooking_pot.boil",
                "croppy:station.skillet.sizzle",
                "croppy:station.stove.burn",
                "croppy:station.stove.ignite",
                "croppy:station.stove.dial",
                "croppy:station.burn_food",
                "croppy:station.burn_hand",
                "croppy:station.experiment.success",
                "croppy:station.experiment.fail",
                "croppy:tool.thermometer.read",
                "croppy:tool.watering_can.fill",
                "croppy:tool.watering_can.pour",
                "croppy:tool.watering_can.empty",
                "croppy:tool.fertilizer.apply",
                "croppy:tool.fertilizer.fail",
                "croppy:item.plate.wash",
                "croppy:ui.recipe_book.open",
                "croppy:ui.recipe.discover",
                "croppy:ui.recipe.hint"
        );

        for (String expected : requiredKeys) {
            assertTrue(registry.contains(Key.parse(expected)),
                    "Bundled core sound catalogs missing required sound key: " + expected);
        }
    }
}
