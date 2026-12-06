package dev.darkblade.croppy.platform.paper.resourcepack;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.glyph.GlyphDisplayMode;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.core.addon.AddonResourceCategory;
import dev.darkblade.croppy.core.glyph.DefaultGlyphRegistry;
import dev.darkblade.croppy.core.glyph.GlyphFontCompiler;
import dev.darkblade.croppy.core.resourcepack.DefaultResourcePackCompiler;
import dev.darkblade.croppy.platform.paper.config.PluginConfig;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperResourcePackGlyphTest {

    @Test
    void tracksPerPlayerPackLoadStatusAcrossLifecycleEvents(@TempDir Path tempDir) {
        PluginConfig config = new PluginConfig();
        PaperResourcePackService service = new PaperResourcePackService(tempDir, config, NoOpCroppyLogger.INSTANCE);

        UUID playerId = UUID.randomUUID();
        assertFalse(service.hasLoadedPack(playerId));

        service.recordPackStatus(playerId, "Alex", PlayerResourcePackStatusEvent.Status.ACCEPTED);
        assertFalse(service.hasLoadedPack(playerId));

        service.recordPackStatus(playerId, "Alex", PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED);
        assertTrue(service.hasLoadedPack(playerId));

        service.recordPackStatus(playerId, "Alex", PlayerResourcePackStatusEvent.Status.DECLINED);
        assertFalse(service.hasLoadedPack(playerId));

        service.recordPackStatus(playerId, "Alex", PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED);
        assertTrue(service.hasLoadedPack(playerId));

        service.clearPlayerPackStatus(playerId);
        assertFalse(service.hasLoadedPack(playerId));
    }

    @Test
    void compilesGlyphFontIntoUnifiedZipAndValidatesTextures(@TempDir Path tempDir) throws Exception {
        Path basePack = tempDir.resolve("base");
        Files.createDirectories(basePack.resolve("assets/croppy/textures/gui/guides"));
        Files.writeString(basePack.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":46,\"description\":\"test\"}}");
        Files.write(basePack.resolve("assets/croppy/textures/gui/guides/present.png"), new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});

        DefaultGlyphRegistry registry = new DefaultGlyphRegistry();
        registry.register(new GlyphDefinition(
                Key.of("croppy", "guide/present"),
                Key.of("croppy", "gui/guides/present"),
                32,
                28,
                "[Present]"
        ));
        registry.register(new GlyphDefinition(
                Key.of("croppy", "guide/missing"),
                Key.of("croppy", "gui/guides/missing"),
                32,
                28,
                "[Missing]"
        ));

        Path staging = tempDir.resolve("staging");
        GlyphFontCompiler.compile(registry, staging);

        Path outZip = tempDir.resolve("croppy-unified-pack.zip");
        DefaultResourcePackCompiler compiler = new DefaultResourcePackCompiler(NoOpCroppyLogger.INSTANCE);
        compiler.compile(basePack, List.of(staging), outZip);

        try (ZipFile zip = new ZipFile(outZip.toFile())) {
            ZipEntry fontEntry = zip.getEntry(GlyphFontCompiler.FONT_ASSET_PATH);
            assertNotNull(fontEntry, "Compiled ZIP must include assets/croppy/font/glyphs.json");
            String json = new String(zip.getInputStream(fontEntry).readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(json.contains("\"file\": \"croppy:gui/guides/present.png\""));
            assertTrue(json.contains("\"file\": \"croppy:gui/guides/missing.png\""));
            assertTrue(json.contains("\"type\": \"space\""));
        }

        int missingCount = PaperResourcePackService.validateGlyphTextures(registry, outZip, NoOpCroppyLogger.INSTANCE);
        assertEquals(1, missingCount, "Should detect exactly 1 missing glyph texture");
    }

    @Test
    void pluginConfigParsesGlyphModeAndGlyphExtractionCategory() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("resource-pack.glyph-mode", "ALWAYS_GLYPH");
        yaml.set("addons.extraction.glyphs", true);

        PluginConfig config = new PluginConfig();
        config.load(yaml, NoOpCroppyLogger.INSTANCE);

        assertEquals(GlyphDisplayMode.ALWAYS_GLYPH, config.getResourcePackGlyphMode());
        assertTrue(config.getAddonExtractionPolicy().shouldExtract("sample-addon", AddonResourceCategory.GLYPHS));

        // Verify defaults
        PluginConfig defaults = new PluginConfig();
        defaults.load(new YamlConfiguration(), NoOpCroppyLogger.INSTANCE);
        assertEquals(GlyphDisplayMode.AUTO, defaults.getResourcePackGlyphMode());
        assertFalse(defaults.getAddonExtractionPolicy().shouldExtract("sample-addon", AddonResourceCategory.GLYPHS));
    }
}
