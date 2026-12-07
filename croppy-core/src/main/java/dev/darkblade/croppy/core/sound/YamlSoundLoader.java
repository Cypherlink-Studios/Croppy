package dev.darkblade.croppy.core.sound;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.sound.SoundCategory;
import dev.darkblade.croppy.api.sound.SoundDefinition;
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
 * Pure Java YAML loader for declarative {@link SoundDefinition} files under {@code sounds/}.
 *
 * <p>Supports both single-sound documents (top-level {@code id}, {@code sound}, {@code fallback},
 * {@code category}, {@code volume}, {@code pitch}, {@code pitch_variance}, {@code spatial}) and
 * multi-sound documents declaring a {@code sounds:} mapping keyed by sound id.
 */
public final class YamlSoundLoader {

    private final Yaml yaml;

    public YamlSoundLoader() {
        this.yaml = new Yaml();
    }

    /**
     * Loads sound definitions from a YAML file on disk using the default {@code croppy} namespace.
     */
    public List<SoundDefinition> loadFile(Path filePath) throws IOException {
        return loadFile(filePath, Key.DEFAULT_NAMESPACE);
    }

    /**
     * Loads sound definitions from a YAML file on disk using the given default namespace.
     */
    public List<SoundDefinition> loadFile(Path filePath, String defaultNamespace) throws IOException {
        Objects.requireNonNull(filePath, "filePath cannot be null");
        String sourceName = filePath.getFileName() != null ? filePath.getFileName().toString() : filePath.toString();
        try (InputStream in = Files.newInputStream(filePath)) {
            return load(in, sourceName, defaultNamespace);
        }
    }

    /**
     * Loads sound definitions from an {@link InputStream}.
     *
     * @param inputStream      YAML input stream
     * @param sourceName       diagnostic filename (also fallback id for single-sound documents)
     * @param defaultNamespace namespace applied to unnamespaced sound definition ids
     * @return immutable list of parsed sound definitions
     */
    public List<SoundDefinition> load(InputStream inputStream, String sourceName, String defaultNamespace) {
        Objects.requireNonNull(inputStream, "inputStream cannot be null");
        String ns = normalizeNamespace(defaultNamespace);
        Object raw;
        try {
            raw = yaml.load(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalArgumentException("Malformed YAML in sound definition '" + sourceName + "': " + e.getMessage(), e);
        }

        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof Map<?, ?> rootMap)) {
            throw new IllegalArgumentException("Sound YAML '" + sourceName + "' must have a mapping at root");
        }

        List<SoundDefinition> definitions = new ArrayList<>();
        Object soundsSection = rootMap.get("sounds");
        if (soundsSection != null) {
            if (!(soundsSection instanceof Map<?, ?> soundsMap)) {
                throw new IllegalArgumentException("Sound YAML '" + sourceName + "' field 'sounds' must be a mapping");
            }
            for (Map.Entry<?, ?> entry : soundsMap.entrySet()) {
                String rawId = String.valueOf(entry.getKey()).trim();
                if (!(entry.getValue() instanceof Map<?, ?> entryMap)) {
                    throw new IllegalArgumentException(
                            "Sound entry '" + rawId + "' in '" + sourceName + "' must be a mapping");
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

    private SoundDefinition parseEntry(String rawId, Map<?, ?> map, String defaultNamespace, String sourceName) {
        if (rawId == null || rawId.isBlank()) {
            throw new IllegalArgumentException("Missing sound 'id' in '" + sourceName + "'");
        }
        Key key = parseIdKey(rawId, defaultNamespace, sourceName);

        String rawSound = stringOrNull(map.get("sound"));
        if (rawSound == null || rawSound.isBlank()) {
            throw new IllegalArgumentException(
                    "Sound '" + key + "' in '" + sourceName + "' is missing required 'sound' field");
        }
        Key soundKey = SoundKeyNormalizer.normalize(rawSound, defaultNamespace)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid 'sound' key '" + rawSound + "' on sound '" + key + "' in '" + sourceName + "'"));

        Key fallbackKey = null;
        String rawFallback = stringOrNull(map.get("fallback"));
        if (rawFallback != null && !rawFallback.isBlank()) {
            fallbackKey = SoundKeyNormalizer.normalize(rawFallback, "minecraft")
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Invalid 'fallback' key '" + rawFallback + "' on sound '" + key + "' in '" + sourceName + "'"));
        }

        SoundCategory category = SoundCategory.parse(stringOrNull(map.get("category")));
        float volume = parseFloat(map.get("volume"), SoundDefinition.DEFAULT_VOLUME, "volume", key, sourceName);
        float pitch = parseFloat(map.get("pitch"), SoundDefinition.DEFAULT_PITCH, "pitch", key, sourceName);
        Object rawVariance = map.containsKey("pitch_variance") ? map.get("pitch_variance") : map.get("pitch-variance");
        float pitchVariance = parseFloat(rawVariance, SoundDefinition.DEFAULT_PITCH_VARIANCE, "pitch_variance", key, sourceName);
        boolean spatial = parseBoolean(map.get("spatial"), true, "spatial", key, sourceName);

        return new SoundDefinition(key, soundKey, fallbackKey, category, volume, pitch, pitchVariance, spatial);
    }

    private static Key parseIdKey(String raw, String defaultNamespace, String sourceName) {
        String trimmed = raw.trim();
        try {
            if (trimmed.contains(":")) {
                return Key.parse(trimmed.toLowerCase(Locale.ROOT));
            }
            return Key.of(defaultNamespace, trimmed.toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Invalid sound id '" + raw + "' in '" + sourceName + "': " + e.getMessage(), e);
        }
    }

    private static float parseFloat(Object raw, float defaultValue, String fieldName, Key soundKey, String sourceName) {
        if (raw == null) {
            return defaultValue;
        }
        if (raw instanceof Number n) {
            return n.floatValue();
        }
        try {
            return Float.parseFloat(raw.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Invalid numeric '" + fieldName + "' on sound '" + soundKey + "' in '" + sourceName + "': " + raw, e);
        }
    }

    private static boolean parseBoolean(Object raw, boolean defaultValue, String fieldName, Key soundKey, String sourceName) {
        if (raw == null) {
            return defaultValue;
        }
        if (raw instanceof Boolean b) {
            return b;
        }
        String text = raw.toString().trim().toLowerCase(Locale.ROOT);
        if ("true".equals(text)) {
            return true;
        }
        if ("false".equals(text)) {
            return false;
        }
        throw new IllegalArgumentException(
                "Invalid boolean '" + fieldName + "' on sound '" + soundKey + "' in '" + sourceName + "': " + raw);
    }

    private static String normalizeNamespace(String defaultNamespace) {
        if (defaultNamespace == null || defaultNamespace.isBlank()) {
            return Key.DEFAULT_NAMESPACE;
        }
        return defaultNamespace.trim().toLowerCase(Locale.ROOT);
    }

    private static String stringOrNull(Object raw) {
        return raw == null ? null : String.valueOf(raw).trim();
    }

    private static String stripExtension(String sourceName) {
        if (sourceName == null) {
            return "";
        }
        int dot = sourceName.lastIndexOf('.');
        return dot > 0 ? sourceName.substring(0, dot) : sourceName;
    }
}
