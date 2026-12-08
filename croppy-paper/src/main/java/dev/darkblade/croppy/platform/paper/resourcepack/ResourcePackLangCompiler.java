package dev.darkblade.croppy.platform.paper.resourcepack;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.i18n.MessageKey;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import dev.darkblade.croppy.core.i18n.I18nReferenceResolver;
import dev.darkblade.croppy.platform.paper.i18n.MiniMessageTranslatableCompiler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Compiles active core and addon {@link DefaultMessageCatalog} entries into Minecraft-compliant
 * {@code assets/<namespace>/lang/<mc_locale>.json} files for {@code HYBRID_RESOURCE_PACK} mode.
 */
public final class ResourcePackLangCompiler {

    private static final Pattern VALID_SEGMENT = Pattern.compile("^[a-z0-9_.-]+$");

    private ResourcePackLangCompiler() {
    }

    /**
     * Compiles all namespaces and locales from {@code catalog} into {@code outputPackRoot/assets/<ns>/lang/<mc_locale>.json}.
     *
     * @param catalog        active message catalog
     * @param outputPackRoot pack root directory (will contain {@code assets/})
     * @return number of JSON language files written
     * @throws IOException if writing fails
     */
    public static int compile(DefaultMessageCatalog catalog, Path outputPackRoot) throws IOException {
        Objects.requireNonNull(catalog, "catalog cannot be null");
        Objects.requireNonNull(outputPackRoot, "outputPackRoot cannot be null");

        int filesWritten = 0;
        for (String namespace : catalog.getNamespaces()) {
            String safeNamespace = namespace.toLowerCase(Locale.ROOT);
            if (!VALID_SEGMENT.matcher(safeNamespace).matches()) {
                continue;
            }
            Map<LocaleRef, Map<String, String>> localeSnapshot = catalog.getCatalogSnapshot(namespace);
            if (localeSnapshot.isEmpty()) {
                continue;
            }

            Path langDir = outputPackRoot.resolve("assets").resolve(safeNamespace).resolve("lang");
            Files.createDirectories(langDir);

            for (Map.Entry<LocaleRef, Map<String, String>> localeEntry : localeSnapshot.entrySet()) {
                LocaleRef locale = localeEntry.getKey();
                String mcLocale = toMinecraftLocaleTag(locale);
                if (!VALID_SEGMENT.matcher(mcLocale).matches()) {
                    continue;
                }

                Map<String, String> entries = new TreeMap<>();
                for (Map.Entry<String, String> msgEntry : localeEntry.getValue().entrySet()) {
                    String localKey = msgEntry.getKey();
                    String rawValue = msgEntry.getValue();
                    if (localKey == null || localKey.isBlank() || rawValue == null) {
                        continue;
                    }
                    String resolved = I18nReferenceResolver.resolveInline(catalog, locale, safeNamespace, rawValue);
                    String rpKey = MiniMessageTranslatableCompiler.toResourcePackKey(MessageKey.of(safeNamespace, localKey));

                    if (resolved.contains("\n")) {
                        String[] lines = resolved.split("\n", -1);
                        for (int i = 0; i < lines.length; i++) {
                            entries.put(rpKey + "." + i, MiniMessageTranslatableCompiler.toPlainText(lines[i]));
                        }
                        entries.put(rpKey, MiniMessageTranslatableCompiler.toPlainText(resolved));
                    } else {
                        String plain = MiniMessageTranslatableCompiler.toPlainText(resolved);
                        entries.put(rpKey, plain);
                        String paintingAlias = toPaintingVariantLangKey(safeNamespace, localKey);
                        if (paintingAlias != null) {
                            entries.put(paintingAlias, plain);
                        }
                    }
                }

                Path targetFile = langDir.resolve(mcLocale + ".json");
                Files.writeString(targetFile, toStrictJson(entries), StandardCharsets.UTF_8);
                filesWritten++;
            }
        }
        return filesWritten;
    }

    /**
     * Converts a {@link LocaleRef} into Minecraft's lowercase underscore filename tag (e.g. {@code en_us}).
     */
    public static String toMinecraftLocaleTag(LocaleRef locale) {
        Objects.requireNonNull(locale, "locale cannot be null");
        return locale.toUnderscoreTag().toLowerCase(Locale.ROOT);
    }

    /**
     * Maps {@code content.painting.<val>.title} or {@code .author} in a namespace to the
     * Minecraft painting variant lang key {@code painting.<ns>.<val>.title} / {@code .author}.
     */
    static String toPaintingVariantLangKey(String namespace, String localKey) {
        if (localKey == null || !localKey.startsWith("content.painting.")) {
            return null;
        }
        String rest = localKey.substring("content.painting.".length());
        int dot = rest.lastIndexOf('.');
        if (dot <= 0 || dot >= rest.length() - 1) {
            return null;
        }
        String val = rest.substring(0, dot);
        String field = rest.substring(dot + 1);
        if (!"title".equals(field) && !"author".equals(field)) {
            return null;
        }
        return "painting." + namespace + "." + val + "." + field;
    }

    static String toStrictJson(Map<String, String> entries) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        int i = 0;
        int size = entries.size();
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            sb.append("  \"").append(escapeJson(entry.getKey())).append("\": \"")
                    .append(escapeJson(entry.getValue())).append("\"");
            if (i < size - 1) {
                sb.append(",");
            }
            sb.append("\n");
            i++;
        }
        sb.append("}\n");
        return sb.toString();
    }

    private static String escapeJson(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }
}
