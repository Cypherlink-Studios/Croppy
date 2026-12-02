package dev.darkblade.croppy.api.i18n;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Namespace-scoped pure-Java localization port provided to an enabled addon via {@code AddonContext}.
 */
public interface AddonTranslations extends TranslationProvider {

    /**
     * Returns the immutable namespace bound to this translation view (e.g. {@code "croppy_brewery"}).
     *
     * @return owning addon namespace
     */
    String getNamespace();

    /**
     * Resolves a template using a key local to this addon's namespace (or an explicit {@code namespace:key}).
     *
     * @param locale   target locale (falls back to default locale if null)
     * @param localKey local dot-delimited key within this addon's namespace
     * @return resolved raw template, if present
     */
    default Optional<String> getTemplate(LocaleRef locale, String localKey) {
        return getTemplate(locale, toScopedKey(localKey));
    }

    /**
     * Resolves a multi-line template list using a key local to this addon's namespace.
     *
     * @param locale   target locale (falls back to default locale if null)
     * @param localKey local dot-delimited key within this addon's namespace
     * @return resolved list of template lines, if present
     */
    default Optional<List<String>> getTemplateList(LocaleRef locale, String localKey) {
        return getTemplateList(locale, toScopedKey(localKey));
    }

    /**
     * Resolves and formats a local translation key by substituting either positional
     * placeholders ({@code {0}}, {@code <0>}) or alternating {@code key, value} placeholders
     * ({@code <key>}, {@code {key}}). Returns {@code <missing:ns:key>} when absent.
     *
     * @param locale   target locale
     * @param localKey local dot-delimited key
     * @param args     positional arguments or alternating placeholder name and value pairs
     * @return formatted template string
     */
    default String format(LocaleRef locale, String localKey, Object... args) {
        MessageKey key = toScopedKey(localKey);
        Optional<String> templateOpt = getTemplate(locale, key);
        if (templateOpt.isEmpty()) {
            return "<missing:" + key.asString() + ">";
        }
        String result = templateOpt.get();
        if (args == null || args.length == 0) {
            return result;
        }
        if (hasPositionalPlaceholder(result)) {
            for (int i = 0; i < args.length; i++) {
                String replacement = args[i] != null ? String.valueOf(args[i]) : "null";
                result = result.replace("{" + i + "}", replacement)
                        .replace("<" + i + ">", replacement);
            }
            return result;
        }
        if (args.length >= 2) {
            int pairs = args.length / 2;
            for (int i = 0; i < pairs; i++) {
                String placeholder = String.valueOf(args[i * 2]);
                String replacement = args[i * 2 + 1] != null ? String.valueOf(args[i * 2 + 1]) : "null";
                result = result.replace("{" + placeholder + "}", replacement)
                        .replace("<" + placeholder + ">", replacement);
            }
        }
        return result;
    }

    private static boolean hasPositionalPlaceholder(String template) {
        int len = template.length();
        for (int i = 0; i < len - 2; i++) {
            char open = template.charAt(i);
            if (open != '{' && open != '<') {
                continue;
            }
            char close = (open == '{') ? '}' : '>';
            int j = i + 1;
            if (j >= len || !Character.isDigit(template.charAt(j))) {
                continue;
            }
            while (j < len && Character.isDigit(template.charAt(j))) {
                j++;
            }
            if (j < len && template.charAt(j) == close) {
                return true;
            }
        }
        return false;
    }

    /**
     * Resolves the active {@link LocaleRef} for the given recipient.
     *
     * @param recipient player or console recipient
     * @return resolved locale reference
     */
    LocaleRef resolveLocale(MessageRecipient recipient);

    /**
     * Reloads this addon's bundled and disk-override locale files atomically.
     */
    void reload();

    /**
     * Converts a local key or explicit {@code ns:key} string into a {@link MessageKey}.
     */
    default MessageKey toScopedKey(String localKey) {
        Objects.requireNonNull(localKey, "localKey cannot be null");
        int colonIdx = localKey.indexOf(':');
        if (colonIdx == -1) {
            return MessageKey.of(getNamespace(), localKey);
        }
        return MessageKey.of(localKey.substring(0, colonIdx), localKey.substring(colonIdx + 1));
    }

    /**
     * Returns an empty, read-only no-op {@link AddonTranslations} instance for minimal test contexts.
     */
    static AddonTranslations empty(String namespace) {
        String ns = (namespace == null || namespace.isBlank()) ? MessageKey.DEFAULT_NAMESPACE : namespace;
        return new AddonTranslations() {
            @Override
            public String getNamespace() {
                return ns;
            }

            @Override
            public Optional<String> getTemplate(LocaleRef locale, MessageKey key) {
                return Optional.empty();
            }

            @Override
            public boolean hasTranslation(LocaleRef locale, MessageKey key) {
                return false;
            }

            @Override
            public Set<LocaleRef> getSupportedLocales() {
                return Set.of();
            }

            @Override
            public LocaleRef getDefaultLocale() {
                return LocaleRef.EN_US;
            }

            @Override
            public LocaleRef resolveLocale(MessageRecipient recipient) {
                return LocaleRef.EN_US;
            }

            @Override
            public void reload() {
            }
        };
    }
}
