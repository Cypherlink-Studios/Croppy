package dev.darkblade.croppy.platform.paper.painting;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.painting.PaintingDefinition;
import dev.darkblade.croppy.api.painting.PaintingRegistry;
import dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingScanner.ScanResult;
import dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingScanner.ScannedPainting;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe bridge carrying custom painting definitions committed during Paper
 * {@code PluginBootstrap} into the runtime {@link CroppyPlugin} and addon subsystem.
 */
public final class BootstrapPaintingRegistryBridge {

    private static final AtomicReference<ScanResult> SNAPSHOT =
            new AtomicReference<>(new ScanResult(List.of(), List.of()));

    private BootstrapPaintingRegistryBridge() {
    }

    /**
     * Stores the bootstrap-committed painting snapshot for runtime synchronization.
     */
    public static void setSnapshot(ScanResult snapshot) {
        SNAPSHOT.set(snapshot != null ? snapshot : new ScanResult(List.of(), List.of()));
    }

    /**
     * Returns the current bootstrap-committed painting snapshot.
     */
    public static ScanResult getSnapshot() {
        return SNAPSHOT.get();
    }

    /**
     * Clears the stored snapshot (intended for isolated unit tests).
     */
    public static void clear() {
        SNAPSHOT.set(new ScanResult(List.of(), List.of()));
    }

    /**
     * Populates the runtime {@link PaintingRegistry} from the bootstrap snapshot,
     * skipping keys that are already present.
     *
     * @return the number of newly populated definitions
     */
    public static int populateRuntimeRegistry(PaintingRegistry registry) {
        Objects.requireNonNull(registry, "registry cannot be null");
        int count = 0;
        for (ScannedPainting entry : SNAPSHOT.get().paintings()) {
            PaintingDefinition def = entry.definition();
            if (!registry.contains(def.key())) {
                registry.register(def);
                count++;
            }
        }
        return count;
    }

    /**
     * Returns all bootstrap-committed painting keys owned by the given addon ID.
     */
    public static List<Key> getKeysOwnedByAddon(String addonId) {
        if (addonId == null || addonId.isBlank()) {
            return List.of();
        }
        List<Key> keys = new ArrayList<>();
        for (ScannedPainting entry : SNAPSHOT.get().paintings()) {
            if (addonId.equals(entry.ownerId())) {
                keys.add(entry.definition().key());
            }
        }
        return List.copyOf(keys);
    }

    /**
     * Checks whether on-disk host/addon painting definitions currently diverge from the
     * bootstrap-committed snapshot (meaning a server restart is required to apply changes).
     */
    public static boolean hasDiskDivergence(Path dataDirectory, BootstrapPaintingScanner scanner) {
        if (dataDirectory == null || scanner == null) {
            return false;
        }
        ScanResult current = scanner.scan(dataDirectory);
        Set<PaintingDefinition> committedSet = extractDefinitions(SNAPSHOT.get().paintings());
        Set<PaintingDefinition> currentSet = extractDefinitions(current.paintings());
        return !committedSet.equals(currentSet);
    }

    /**
     * Checks whether on-disk painting definitions for a specific addon diverge from the
     * bootstrap-committed snapshot for that addon.
     */
    public static boolean hasAddonDiskDivergence(Path dataDirectory, String addonId, BootstrapPaintingScanner scanner) {
        if (dataDirectory == null || addonId == null || addonId.isBlank() || scanner == null) {
            return false;
        }
        ScanResult current = scanner.scan(dataDirectory);
        Set<PaintingDefinition> committedSet = extractDefinitionsForOwner(SNAPSHOT.get().paintings(), addonId);
        Set<PaintingDefinition> currentSet = extractDefinitionsForOwner(current.paintings(), addonId);
        return !committedSet.equals(currentSet);
    }

    private static Set<PaintingDefinition> extractDefinitions(List<ScannedPainting> entries) {
        Set<PaintingDefinition> set = new HashSet<>();
        for (ScannedPainting entry : entries) {
            set.add(entry.definition());
        }
        return set;
    }

    private static Set<PaintingDefinition> extractDefinitionsForOwner(List<ScannedPainting> entries, String ownerId) {
        Set<PaintingDefinition> set = new HashSet<>();
        for (ScannedPainting entry : entries) {
            if (ownerId.equals(entry.ownerId())) {
                set.add(entry.definition());
            }
        }
        return set;
    }
}
