package dev.darkblade.croppy.core.glyph;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.identifier.Key;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java YAML loader for declarative {@link GlyphDefinition} files under {@code glyphs/}.
 *
 * <p>Supports both single-glyph documents (with top-level {@code id}, {@code texture},
 * {@code height}, {@code ascent}, {@code fallback}) and multi-glyph documents declaring a
 * {@code glyphs:} mapping keyed by glyph id.
 */
public final class YamlGlyphLoader {

    private final Yaml yaml;

    public YamlGlyphLoader() {
        this.yaml = new Yaml();
    }

    /**
     * Loads glyph definitions from a YAML file on disk using the default {@code croppy} namespace.
     */
    public List<GlyphDefinition> loadFile(Path filePath) throws IOException {
        return loadFile(filePath, Key.DEFAULT_NAMESPACE);
    }

    /**
     * Loads glyph definitions from a YAML file on disk using the given default namespace.
     */
    public List<GlyphDefinition> loadFile(Path filePath, String defaultNamespace) throws IOException {
        Objects.requireNonNull(filePath, "filePath cannot be null");
        String sourceName = filePath.getFileName() != null ? filePath.getFileName().toString() : filePath.toString();
        try (InputStream in = Files.newInputStream(filePath)) {
            return load(in, sourceName, defaultNamespace);
        }
    }

    /**
     * Loads glyph definitions from an {@link InputStream}.
     *
     * @param inputStream      YAML input stream
     * @param sourceName       diagnostic filename (also used as fallback id for single-glyph files)
     * @param defaultNamespace namespace applied to unnamespaced glyph and texture keys
     * @return immutable list of parsed glyph definitions
     */
    public List<GlyphDefinition> load(InputStream inputStream, String sourceName, String defaultNamespace) {
        Objects.requireNonNull(inputStream, "inputStream cannot be null");
        String ns = normalizeNamespace(defaultNamespace);
        Object raw;
        try {
            raw = yaml.load(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalArgumentException("Malformed YAML in glyph definition '" + sourceName + "': " + e.getMessage(), e);
        }

        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof Map<?, ?> rootMap)) {
            throw new IllegalArgumentException("Glyph YAML '" + sourceName + "' must have a mapping at root");
        }

        List<GlyphDefinition> definitions = new ArrayList<>();
        Object glyphsSection = rootMap.get("glyphs");
        if (glyphsSection != null) {
            if (!(glyphsSection instanceof Map<?, ?> glyphsMap)) {
                throw new IllegalArgumentException("Glyph YAML '" + sourceName + "' field 'glyphs' must be a mapping");
            }
            for (Map.Entry<?, ?> entry : glyphsMap.entrySet()) {
                String rawId = String.valueOf(entry.getKey()).trim();
                if (!(entry.getValue() instanceof Map<?, ?> entryMap)) {
                    throw new IllegalArgumentException(
                            "Glyph entry '" + rawId + "' in '" + sourceName + "' must be a mapping");
                }
                definitions.add(parseEntry(rawId, entryMap, ns, sourceName));
            }
        } else {
            String rawId = stringOrNull(rootMap.get("id"));
            if (rawId == null || rawId.isBlank()) {
                rawId = stripExtension(sourceName);
            }
            definitions.add(parseEntry(rawId, rootMap, ns, sourceName));
        }

        return List.copyOf(definitions);
    }

    private GlyphDefinition parseEntry(String rawId, Map<?, ?> map, String defaultNamespace, String sourceName) {
        if (rawId == null || rawId.isBlank()) {
            throw new IllegalArgumentException("Missing glyph 'id' in '" + sourceName + "'");
        }
        Key key = parseKey(rawId, defaultNamespace, "id", sourceName);

        String rawTexture = stringOrNull(map.get("texture"));
        if (rawTexture == null || rawTexture.isBlank()) {
            throw new IllegalArgumentException(
                    "Glyph '" + key + "' in '" + sourceName + "' is missing required 'texture' field");
        }
        Key textureKey = parseTextureKey(rawTexture, defaultNamespace, key, sourceName);

        int height = parseInt(map.get("height"), GlyphDefinition.DEFAULT_HEIGHT, "height", key, sourceName);
        int defaultAscent = Math.min(7, height);
        int ascent = parseInt(map.get("ascent"), defaultAscent, "ascent", key, sourceName);

        String fallback = stringOrNull(map.get("fallback"));
        return new GlyphDefinition(key, textureKey, height, ascent, fallback != null ? fallback : "");
    }

    private static Key parseKey(String raw, String defaultNamespace, String fieldName, String sourceName) {
        String trimmed = raw.trim();
        try {
            if (trimmed.contains(":")) {
                return Key.parse(trimmed);
            }
            return Key.of(defaultNamespace, trimmed);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Invalid glyph " + fieldName + " '" + raw + "' in '" + sourceName + "': " + e.getMessage(), e);
        }
    }

    private static Key parseTextureKey(String rawTexture, String defaultNamespace, Key glyphKey, String sourceName) {
        String normalized = rawTexture.trim();
        if (normalized.toLowerCase(Locale.ROOT).endsWith(".png")) {
            normalized = normalized.substring(0, normalized.length() - 4);
        }
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(
                    "Glyph '" + glyphKey + "' in '" + sourceName + "' has blank texture path");
        }
        try {
            if (normalized.contains(":")) {
                return Key.parse(normalized);
            }
            return Key.of(defaultNamespace, normalized);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Invalid texture key '" + rawTexture + "' on glyph '" + glyphKey + "' in '" + sourceName
                            + "': " + e.getMessage(), e);
        }
    }

    private static int parseInt(Object raw, int defaultValue, String fieldName, Key glyphKey, String sourceName) {
        if (raw == null) {
            return defaultValue;
        }
        if (raw instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(raw.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Invalid integer for '" + fieldName + "' on glyph '" + glyphKey + "' in '" + sourceName
                            + "': '" + raw + "'", e);
        }
    }

    private static String stringOrNull(Object raw) {
        return raw == null ? null : raw.toString();
    }

    private static String normalizeNamespace(String ns) {
        return (ns == null || ns.isBlank()) ? Key.DEFAULT_NAMESPACE : ns.trim().toLowerCase(Locale.ROOT);
    }

    private static String stripExtension(String filename) {
        if (filename == null || filename.isBlank()) {
            return "";
        }
        int slash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        String base = slash >= 0 ? filename.substring(slash + 1) : filename;
        int dot = base.lastIndexOf('.');
        return dot > 0 ? base.substring(0, dot) : base;
    }
}
