package dev.darkblade.croppy.platform.paper.addon;

import dev.darkblade.croppy.api.guide.GuideDefinition;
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
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AddonGuideLifecycleTest {

    @Test
    void loadsAddonGuidesFromJarWithDiskOverridePreservesOnCoreReloadAndPurgesOnDisable(@TempDir Path tempDir) throws Exception {
        CroppyCore core = new CroppyCore(NoOpCroppyLogger.INSTANCE);
        core.initialize();

        Key coreGuideKey = Key.of("croppy", "core_intro");
        core.getGuideRegistry().register(new GuideDefinition(
                coreGuideKey, Key.of("croppy", "getting_started"), "Core Intro", "", "Croppy", null, 1, List.of("Hi")
        ));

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
                "guides/fermentation.yml", """
                        category: "brewing"
                        order: 50
                        icon: "minecraft:barrel"
                        title: "Jar Fermentation"
                        pages:
                          - "Bundled page"
                        """);

        // Disk override supersedes bundled JAR guide
        Path diskGuideFile = addonsDir.resolve("winery/guides/fermentation.yml");
        Files.createDirectories(diskGuideFile.getParent());
        Files.writeString(diskGuideFile, """
                category: "brewing"
                order: 25
                icon: "minecraft:barrel"
                title: "Disk Fermentation"
                pages:
                  - "Overridden page 1"
                  - "Overridden page 2"
                """, StandardCharsets.UTF_8);

        PaperAddonManager manager = new PaperAddonManager(null, core, addonsDir, null);
        manager.discoverAddons();
        assertTrue(manager.enableAddon("winery"));

        Key fermentationKey = Key.of("winery", "fermentation");
        assertTrue(core.getGuideRegistry().contains(fermentationKey));
        GuideDefinition loaded = core.getGuideRegistry().get(fermentationKey).orElseThrow();
        assertEquals("Disk Fermentation", loaded.title());
        assertEquals(2, loaded.pages().size());

        // Programmatic registration via AddonContext.getGuideRegistry()
        PaperAddonContext context = manager.getContext("winery").orElseThrow();
        Key progKey = Key.of("winery", "cellar_tips");
        context.getGuideRegistry().register(new GuideDefinition(
                progKey, Key.of("winery", "brewing"), "Cellar Tips", "", "Winery", null, 60, List.of("Tip 1")
        ));
        assertTrue(manager.isKeyOwnedByEnabledAddon(PaperAddonManager.AddonOwnedRegistry.GUIDE, fermentationKey));
        assertTrue(manager.isKeyOwnedByEnabledAddon(PaperAddonManager.AddonOwnedRegistry.GUIDE, progKey));

        // Core reload purges core guide and preserves addon guides
        CroppyPlugin.purgeCoreOwnedRegistries(core, manager, null, null);
        assertFalse(core.getGuideRegistry().contains(coreGuideKey));
        assertTrue(core.getGuideRegistry().contains(fermentationKey));
        assertTrue(core.getGuideRegistry().contains(progKey));

        // Disable purges addon guides cleanly in Phase 4
        assertTrue(manager.disableAddon("winery"));
        assertFalse(core.getGuideRegistry().contains(fermentationKey));
        assertFalse(core.getGuideRegistry().contains(progKey));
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
