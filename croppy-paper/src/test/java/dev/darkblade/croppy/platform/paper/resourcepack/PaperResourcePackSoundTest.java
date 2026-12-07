package dev.darkblade.croppy.platform.paper.resourcepack;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.sound.SoundPlaybackMode;
import dev.darkblade.croppy.core.addon.AddonResourceCategory;
import dev.darkblade.croppy.core.resourcepack.DefaultResourcePackCompiler;
import dev.darkblade.croppy.platform.paper.config.PluginConfig;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PaperResourcePackSoundTest {

    @Test
    void indexesValidSoundsWarnsOnMissingOggsAndSupportsAddonNamespaces(@TempDir Path tempDir) throws Exception {
        Path basePack = tempDir.resolve("base");
        Files.createDirectories(basePack.resolve("assets/croppy/sounds/station/skillet"));
        Files.writeString(basePack.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":46,\"description\":\"test\"}}");
        Files.write(basePack.resolve("assets/croppy/sounds/station/skillet/sizzle.ogg"), new byte[]{0x4F, 0x67, 0x67, 0x53});
        Files.writeString(basePack.resolve("assets/croppy/sounds.json"), """
                {
                  "station.skillet.sizzle": {
                    "category": "block",
                    "sounds": [
                      { "name": "croppy:station/skillet/sizzle", "volume": 0.6 }
                    ]
                  },
                  "station.cooking_pot.boil": {
                    "category": "block",
                    "sounds": [
                      "croppy:station/cooking_pot/boil"
                    ]
                  }
                }
                """);

        Path addonDir = tempDir.resolve("addon");
        Files.createDirectories(addonDir.resolve("assets/croppy_cuisine/sounds/station/parrilla"));
        Files.write(addonDir.resolve("assets/croppy_cuisine/sounds/station/parrilla/sizzle.ogg"), new byte[]{0x4F, 0x67, 0x67, 0x53});
        Files.writeString(addonDir.resolve("assets/croppy_cuisine/sounds.json"), """
                {
                  "station.parrilla.sizzle": {
                    "category": "block",
                    "sounds": ["station/parrilla/sizzle"]
                  }
                }
                """);

        Path outZip = tempDir.resolve("croppy-unified-pack.zip");
        DefaultResourcePackCompiler compiler = new DefaultResourcePackCompiler(NoOpCroppyLogger.INSTANCE);
        compiler.compile(basePack, List.of(addonDir), outZip);

        PaperResourcePackService.SoundValidationResult result =
                PaperResourcePackService.indexAndValidateSounds(outZip, NoOpCroppyLogger.INSTANCE);

        assertEquals(1, result.missingOggCount());
        assertTrue(result.availableSounds().contains(Key.of("croppy", "station.skillet.sizzle")));
        assertTrue(result.availableSounds().contains(Key.of("croppy_cuisine", "station.parrilla.sizzle")));
        assertFalse(result.availableSounds().contains(Key.of("croppy", "station.cooking_pot.boil")));

        PaperResourcePackService service = new PaperResourcePackService(tempDir, new PluginConfig(), NoOpCroppyLogger.INSTANCE);
        service.setAvailableSounds(result.availableSounds());
        assertTrue(service.hasAvailableSound(Key.of("croppy", "station.skillet.sizzle")));
        assertFalse(service.hasAvailableSound(Key.of("croppy", "station.cooking_pot.boil")));
    }

    @Test
    void returnsEmptyAvailableSoundsWhenNoSoundsJsonPresent(@TempDir Path tempDir) throws Exception {
        Path basePack = tempDir.resolve("base");
        Files.createDirectories(basePack.resolve("assets/croppy"));
        Files.writeString(basePack.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":46,\"description\":\"test\"}}");

        Path outZip = tempDir.resolve("empty-sounds-pack.zip");
        new DefaultResourcePackCompiler(NoOpCroppyLogger.INSTANCE).compile(basePack, List.of(), outZip);

        PaperResourcePackService.SoundValidationResult result =
                PaperResourcePackService.indexAndValidateSounds(outZip, NoOpCroppyLogger.INSTANCE);
        assertEquals(0, result.missingOggCount());
        assertTrue(result.availableSounds().isEmpty());
    }

    @Test
    void pluginConfigParsesSoundModeAndSoundsExtractionCategory() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("resource-pack.sound-mode", "ALWAYS_CUSTOM");
        yaml.set("addons.extraction.sounds", true);

        PluginConfig config = new PluginConfig();
        config.load(yaml, NoOpCroppyLogger.INSTANCE);
        assertEquals(SoundPlaybackMode.ALWAYS_CUSTOM, config.getResourcePackSoundMode());
        assertTrue(config.getAddonExtractionPolicy().shouldExtract("sample-addon", AddonResourceCategory.SOUNDS));

        PluginConfig defaults = new PluginConfig();
        defaults.load(new YamlConfiguration(), NoOpCroppyLogger.INSTANCE);
        assertEquals(SoundPlaybackMode.AUTO, defaults.getResourcePackSoundMode());
        assertFalse(defaults.getAddonExtractionPolicy().shouldExtract("sample-addon", AddonResourceCategory.SOUNDS));
    }

    @Test
    void repositoryCompanionPackSoundsJsonHasZeroMissingOggReferences(@TempDir Path tempDir) throws Exception {
        Path repoPack = Path.of("..", "resourcepack");
        if (!Files.exists(repoPack.resolve("assets/croppy/sounds.json"))) {
            return;
        }
        Path outZip = tempDir.resolve("repo-pack.zip");
        new DefaultResourcePackCompiler(NoOpCroppyLogger.INSTANCE).compile(repoPack, List.of(), outZip);

        PaperResourcePackService.SoundValidationResult result =
                PaperResourcePackService.indexAndValidateSounds(outZip, NoOpCroppyLogger.INSTANCE);

        assertEquals(0, result.missingOggCount(), "All events in resourcepack/assets/croppy/sounds.json must reference existing .ogg files");
        assertEquals(27, result.availableSounds().size());
        assertTrue(result.availableSounds().contains(Key.of("croppy", "station.place")));
        assertTrue(result.availableSounds().contains(Key.of("croppy", "station.serve")));
        assertTrue(result.availableSounds().contains(Key.of("croppy", "station.cooking_pot.boil")));
        assertTrue(result.availableSounds().contains(Key.of("croppy", "station.skillet.sizzle")));
        assertTrue(result.availableSounds().contains(Key.of("croppy", "station.stove.burn")));
        assertTrue(result.availableSounds().contains(Key.of("croppy", "ui.recipe_book.open")));
    }
}
