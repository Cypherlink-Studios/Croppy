package dev.darkblade.croppy.core.guide;

import dev.darkblade.croppy.api.guide.GuideDefinition;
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
 * Pure Java YAML loader for declarative Compendium {@link GuideDefinition} files under {@code guides/}.
 *
 * <p>Supports single-guide documents and multi-guide documents declaring a {@code guides:} mapping.
 */
public final class YamlGuideLoader {

    private final Yaml yaml;

    public YamlGuideLoader() {
        this.yaml = new Yaml();
    }

    public List<GuideDefinition> loadFile(Path filePath) throws IOException {
        return loadFile(filePath, Key.DEFAULT_NAMESPACE);
    }

    public List<GuideDefinition> loadFile(Path filePath, String defaultNamespace) throws IOException {
        Objects.requireNonNull(filePath, "filePath cannot be null");
        String sourceName = filePath.getFileName() != null ? filePath.getFileName().toString() : filePath.toString();
        try (InputStream in = Files.newInputStream(filePath)) {
            return load(in, sourceName, defaultNamespace);
        }
    }

    public List<GuideDefinition> load(InputStream inputStream, String sourceName, String defaultNamespace) {
        Objects.requireNonNull(inputStream, "inputStream cannot be null");
        String ns = normalizeNamespace(defaultNamespace);
        Object raw;
        try {
            raw = yaml.load(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalArgumentException("Malformed YAML in guide definition '" + sourceName + "': " + e.getMessage(), e);
        }

        if (raw == null) {
            return List.of();
        }
        if (!(raw instanceof Map<?, ?> rootMap)) {
            throw new IllegalArgumentException("Guide YAML '" + sourceName + "' must have a mapping at root");
        }

        List<GuideDefinition> definitions = new ArrayList<>();
        Object guidesSection = rootMap.get("guides");
        if (guidesSection != null) {
            if (!(guidesSection instanceof Map<?, ?> guidesMap)) {
                throw new IllegalArgumentException("Guide YAML '" + sourceName + "' field 'guides' must be a mapping");
            }
            for (Map.Entry<?, ?> entry : guidesMap.entrySet()) {
                String rawId = String.valueOf(entry.getKey()).trim();
                if (!(entry.getValue() instanceof Map<?, ?> entryMap)) {
                    throw new IllegalArgumentException(
                            "Guide entry '" + rawId + "' in '" + sourceName + "' must be a mapping");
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

    private GuideDefinition parseEntry(String rawId, Map<?, ?> map, String defaultNamespace, String sourceName) {
        if (rawId == null || rawId.isBlank()) {
            throw new IllegalArgumentException("Missing guide 'id' in '" + sourceName + "'");
        }
        Key key = parseKey(rawId, defaultNamespace, "id", sourceName);

        String rawCategory = stringOrNull(map.get("category"));
        Key category = (rawCategory == null || rawCategory.isBlank())
                ? Key.of(defaultNamespace, "general")
                : parseKey(rawCategory, defaultNamespace, "category", sourceName);

        String title = stringOrNull(map.get("title"));
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Guide '" + key + "' in '" + sourceName + "' is missing required 'title' field");
        }

        String subtitle = stringOrNull(map.get("subtitle"));
        String author = stringOrNull(map.get("author"));

        String rawIcon = stringOrNull(map.get("icon"));
        Key icon = (rawIcon == null || rawIcon.isBlank())
                ? GuideDefinition.DEFAULT_ICON
                : parseKey(rawIcon, defaultNamespace, "icon", sourceName);

        int order = parseInt(map.get("order"), 100, "order", key, sourceName);

        Object rawPages = map.get("pages");
        if (!(rawPages instanceof List<?> rawList) || rawList.isEmpty()) {
            throw new IllegalArgumentException("Guide '" + key + "' in '" + sourceName + "' must define a non-empty 'pages' list");
        }
        List<String> pages = new ArrayList<>(rawList.size());
        for (int i = 0; i < rawList.size(); i++) {
            Object item = rawList.get(i);
            if (item == null) {
                throw new IllegalArgumentException("Guide '" + key + "' in '" + sourceName + "' has null page at index " + i);
            }
            if (item instanceof List<?> lines) {
                StringBuilder joined = new StringBuilder();
                for (int j = 0; j < lines.size(); j++) {
                    if (j > 0) {
                        joined.append('\n');
                    }
                    joined.append(lines.get(j) == null ? "" : lines.get(j).toString());
                }
                pages.add(joined.toString());
            } else {
                pages.add(item.toString());
            }
        }

        return new GuideDefinition(key, category, title, subtitle, author, icon, order, pages);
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
                    "Invalid guide " + fieldName + " '" + raw + "' in '" + sourceName + "': " + e.getMessage(), e);
        }
    }

    private static int parseInt(Object raw, int defaultValue, String fieldName, Key guideKey, String sourceName) {
        if (raw == null) {
            return defaultValue;
        }
        if (raw instanceof Number num) {
            return num.intValue();
        }
        try {
            return Integer.parseInt(raw.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Invalid integer for '" + fieldName + "' on guide '" + guideKey + "' in '" + sourceName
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
