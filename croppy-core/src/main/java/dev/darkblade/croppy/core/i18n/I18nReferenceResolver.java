package dev.darkblade.croppy.core.i18n;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.i18n.MessageKey;
import dev.darkblade.croppy.api.i18n.TranslationProvider;
import dev.darkblade.croppy.api.identifier.Key;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-core utility for resolving explicit {@code <i18n:key>} / {@code <i18n:namespace:key>}
 * references and implicit namespace-scoped content override keys ({@code content.<type>.<val>.*})
 * against a {@link TranslationProvider}.
 */
public final class I18nReferenceResolver {

    /**
     * Matches {@code <i18n:local.key>} or {@code <i18n:namespace:local.key>}.
     */
    public static final Pattern I18N_TAG_PATTERN = Pattern.compile("<i18n:([a-zA-Z0-9_.-]+(?::[a-zA-Z0-9_.-]+)?)>");
    private static final int MAX_RECURSION_DEPTH = 3;

    private I18nReferenceResolver() {
    }

    /**
     * Returns whether the given string contains at least one {@code <i18n:...>} tag.
     */
    public static boolean containsReference(String raw) {
        return raw != null && I18N_TAG_PATTERN.matcher(raw).find();
    }

    /**
     * Parses a full-value {@code <i18n:...>} reference if the trimmed input consists solely of one tag.
     *
     * @param raw              raw YAML string
     * @param defaultNamespace namespace assumed when the tag omits a namespace prefix
     * @return resolved {@link MessageKey}, or empty if input is not a standalone reference
     */
    public static Optional<MessageKey> parseStandaloneReference(String raw, String defaultNamespace) {
        if (raw == null) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        Matcher matcher = I18N_TAG_PATTERN.matcher(trimmed);
        if (matcher.matches()) {
            return Optional.of(parseKey(matcher.group(1), defaultNamespace));
        }
        return Optional.empty();
    }

    /**
     * Resolves all explicit {@code <i18n:...>} tags (both standalone and inline) in {@code raw},
     * expanding nested tags up to {@value #MAX_RECURSION_DEPTH} levels.
     * Missing keys fall back to {@code <missing:ns:key>}.
     *
     * @param provider         translation provider
     * @param locale           target locale
     * @param defaultNamespace default namespace when tag omits one
     * @param raw              raw YAML string
     * @return resolved string (or {@code raw} unchanged when no tags are present)
     */
    public static String resolveInline(TranslationProvider provider, LocaleRef locale, String defaultNamespace, String raw) {
        if (raw == null || provider == null || !containsReference(raw)) {
            return raw;
        }
        return resolveRecursive(provider, locale, defaultNamespace, raw, 0);
    }

    private static String resolveRecursive(TranslationProvider provider, LocaleRef locale, String defaultNamespace, String input, int depth) {
        if (depth >= MAX_RECURSION_DEPTH) {
            return input;
        }
        Matcher matcher = I18N_TAG_PATTERN.matcher(input);
        if (!matcher.find()) {
            return input;
        }
        StringBuilder sb = new StringBuilder();
        matcher.reset();
        while (matcher.find()) {
            MessageKey key = parseKey(matcher.group(1), defaultNamespace);
            String resolved = provider.getTemplate(locale, key)
                    .orElse("<missing:" + key.asString() + ">");
            if (containsReference(resolved) && depth + 1 < MAX_RECURSION_DEPTH) {
                resolved = resolveRecursive(provider, locale, key.namespace(), resolved, depth + 1);
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(resolved));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * Resolves a list of YAML lines where any line may be a standalone {@code <i18n:...>} pointing
     * to a multi-line YAML list/string, or contain inline {@code <i18n:...>} tags.
     */
    public static List<String> resolveLines(TranslationProvider provider, LocaleRef locale, String defaultNamespace, List<String> rawLines) {
        if (rawLines == null || rawLines.isEmpty() || provider == null) {
            return rawLines == null ? List.of() : List.copyOf(rawLines);
        }
        List<String> resolved = new ArrayList<>(rawLines.size());
        for (String line : rawLines) {
            Optional<MessageKey> standalone = parseStandaloneReference(line, defaultNamespace);
            if (standalone.isPresent()) {
                MessageKey key = standalone.get();
                Optional<List<String>> listOpt = provider.getTemplateList(locale, key);
                if (listOpt.isPresent()) {
                    for (String expandedLine : listOpt.get()) {
                        resolved.add(resolveRecursive(provider, locale, key.namespace(), expandedLine, 1));
                    }
                } else {
                    resolved.add("<missing:" + key.asString() + ">");
                }
            } else {
                resolved.add(resolveInline(provider, locale, defaultNamespace, line));
            }
        }
        return List.copyOf(resolved);
    }

    /**
     * Resolves a declarative text field using the 3-tier precedence order:
     * 1. Explicit {@code <i18n:...>} tag(s) in {@code rawLiteral}.
     * 2. Implicit convention override in the owning namespace ({@code content.<type>.<val>.<field>}),
     *    with backwards-compatible fallback to legacy core key {@code content.<type>.<ns>.<val>.<field>}.
     * 3. Raw literal fallback.
     *
     * @param provider    translation provider
     * @param locale      target locale
     * @param contentType content category (e.g. {@code "item"}, {@code "species"}, {@code "recipe"}, {@code "station"}, {@code "menu"}, {@code "category"}, {@code "effect"})
     * @param contentKey  namespaced domain key
     * @param field       field suffix (e.g. {@code "name"}, {@code "title"}, {@code "hologram"})
     * @param rawLiteral  native YAML string literal
     * @return resolved template string (never null if rawLiteral is non-null)
     */
    public static String resolveContentField(
            TranslationProvider provider,
            LocaleRef locale,
            String contentType,
            Key contentKey,
            String field,
            String rawLiteral) {
        Objects.requireNonNull(contentType, "contentType cannot be null");
        Objects.requireNonNull(contentKey, "contentKey cannot be null");
        Objects.requireNonNull(field, "field cannot be null");

        if (provider == null) {
            return rawLiteral;
        }
        if (containsReference(rawLiteral)) {
            return resolveInline(provider, locale, contentKey.namespace(), rawLiteral);
        }

        Optional<String> implicit = lookupImplicitOverride(provider, locale, contentType, contentKey, field);
        if (implicit.isPresent()) {
            return resolveInline(provider, locale, contentKey.namespace(), implicit.get());
        }
        return rawLiteral;
    }

    /**
     * Resolves a declarative multi-line field (such as item lore) using the 3-tier precedence order.
     */
    public static List<String> resolveContentLines(
            TranslationProvider provider,
            LocaleRef locale,
            String contentType,
            Key contentKey,
            String field,
            List<String> rawLines) {
        Objects.requireNonNull(contentType, "contentType cannot be null");
        Objects.requireNonNull(contentKey, "contentKey cannot be null");
        Objects.requireNonNull(field, "field cannot be null");

        if (provider == null) {
            return rawLines == null ? List.of() : List.copyOf(rawLines);
        }

        boolean hasExplicit = false;
        if (rawLines != null) {
            for (String line : rawLines) {
                if (containsReference(line)) {
                    hasExplicit = true;
                    break;
                }
            }
        }
        if (hasExplicit) {
            return resolveLines(provider, locale, contentKey.namespace(), rawLines);
        }

        Optional<List<String>> implicit = lookupImplicitListOverride(provider, locale, contentType, contentKey, field);
        if (implicit.isPresent()) {
            return resolveLines(provider, locale, contentKey.namespace(), implicit.get());
        }
        return rawLines == null ? List.of() : List.copyOf(rawLines);
    }

    /**
     * Looks up an implicit convention override for a single text field.
     * Checks {@code <ns>:content.<type>.<val>.<field>} first, then legacy core {@code croppy:content.<type>.<ns>.<val>.<field>}.
     */
    public static Optional<String> lookupImplicitOverride(
            TranslationProvider provider,
            LocaleRef locale,
            String contentType,
            Key contentKey,
            String field) {
        if (provider == null || contentKey == null) {
            return Optional.empty();
        }
        MessageKey namespacedKey = MessageKey.of(
                contentKey.namespace(),
                "content." + contentType + "." + contentKey.value() + "." + field
        );
        Optional<String> direct = provider.getTemplate(locale, namespacedKey);
        if (direct.isPresent()) {
            return direct;
        }
        // Backwards compatibility for existing core overrides keyed as content.<type>.<ns>.<val>.<field>
        MessageKey legacyKey = MessageKey.of(
                MessageKey.DEFAULT_NAMESPACE,
                "content." + contentType + "." + contentKey.namespace() + "." + contentKey.value() + "." + field
        );
        return provider.getTemplate(locale, legacyKey);
    }

    /**
     * Looks up an implicit convention override as a list of lines.
     */
    public static Optional<List<String>> lookupImplicitListOverride(
            TranslationProvider provider,
            LocaleRef locale,
            String contentType,
            Key contentKey,
            String field) {
        if (provider == null || contentKey == null) {
            return Optional.empty();
        }
        MessageKey namespacedKey = MessageKey.of(
                contentKey.namespace(),
                "content." + contentType + "." + contentKey.value() + "." + field
        );
        Optional<List<String>> direct = provider.getTemplateList(locale, namespacedKey);
        if (direct.isPresent()) {
            return direct;
        }
        MessageKey legacyKey = MessageKey.of(
                MessageKey.DEFAULT_NAMESPACE,
                "content." + contentType + "." + contentKey.namespace() + "." + contentKey.value() + "." + field
        );
        return provider.getTemplateList(locale, legacyKey);
    }

    /**
     * Resolves the canonical {@link MessageKey} for a declarative field if an explicit standalone tag
     * or implicit override exists (useful for compiling resource pack translation keys).
     */
    public static Optional<MessageKey> resolveContentKey(
            TranslationProvider provider,
            LocaleRef locale,
            String contentType,
            Key contentKey,
            String field,
            String rawLiteral) {
        if (provider == null || contentKey == null) {
            return Optional.empty();
        }
        Optional<MessageKey> standalone = parseStandaloneReference(rawLiteral, contentKey.namespace());
        if (standalone.isPresent()) {
            return standalone;
        }
        MessageKey namespacedKey = MessageKey.of(
                contentKey.namespace(),
                "content." + contentType + "." + contentKey.value() + "." + field
        );
        if (provider.hasTranslation(locale, namespacedKey)) {
            return Optional.of(namespacedKey);
        }
        MessageKey legacyKey = MessageKey.of(
                MessageKey.DEFAULT_NAMESPACE,
                "content." + contentType + "." + contentKey.namespace() + "." + contentKey.value() + "." + field
        );
        if (provider.hasTranslation(locale, legacyKey)) {
            return Optional.of(legacyKey);
        }
        return Optional.empty();
    }

    public static MessageKey parseKey(String rawKey, String defaultNamespace) {
        Objects.requireNonNull(rawKey, "rawKey cannot be null");
        String nsFallback = (defaultNamespace == null || defaultNamespace.isBlank())
                ? MessageKey.DEFAULT_NAMESPACE
                : defaultNamespace;
        int colonIdx = rawKey.indexOf(':');
        if (colonIdx == -1) {
            return MessageKey.of(nsFallback, rawKey);
        }
        return MessageKey.of(rawKey.substring(0, colonIdx), rawKey.substring(colonIdx + 1));
    }
}
