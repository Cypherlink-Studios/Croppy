package dev.darkblade.croppy.platform.paper.painting;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingScanner.ScanResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class BootstrapPaintingScannerTest {

    private final BootstrapPaintingScanner scanner = new BootstrapPaintingScanner();

    @AfterEach
    void tearDown() {
        BootstrapPaintingRegistryBridge.clear();
    }

    @Test
    @DisplayName("Discovers host, directory addon, and JAR addon paintings with disk-override precedence")
    void testHostAndAddonDiscoveryWithOverrides(@TempDir Path dataDir) throws IOException {
        // Host painting
        Path hostDir = dataDir.resolve("paintings");
        Files.createDirectories(hostDir);
        Files.writeString(hostDir.resolve("farm.yml"), """
                id: "farm_sunrise"
                width: 2
                height: 1
                placeable: true
                """);

        // Directory addon
        Path addonsDir = dataDir.resolve("addons");
        Path dirAddon = addonsDir.resolve("coffee-pack");
        Files.createDirectories(dirAddon.resolve("paintings"));
        Files.writeString(dirAddon.resolve("addon.yml"), """
                id: "coffee-pack"
                name: "Coffee Pack"
                version: "1.0.0"
                namespace: "coffee"
                """);
        Files.writeString(dirAddon.resolve("paintings/espresso_sign.yml"), """
                id: "espresso_sign"
                width: 1
                height: 1
                """);

        // JAR addon + disk override for one of two bundled paintings
        Path jarAddon = addonsDir.resolve("winery.jar");
        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(jarAddon))) {
            writeJarEntry(jos, "addon.yml", """
                    id: "winery"
                    name: "Winery"
                    version: "1.0.0"
                    namespace: "winery"
                    """);
            writeJarEntry(jos, "paintings/vineyard.yml", """
                    id: "vineyard"
                    width: 2
                    height: 2
                    placeable: false
                    """);
            writeJarEntry(jos, "paintings/cellar.yml", """
                    id: "cellar"
                    width: 3
                    height: 2
                    """);
        }
        Path diskOverrideDir = addonsDir.resolve("winery/paintings");
        Files.createDirectories(diskOverrideDir);
        Files.writeString(diskOverrideDir.resolve("vineyard.yml"), """
                id: "vineyard"
                width: 4
                height: 2
                placeable: true
                """);

        ScanResult result = scanner.scan(dataDir);
        assertTrue(result.warnings().isEmpty(), "Unexpected warnings: " + result.warnings());
        assertEquals(4, result.paintings().size());

        var byKey = result.byKey();
        assertTrue(byKey.get(Key.of("croppy", "farm_sunrise")).definition().placeable());
        assertEquals("coffee-pack", byKey.get(Key.of("coffee", "espresso_sign")).ownerId());
        assertEquals(4, byKey.get(Key.of("winery", "vineyard")).definition().width());
        assertTrue(byKey.get(Key.of("winery", "vineyard")).definition().placeable());
        assertEquals(3, byKey.get(Key.of("winery", "cellar")).definition().width());
    }

    @Test
    @DisplayName("Rejects invalid dimensions, cross-namespace claims, and duplicates without failing scan")
    void testValidationAndNamespaceProtection(@TempDir Path dataDir) throws IOException {
        Path addonsDir = dataDir.resolve("addons");
        Path dirAddon = addonsDir.resolve("bad-addon");
        Files.createDirectories(dirAddon.resolve("paintings"));
        Files.writeString(dirAddon.resolve("addon.yml"), """
                id: "bad-addon"
                name: "Bad Addon"
                version: "1.0.0"
                namespace: "bad"
                """);
        Files.writeString(dirAddon.resolve("paintings/reserved.yml"), """
                id: "croppy:hijack"
                width: 1
                height: 1
                """);
        Files.writeString(dirAddon.resolve("paintings/too_big.yml"), """
                id: "too_big"
                width: 20
                height: 1
                """);
        Files.writeString(dirAddon.resolve("paintings/valid_a.yml"), """
                id: "valid_art"
                width: 2
                height: 2
                """);
        Files.writeString(dirAddon.resolve("paintings/valid_b.yml"), """
                id: "valid_art"
                width: 1
                height: 1
                """);

        ScanResult result = scanner.scan(dataDir);
        assertEquals(1, result.paintings().size());
        assertEquals(Key.of("bad", "valid_art"), result.paintings().getFirst().definition().key());
        assertEquals(3, result.warnings().size());
    }

    @Test
    @DisplayName("Detects disk divergence after bootstrap snapshot is recorded")
    void testDiskDivergenceDetection(@TempDir Path dataDir) throws IOException {
        Path hostDir = dataDir.resolve("paintings");
        Files.createDirectories(hostDir);
        Files.writeString(hostDir.resolve("barn.yml"), """
                id: "barn"
                width: 1
                height: 1
                """);

        ScanResult initial = scanner.scan(dataDir);
        BootstrapPaintingRegistryBridge.setSnapshot(initial);
        assertFalse(BootstrapPaintingRegistryBridge.hasDiskDivergence(dataDir, scanner));

        Files.writeString(hostDir.resolve("barn.yml"), """
                id: "barn"
                width: 2
                height: 2
                """);
        assertTrue(BootstrapPaintingRegistryBridge.hasDiskDivergence(dataDir, scanner));
    }

    private static void writeJarEntry(JarOutputStream jos, String name, String content) throws IOException {
        jos.putNextEntry(new JarEntry(name));
        jos.write(content.getBytes(StandardCharsets.UTF_8));
        jos.closeEntry();
    }
}
