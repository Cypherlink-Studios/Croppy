package dev.darkblade.croppy.core.painting;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.painting.PaintingDefinition;
import dev.darkblade.croppy.api.painting.PaintingRegistry;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Parses and validates YAML configuration files for {@link PaintingDefinition}s.
 */
public final class YamlPaintingLoader {

    private final Yaml yaml;
    private final CroppyLogger defaultLogger;

    public YamlPaintingLoader() {
        this(NoOpCroppyLogger.INSTANCE);
    }

    public YamlPaintingLoader(CroppyLogger defaultLogger) {
        LoaderOptions options = new LoaderOptions();
        this.yaml = new Yaml(new SafeConstructor(options));
        this.defaultLogger = defaultLogger != null ? defaultLogger : NoOpCroppyLogger.INSTANCE;
    }

    /**
     * Parses a single painting definition using {@code "croppy"} as the default namespace.
     */
    public PaintingDefinition load(InputStream in, String sourceName) {
        return load(in, "croppy", sourceName);
    }

    /**
     * Parses a single painting definition from an input stream.
     *
     * @param in               YAML input stream
     * @param defaultNamespace fallback namespace when {@code id} or {@code asset-id} omits a namespace
     * @param sourceName       diagnostic source label
     * @return validated immutable {@link PaintingDefinition}
     * @throws IllegalArgumentException if required fields are missing or invalid
     */
    @SuppressWarnings("unchecked")
    public PaintingDefinition load(InputStream in, String defaultNamespace, String sourceName) {
        Objects.requireNonNull(in, "Input stream cannot be null");
        String ns = (defaultNamespace == null || defaultNamespace.isBlank()) ? "croppy" : defaultNamespace.trim();

        Object loaded = yaml.load(in);
        if (!(loaded instanceof Map<?, ?> rawMap)) {
            throw new IllegalArgumentException("YAML content in " + sourceName + " must be a key-value mapping");
        }
        Map<String, Object> root = (Map<String, Object>) rawMap;

        String idStr = getString(root, "id", null);
        if (idStr == null || idStr.isBlank()) {
            throw new IllegalArgumentException("Missing or empty 'id' field in painting definition " + sourceName);
        }
        Key key = parseKey(idStr, ns);

        String assetStr = getString(root, "asset-id", getString(root, "asset_id", null));
        Key assetId = (assetStr != null && !assetStr.isBlank()) ? parseKey(assetStr, key.namespace()) : key;

        int width = requireInt(root, "width", sourceName, key);
        int height = requireInt(root, "height", sourceName, key);

        String title = getString(root, "title", null);
        String author = getString(root, "author", null);
        boolean placeable = getBoolean(root, "placeable", false);

        try {
            return new PaintingDefinition(key, assetId, width, height, title, author, placeable);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(e.getMessage() + " in " + sourceName, e);
        }
    }

    /**
     * Parses a painting definition from a file on disk.
     */
    public PaintingDefinition load(Path filePath, String defaultNamespace) throws IOException {
        Objects.requireNonNull(filePath, "filePath cannot be null");
        try (InputStream in = Files.newInputStream(filePath)) {
            return load(in, defaultNamespace, filePath.getFileName().toString());
        }
    }

    /**
     * Recursively loads all {@code .yml}/{@code .yaml} painting definitions from a directory into {@code registry}.
     */
    public int loadDirectory(Path dir, String defaultNamespace, CroppyLogger logger, PaintingRegistry registry) {
        CroppyLogger log = logger != null ? logger : defaultLogger;
        Objects.requireNonNull(registry, "registry cannot be null");
        if (dir == null || !Files.exists(dir) || !Files.isDirectory(dir)) {
            return 0;
        }

        int count = 0;
        try (Stream<Path> stream = Files.walk(dir)) {
            List<Path> files = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String name = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                        return name.endsWith(".yml") || name.endsWith(".yaml");
                    })
                    .sorted()
                    .toList();

            for (Path file : files) {
                try {
                    PaintingDefinition def = load(file, defaultNamespace);
                    registry.register(def);
                    count++;
                } catch (Exception e) {
                    log.warn(LogChannel.LOADER,
                            "Failed to load painting definition from " + dir.relativize(file) + ": " + e.getMessage());
                }
            }
        } catch (IOException e) {
            log.error(LogChannel.LOADER, "Failed to scan paintings directory: " + dir, e);
        }
        return count;
    }

    private static Key parseKey(String raw, String fallbackNamespace) {
        String trimmed = raw.trim();
        return trimmed.contains(":") ? Key.parse(trimmed) : Key.of(fallbackNamespace, trimmed);
    }

    private static int requireInt(Map<String, Object> root, String field, String sourceName, Key key) {
        Object val = root.get(field);
        if (val == null) {
            throw new IllegalArgumentException("Missing '" + field + "' field for painting " + key + " in " + sourceName);
        }
        if (val instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(val.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Invalid integer for '" + field + "' in painting " + key + " (" + sourceName + "): " + val, e);
        }
    }

    private static String getString(Map<String, Object> root, String key, String def) {
        Object val = root.get(key);
        return val != null ? val.toString().trim() : def;
    }

    private static boolean getBoolean(Map<String, Object> root, String key, boolean def) {
        Object val = root.get(key);
        if (val instanceof Boolean b) {
            return b;
        }
        if (val != null) {
            String s = val.toString().trim().toLowerCase(java.util.Locale.ROOT);
            if ("true".equals(s)) return true;
            if ("false".equals(s)) return false;
        }
        return def;
    }
}
