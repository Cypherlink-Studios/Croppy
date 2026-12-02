package dev.darkblade.croppy.platform.paper.painting;

import dev.darkblade.croppy.api.addon.AddonDescription;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.painting.PaintingDefinition;
import dev.darkblade.croppy.core.CroppyCore;
import dev.darkblade.croppy.platform.paper.addon.PaperAddonContext;
import dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingScanner.ScanResult;
import dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingScanner.ScannedPainting;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class BootstrapPaintingBridgeTest {

    @AfterEach
    void tearDown() {
        BootstrapPaintingRegistryBridge.clear();
    }

    @Test
    @DisplayName("Populates CroppyCore PaintingRegistry and exposes owned keys to PaperAddonContext")
    void testBridgePopulatesCoreAndContext(@TempDir Path tempDir) {
        PaintingDefinition hostPainting = new PaintingDefinition(
                Key.of("croppy", "farm"), Key.of("croppy", "farm"), 1, 1, null, null, false);
        PaintingDefinition addonPainting = new PaintingDefinition(
                Key.of("winery", "cellar"), Key.of("winery", "cellar"), 2, 2, "<gold>Cellar</gold>", null, true);

        BootstrapPaintingRegistryBridge.setSnapshot(new ScanResult(List.of(
                new ScannedPainting(hostPainting, "croppy", "croppy:paintings/farm.yml"),
                new ScannedPainting(addonPainting, "winery", "winery:paintings/cellar.yml")
        ), List.of()));

        CroppyCore core = new CroppyCore();
        core.initialize();

        int populated = BootstrapPaintingRegistryBridge.populateRuntimeRegistry(core.getPaintingRegistry());
        assertEquals(2, populated);
        assertEquals(2, core.getPaintingRegistry().size());
        assertEquals(List.of(Key.of("winery", "cellar")),
                BootstrapPaintingRegistryBridge.getKeysOwnedByAddon("winery"));

        AddonDescription desc = new AddonDescription(
                "winery", "Winery", "1.0.0", "winery", Optional.empty(), List.of(), "", List.of(), List.of());
        PaperAddonContext context = new PaperAddonContext(desc, tempDir, NoOpCroppyLogger.INSTANCE, null, core);
        context.trackPainting(Key.of("winery", "cellar"));

        assertSame(core.getPaintingRegistry(), context.getPaintingRegistry());
        assertTrue(context.getRegisteredPaintings().contains(Key.of("winery", "cellar")));
    }

    @Test
    @DisplayName("Detects per-addon disk divergence when addon paintings change after bootstrap")
    void testPerAddonDiskDivergence(@TempDir Path dataDir) throws IOException {
        Path addonDir = dataDir.resolve("addons/winery");
        Files.createDirectories(addonDir.resolve("paintings"));
        Files.writeString(addonDir.resolve("addon.yml"), """
                id: "winery"
                name: "Winery"
                version: "1.0.0"
                namespace: "winery"
                """);
        Files.writeString(addonDir.resolve("paintings/cellar.yml"), """
                id: "cellar"
                width: 2
                height: 2
                """);

        BootstrapPaintingScanner scanner = new BootstrapPaintingScanner();
        BootstrapPaintingRegistryBridge.setSnapshot(scanner.scan(dataDir));
        assertFalse(BootstrapPaintingRegistryBridge.hasAddonDiskDivergence(dataDir, "winery", scanner));

        Files.writeString(addonDir.resolve("paintings/new_art.yml"), """
                id: "new_art"
                width: 1
                height: 1
                """);
        assertTrue(BootstrapPaintingRegistryBridge.hasAddonDiskDivergence(dataDir, "winery", scanner));
    }
}
