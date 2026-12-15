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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Compiles active core and addon {@link DefaultMessageCatalog} entries into Minecraft-compliant
 * {@code assets/<namespace>/lang/<mc_locale>.json} files for {@code HYBRID_RESOURCE_PACK} mode.
 */
public final class ResourcePackLangCompiler {

    private static final Pattern VALID_SEGMENT = Pattern.compile("^[a-z0-9_.-]+$");

    private static final Map<String, List<LocaleRef>> OFFICIAL_MINECRAFT_VARIANTS = Map.of(
            "es", List.of(
                    LocaleRef.of("es", "AR"),
                    LocaleRef.of("es", "CL"),
                    LocaleRef.of("es", "EC"),
                    LocaleRef.of("es", "ES"),
                    LocaleRef.of("es", "MX"),
                    LocaleRef.of("es", "UY"),
                    LocaleRef.of("es", "VE")
            ),
            "en", List.of(
                    LocaleRef.of("en", "AU"),
                    LocaleRef.of("en", "CA"),
                    LocaleRef.of("en", "GB"),
                    LocaleRef.of("en", "NZ"),
                    LocaleRef.of("en", "US")
            ),
            "pt", List.of(
                    LocaleRef.of("pt", "BR"),
                    LocaleRef.of("pt", "PT")
            ),
            "fr", List.of(
                    LocaleRef.of("fr", "CA"),
                    LocaleRef.of("fr", "FR")
            ),
            "de", List.of(
                    LocaleRef.of("de", "AT"),
                    LocaleRef.of("de", "CH"),
                    LocaleRef.of("de", "DE")
            ),
            "zh", List.of(
                    LocaleRef.of("zh", "CN"),
                    LocaleRef.of("zh", "HK"),
                    LocaleRef.of("zh", "TW")
            ),
            "it", List.of(
                    LocaleRef.of("it", "IT")
            ),
            "nl", List.of(
                    LocaleRef.of("nl", "BE"),
                    LocaleRef.of("nl", "NL")
            )
    );

    private ResourcePackLangCompiler() {
    }

    /**
     * Compiles all namespaces and locales from {@code catalog} into {@code outputPackRoot/assets/<ns>/lang/<mc_locale>.json},
     * expanding active languages into official Minecraft client regional variants by default.
     *
     * @param catalog        active message catalog
     * @param outputPackRoot pack root directory (will contain {@code assets/})
     * @return number of JSON language files written
     * @throws IOException if writing fails
     */
    public static int compile(DefaultMessageCatalog catalog, Path outputPackRoot) throws IOException {
        return compile(catalog, outputPackRoot, true, Map.of());
    }

    /**
     * Compiles all namespaces and locales from {@code catalog} into {@code outputPackRoot/assets/<ns>/lang/<mc_locale>.json}.
     *
     * @param catalog          active message catalog
     * @param outputPackRoot   pack root directory (will contain {@code assets/})
     * @param expandVariants   whether to expand active languages into official Minecraft regional variants
     * @param variantOverrides optional per-base-language overrides for target regional variants
     * @return number of JSON language files written
     * @throws IOException if writing fails
     */
    public static int compile(
            DefaultMessageCatalog catalog,
            Path outputPackRoot,
            boolean expandVariants,
            Map<String, List<LocaleRef>> variantOverrides
    ) throws IOException {
        Objects.requireNonNull(catalog, "catalog cannot be null");
        Objects.requireNonNull(outputPackRoot, "outputPackRoot cannot be null");
        Map<String, List<LocaleRef>> overrides = variantOverrides != null ? variantOverrides : Map.of();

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

            Set<LocaleRef> targetLocales = resolveTargetLocales(localeSnapshot.keySet(), expandVariants, overrides);
            Path langDir = outputPackRoot.resolve("assets").resolve(safeNamespace).resolve("lang");
            Files.createDirectories(langDir);

            for (LocaleRef locale : targetLocales) {
                String mcLocale = toMinecraftLocaleTag(locale);
                if (!VALID_SEGMENT.matcher(mcLocale).matches()) {
                    continue;
                }

                Map<String, String> entries = compileLocaleEntries(catalog, safeNamespace, locale, localeSnapshot, expandVariants);
                if (entries.isEmpty()) {
                    continue;
                }

                Path targetFile = langDir.resolve(mcLocale + ".json");
                Files.writeString(targetFile, toStrictJson(entries), StandardCharsets.UTF_8);
                filesWritten++;
            }
        }
        return filesWritten;
    }

    private static Set<LocaleRef> resolveTargetLocales(
            Set<LocaleRef> loadedLocales,
            boolean expandVariants,
            Map<String, List<LocaleRef>> overrides
    ) {
        Set<LocaleRef> targets = new LinkedHashSet<>(loadedLocales);
        if (!expandVariants) {
            return targets;
        }
        Set<String> activeLanguages = new LinkedHashSet<>();
        for (LocaleRef loaded : loadedLocales) {
            activeLanguages.add(loaded.language());
        }
        for (String lang : activeLanguages) {
            List<LocaleRef> variants = overrides.containsKey(lang)
                    ? overrides.get(lang)
                    : OFFICIAL_MINECRAFT_VARIANTS.get(lang);
            if (variants != null) {
                targets.addAll(variants);
            }
        }
        return targets;
    }

    private static Map<String, String> compileLocaleEntries(
            DefaultMessageCatalog catalog,
            String safeNamespace,
            LocaleRef locale,
            Map<LocaleRef, Map<String, String>> localeSnapshot,
            boolean expandVariants
    ) {
        Set<String> candidateKeys = new LinkedHashSet<>();
        if (!expandVariants) {
            Map<String, String> direct = localeSnapshot.get(locale);
            if (direct != null) {
                candidateKeys.addAll(direct.keySet());
            }
        } else {
            for (Map.Entry<LocaleRef, Map<String, String>> entry : localeSnapshot.entrySet()) {
                if (entry.getKey().language().equals(locale.language())) {
                    candidateKeys.addAll(entry.getValue().keySet());
                }
            }
        }

        Map<String, String> entries = new TreeMap<>();
        for (String localKey : candidateKeys) {
            if (localKey == null || localKey.isBlank()) {
                continue;
            }
            Optional<String> rawOpt = expandVariants
                    ? catalog.getTemplateWithinLanguage(locale, MessageKey.of(safeNamespace, localKey))
                    : Optional.ofNullable(localeSnapshot.getOrDefault(locale, Map.of()).get(localKey));
            if (rawOpt.isEmpty()) {
                continue;
            }
            String rawValue = rawOpt.get();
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
        return entries;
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
