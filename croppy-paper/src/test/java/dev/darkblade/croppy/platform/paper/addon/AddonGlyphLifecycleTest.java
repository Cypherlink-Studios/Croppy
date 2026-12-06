package dev.darkblade.croppy.platform.paper.addon;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.core.CroppyCore;
import dev.darkblade.croppy.platform.paper.CroppyPlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AddonGlyphLifecycleTest {

    @Test
    void loadsAddonGlyphsFromJarWithDiskOverridePreservesOnCoreReloadAndPurgesOnDisable(@TempDir Path tempDir) throws Exception {
        CroppyCore core = new CroppyCore(NoOpCroppyLogger.INSTANCE);
        core.initialize();

        // Register a core-owned glyph
        Key coreGlyphKey = Key.of("croppy", "core_badge");
        core.getGlyphRegistry().register(new GlyphDefinition(
                coreGlyphKey, Key.of("croppy", "gui/core_badge"), 12, 10, "[Core]"
        ));

        // Create a declarative JAR addon bundling glyphs/icons.yml
        Path addonsDir = tempDir.resolve("addons");
        Files.createDirectories(addonsDir);
        Path jarPath = addonsDir.resolve("winery-addon.jar");
        writeJar(jarPath,
                "addon.yml", """
                        id: winery
                        name: Winery
                        version: 1.0.0
                        namespace: winery
                        """,
                "glyphs/icons.yml", """
                        glyphs:
                          barrel:
                            texture: "gui/barrel_jar"
                            height: 16
                            ascent: 12
                            fallback: "[Jar Barrel]"
                          bottle:
                            texture: "gui/bottle_jar"
                            height: 16
                            ascent: 12
                            fallback: "[Jar Bottle]"
                        """);

        // Place disk override for glyphs/icons.yml overriding barrel and omitting bottle
        Path diskGlyphFile = addonsDir.resolve("winery/glyphs/icons.yml");
        Files.createDirectories(diskGlyphFile.getParent());
        Files.writeString(diskGlyphFile, """
                glyphs:
                  barrel:
                    texture: "gui/barrel_disk"
                    height: 24
                    ascent: 20
                    fallback: "[Disk Barrel]"
                """, StandardCharsets.UTF_8);

        PaperAddonManager manager = new PaperAddonManager(null, core, addonsDir, null);
        manager.discoverAddons();
        assertTrue(manager.enableAddon("winery"));

        // Disk override took precedence over bundled JAR glyphs/icons.yml
        Key barrelKey = Key.of("winery", "barrel");
        assertTrue(core.getGlyphRegistry().contains(barrelKey));
        assertEquals(24, core.getGlyphRegistry().get(barrelKey).orElseThrow().height());
        assertEquals("[Disk Barrel]", core.getGlyphRegistry().get(barrelKey).orElseThrow().fallback());
        assertFalse(core.getGlyphRegistry().contains(Key.of("winery", "bottle")));

        // Programmatic registration via AddonContext.getGlyphRegistry() is also tracked
        PaperAddonContext context = manager.getContext("winery").orElseThrow();
        Key programmaticKey = Key.of("winery", "programmatic_icon");
        context.getGlyphRegistry().register(new GlyphDefinition(
                programmaticKey, Key.of("winery", "gui/prog"), 16, 12, "[Prog]"
        ));
        assertTrue(core.getGlyphRegistry().contains(programmaticKey));
        assertTrue(manager.isKeyOwnedByEnabledAddon(PaperAddonManager.AddonOwnedRegistry.GLYPH, barrelKey));
        assertTrue(manager.isKeyOwnedByEnabledAddon(PaperAddonManager.AddonOwnedRegistry.GLYPH, programmaticKey));

        // Core reload purges core-owned glyph while preserving addon-owned glyphs
        CroppyPlugin.purgeCoreOwnedRegistries(core, manager, null, null);
        assertFalse(core.getGlyphRegistry().contains(coreGlyphKey), "Core-owned glyph should be purged on core reload");
        assertTrue(core.getGlyphRegistry().contains(barrelKey), "Addon declarative glyph must survive core reload");
        assertTrue(core.getGlyphRegistry().contains(programmaticKey), "Addon programmatic glyph must survive core reload");

        // Disabling addon purges all addon-owned glyphs in Phase 4 decommissioning
        assertTrue(manager.disableAddon("winery"));
        assertFalse(core.getGlyphRegistry().contains(barrelKey));
        assertFalse(core.getGlyphRegistry().contains(programmaticKey));
        assertTrue(core.getGlyphRegistry().getCodepoint(barrelKey).isEmpty());
    }

    private static void writeJar(Path jarPath, String... nameContentPairs) throws IOException {
        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(jarPath))) {
            for (int i = 0; i < nameContentPairs.length; i += 2) {
                JarEntry entry = new JarEntry(nameContentPairs[i]);
                jos.putNextEntry(entry);
                jos.write(nameContentPairs[i + 1].getBytes(StandardCharsets.UTF_8));
                jos.closeEntry();
            }
        }
    }
}
