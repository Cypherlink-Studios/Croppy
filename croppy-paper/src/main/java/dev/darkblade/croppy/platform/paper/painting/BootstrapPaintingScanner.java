package dev.darkblade.croppy.platform.paper.painting;

import dev.darkblade.croppy.api.addon.AddonDescription;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.painting.PaintingDefinition;
import dev.darkblade.croppy.core.addon.YamlAddonDescriptionLoader;
import dev.darkblade.croppy.core.painting.YamlPaintingLoader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * Lightweight, fail-safe scanner discovering declarative {@code paintings/*.yml} definitions
 * from host and addon sources during server bootstrap without instantiating addon ClassLoaders.
 */
public final class BootstrapPaintingScanner {

    public static final String HOST_OWNER_ID = "croppy";

    private final YamlPaintingLoader paintingLoader;
    private final YamlAddonDescriptionLoader descriptionLoader;

    public BootstrapPaintingScanner() {
        this(new YamlPaintingLoader(), new YamlAddonDescriptionLoader());
    }

    public BootstrapPaintingScanner(YamlPaintingLoader paintingLoader, YamlAddonDescriptionLoader descriptionLoader) {
        this.paintingLoader = Objects.requireNonNull(paintingLoader, "paintingLoader cannot be null");
        this.descriptionLoader = Objects.requireNonNull(descriptionLoader, "descriptionLoader cannot be null");
    }

    /**
     * Scanned painting entry paired with its owning source ID and origin label.
     */
    public record ScannedPainting(
            PaintingDefinition definition,
            String ownerId,
            String sourceDescription
    ) {
        public ScannedPainting {
            Objects.requireNonNull(definition, "definition cannot be null");
            Objects.requireNonNull(ownerId, "ownerId cannot be null");
            sourceDescription = sourceDescription != null ? sourceDescription : "";
        }

        public boolean isAddonOwned() {
            return !HOST_OWNER_ID.equals(ownerId);
        }
    }

    /**
     * Immutable scan outcome containing validated painting entries and non-fatal diagnostic warnings.
     */
    public record ScanResult(
            List<ScannedPainting> paintings,
            List<String> warnings
    ) {
        public ScanResult {
            paintings = paintings == null ? List.of() : List.copyOf(paintings);
            warnings = warnings == null ? List.of() : List.copyOf(warnings);
        }

        public Map<Key, ScannedPainting> byKey() {
            Map<Key, ScannedPainting> map = new LinkedHashMap<>();
            for (ScannedPainting entry : paintings) {
                map.put(entry.definition().key(), entry);
            }
            return Map.copyOf(map);
        }
    }

    private record DiscoveredAddon(AddonDescription description, Path sourcePath, boolean directoryAddon) {
    }

    /**
     * Scans {@code dataDirectory/paintings} and {@code dataDirectory/addons} for valid painting definitions.
     */
    public ScanResult scan(Path dataDirectory) {
        if (dataDirectory == null) {
            return new ScanResult(List.of(), List.of());
        }

        List<ScannedPainting> collected = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Set<Key> seenKeys = new HashSet<>();

        // 1. Host paintings (plugins/Croppy/paintings/)
        Path hostPaintingsDir = dataDirectory.resolve("paintings");
        scanDirectoryPaintings(hostPaintingsDir, HOST_OWNER_ID, HOST_OWNER_ID, Map.of(), seenKeys, collected, warnings);

        // 2. Discover addon manifests first so namespace ownership can be validated deterministically
        Path addonsDir = dataDirectory.resolve("addons");
        if (!Files.exists(addonsDir) || !Files.isDirectory(addonsDir)) {
            return new ScanResult(collected, warnings);
        }

        List<DiscoveredAddon> addons = discoverAddons(addonsDir, warnings);
        Map<String, String> namespaceOwners = new HashMap<>();
        namespaceOwners.put(HOST_OWNER_ID, HOST_OWNER_ID);
        for (DiscoveredAddon addon : addons) {
            String ns = addon.description().namespace().toLowerCase(Locale.ROOT);
            namespaceOwners.putIfAbsent(ns, addon.description().id());
        }

        // 3. Scan each addon's paintings/ (with disk overrides for JAR/ZIP archives)
        for (DiscoveredAddon addon : addons) {
            AddonDescription desc = addon.description();
            if (addon.directoryAddon()) {
                Path addonPaintingsDir = addon.sourcePath().resolve("paintings");
                scanDirectoryPaintings(
                        addonPaintingsDir, desc.namespace(), desc.id(), namespaceOwners, seenKeys, collected, warnings);
            } else {
                Path diskPaintingsDir = addonsDir.resolve(desc.id()).resolve("paintings");
                Set<String> diskOverrides = scanDirectoryPaintings(
                        diskPaintingsDir, desc.namespace(), desc.id(), namespaceOwners, seenKeys, collected, warnings);
                scanArchivePaintings(
                        addon.sourcePath(), desc, diskOverrides, namespaceOwners, seenKeys, collected, warnings);
            }
        }

        return new ScanResult(collected, warnings);
    }

    private List<DiscoveredAddon> discoverAddons(Path addonsDir, List<String> warnings) {
        List<Path> entries = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(addonsDir)) {
            for (Path entry : stream) {
                entries.add(entry);
            }
        } catch (IOException e) {
            warnings.add("Failed to scan addons directory during bootstrap: " + e.getMessage());
            return List.of();
        }
        entries.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));

        List<DiscoveredAddon> discovered = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        for (Path entry : entries) {
            String fileName = entry.getFileName().toString();
            try {
                if (Files.isDirectory(entry)) {
                    Path manifest = entry.resolve("addon.yml");
                    if (Files.exists(manifest) && Files.isRegularFile(manifest)) {
                        AddonDescription desc = descriptionLoader.load(manifest);
                        if (seenIds.add(desc.id())) {
                            discovered.add(new DiscoveredAddon(desc, entry, true));
                        }
                    }
                } else if (isArchive(fileName)) {
                    try (JarFile jar = new JarFile(entry.toFile())) {
                        JarEntry manifest = jar.getJarEntry("addon.yml");
                        if (manifest != null) {
                            try (InputStream in = jar.getInputStream(manifest)) {
                                AddonDescription desc = descriptionLoader.load(in, fileName + "!/addon.yml");
                                if (seenIds.add(desc.id())) {
                                    discovered.add(new DiscoveredAddon(desc, entry, false));
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) {
                warnings.add("Failed to inspect addon '" + fileName + "' for paintings during bootstrap: " + e.getMessage());
            }
        }
        return discovered;
    }

    private Set<String> scanDirectoryPaintings(
            Path paintingsDir,
            String defaultNamespace,
            String ownerId,
            Map<String, String> namespaceOwners,
            Set<Key> seenKeys,
            List<ScannedPainting> collected,
            List<String> warnings
    ) {
        if (paintingsDir == null || !Files.exists(paintingsDir) || !Files.isDirectory(paintingsDir)) {
            return Set.of();
        }

        Set<String> loadedRelativePaths = new HashSet<>();
        List<Path> yamlFiles;
        try (Stream<Path> stream = Files.walk(paintingsDir)) {
            yamlFiles = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> isYaml(p.getFileName().toString()))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            warnings.add("Failed to walk paintings directory '" + paintingsDir + "': " + e.getMessage());
            return Set.of();
        }

        for (Path file : yamlFiles) {
            String rel = paintingsDir.relativize(file).toString().replace('\\', '/');
            loadedRelativePaths.add(rel);
            String sourceDesc = ownerId + ":paintings/" + rel;
            try (InputStream in = Files.newInputStream(file)) {
                PaintingDefinition def = paintingLoader.load(in, defaultNamespace, sourceDesc);
                tryAcceptPainting(def, ownerId, defaultNamespace, sourceDesc, namespaceOwners, seenKeys, collected, warnings);
            } catch (Exception e) {
                warnings.add("Skipping painting '" + sourceDesc + "': " + e.getMessage());
            }
        }
        return loadedRelativePaths;
    }

    private void scanArchivePaintings(
            Path archivePath,
            AddonDescription desc,
            Set<String> diskOverrideRelatives,
            Map<String, String> namespaceOwners,
            Set<Key> seenKeys,
            List<ScannedPainting> collected,
            List<String> warnings
    ) {
        try (JarFile jar = new JarFile(archivePath.toFile())) {
            List<JarEntry> entries = new ArrayList<>();
            Enumeration<JarEntry> raw = jar.entries();
            while (raw.hasMoreElements()) {
                JarEntry entry = raw.nextElement();
                String name = entry.getName().replace('\\', '/');
                if (!entry.isDirectory() && name.startsWith("paintings/") && isYaml(name)) {
                    entries.add(entry);
                }
            }
            entries.sort(Comparator.comparing(e -> e.getName().replace('\\', '/')));

            for (JarEntry entry : entries) {
                String name = entry.getName().replace('\\', '/');
                String rel = name.substring("paintings/".length());
                if (diskOverrideRelatives.contains(rel)) {
                    continue;
                }
                String sourceDesc = desc.id() + "!/" + name;
                try (InputStream in = jar.getInputStream(entry)) {
                    PaintingDefinition def = paintingLoader.load(in, desc.namespace(), sourceDesc);
                    tryAcceptPainting(def, desc.id(), desc.namespace(), sourceDesc, namespaceOwners, seenKeys, collected, warnings);
                } catch (Exception e) {
                    warnings.add("Skipping painting '" + sourceDesc + "': " + e.getMessage());
                }
            }
        } catch (IOException e) {
            warnings.add("Failed to read paintings from archive '" + archivePath.getFileName() + "': " + e.getMessage());
        }
    }

    private static void tryAcceptPainting(
            PaintingDefinition def,
            String ownerId,
            String ownerNamespace,
            String sourceDesc,
            Map<String, String> namespaceOwners,
            Set<Key> seenKeys,
            List<ScannedPainting> collected,
            List<String> warnings
    ) {
        if (!HOST_OWNER_ID.equals(ownerId)) {
            String keyNs = def.key().namespace().toLowerCase(Locale.ROOT);
            String expectedNs = ownerNamespace.toLowerCase(Locale.ROOT);
            if (HOST_OWNER_ID.equals(keyNs) && !HOST_OWNER_ID.equals(expectedNs)) {
                warnings.add("Addon '" + ownerId + "' attempted to register painting '" + def.key()
                        + "' in reserved namespace 'croppy' (" + sourceDesc + "). Rejected.");
                return;
            }
            String claimedBy = namespaceOwners.get(keyNs);
            if (claimedBy != null && !claimedBy.equals(ownerId)) {
                warnings.add("Addon '" + ownerId + "' attempted to register painting '" + def.key()
                        + "' in namespace owned by '" + claimedBy + "' (" + sourceDesc + "). Rejected.");
                return;
            }
        }

        if (!seenKeys.add(def.key())) {
            warnings.add("Duplicate painting key '" + def.key() + "' in " + sourceDesc + ". Skipping.");
            return;
        }

        collected.add(new ScannedPainting(def, ownerId, sourceDesc));
    }

    private static boolean isArchive(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        return lower.endsWith(".jar") || lower.endsWith(".zip");
    }

    private static boolean isYaml(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".yml") || lower.endsWith(".yaml");
    }
}
