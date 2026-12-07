package dev.darkblade.croppy.platform.paper.addon;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.sound.SoundCategory;
import dev.darkblade.croppy.api.sound.SoundDefinition;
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

import static org.junit.jupiter.api.Assertions.*;

class AddonSoundLifecycleTest {

    @Test
    void loadsAddonSoundsFromJarWithDiskOverridePreservesOnCoreReloadAndPurgesOnDisable(@TempDir Path tempDir) throws Exception {
        CroppyCore core = new CroppyCore(NoOpCroppyLogger.INSTANCE);
        core.initialize();

        Key coreSoundKey = Key.of("croppy", "station.place");
        core.getSoundRegistry().register(new SoundDefinition(
                coreSoundKey, coreSoundKey, Key.of("minecraft", "block.lantern.place"),
                SoundCategory.BLOCKS, 1.0f, 1.0f, 0.0f, true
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
                "sounds/barrel.yml", """
                        sounds:
                          barrel.creak:
                            sound: "winery:barrel.creak"
                            fallback: "minecraft:block.barrel.open"
                            volume: 0.7
                        """);

        // Disk override supersedes bundled JAR sound
        Path diskSoundFile = addonsDir.resolve("winery/sounds/barrel.yml");
        Files.createDirectories(diskSoundFile.getParent());
        Files.writeString(diskSoundFile, """
                sounds:
                  barrel.creak:
                    sound: "winery:barrel.creak_custom"
                    fallback: "minecraft:block.barrel.close"
                    volume: 0.9
                """, StandardCharsets.UTF_8);

        PaperAddonManager manager = new PaperAddonManager(null, core, addonsDir, null);
        manager.discoverAddons();
        assertTrue(manager.enableAddon("winery"));

        Key creakKey = Key.of("winery", "barrel.creak");
        assertTrue(core.getSoundRegistry().contains(creakKey));
        SoundDefinition loaded = core.getSoundRegistry().get(creakKey).orElseThrow();
        assertEquals(Key.of("winery", "barrel.creak_custom"), loaded.sound());
        assertEquals(0.9f, loaded.volume(), 0.001f);

        // Programmatic registration via AddonContext.getSoundRegistry()
        PaperAddonContext context = manager.getContext("winery").orElseThrow();
        Key progKey = Key.of("winery", "cork.pop");
        context.getSoundRegistry().register(new SoundDefinition(
                progKey, progKey, Key.of("minecraft", "entity.item.pickup"),
                SoundCategory.BLOCKS, 1.0f, 1.2f, 0.0f, true
        ));
        assertTrue(manager.isKeyOwnedByEnabledAddon(PaperAddonManager.AddonOwnedRegistry.SOUND, creakKey));
        assertTrue(manager.isKeyOwnedByEnabledAddon(PaperAddonManager.AddonOwnedRegistry.SOUND, progKey));

        // Core reload purges core sound and preserves addon sounds
        CroppyPlugin.purgeCoreOwnedRegistries(core, manager, null, null);
        assertFalse(core.getSoundRegistry().contains(coreSoundKey));
        assertTrue(core.getSoundRegistry().contains(creakKey));
        assertTrue(core.getSoundRegistry().contains(progKey));

        // Disable purges addon sounds cleanly in Phase 4
        assertTrue(manager.disableAddon("winery"));
        assertFalse(core.getSoundRegistry().contains(creakKey));
        assertFalse(core.getSoundRegistry().contains(progKey));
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
