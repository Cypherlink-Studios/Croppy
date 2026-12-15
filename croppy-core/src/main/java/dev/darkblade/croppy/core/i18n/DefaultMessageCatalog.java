package dev.darkblade.croppy.core.i18n;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.i18n.MessageKey;
import dev.darkblade.croppy.api.i18n.TranslationProvider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe in-memory message catalog implementing {@link TranslationProvider}
 * with isolated per-namespace locale buckets, atomic reloading, and a deterministic fallback chain.
 */
public class DefaultMessageCatalog implements TranslationProvider {

    private final AtomicReference<Map<String, Map<LocaleRef, Map<String, String>>>> namespacesRef;
    private final Set<String> reportedMissingKeys;
    private volatile LocaleRef defaultLocale;
    private volatile LocaleRef sourceLocale;
    private volatile Map<String, LocaleRef> languageFallbacks;

    public DefaultMessageCatalog(LocaleRef defaultLocale, LocaleRef sourceLocale) {
        this.defaultLocale = Objects.requireNonNull(defaultLocale, "defaultLocale cannot be null");
        this.sourceLocale = Objects.requireNonNull(sourceLocale, "sourceLocale cannot be null");
        this.namespacesRef = new AtomicReference<>(Collections.emptyMap());
        this.reportedMissingKeys = ConcurrentHashMap.newKeySet();
        this.languageFallbacks = Collections.emptyMap();
    }

    public DefaultMessageCatalog() {
        this(LocaleRef.EN_US, LocaleRef.EN_US);
    }

    /**
     * Atomically replaces the core {@code "croppy"} namespace catalog while preserving
     * all registered addon namespaces.
     *
     * @param newCatalogs map of locale to messages for core
     */
    public void setCatalogs(Map<LocaleRef, Map<String, String>> newCatalogs) {
        setNamespaceCatalogs(MessageKey.DEFAULT_NAMESPACE, newCatalogs);
    }

    /**
     * Atomically replaces the locale catalog for the specified namespace without affecting other namespaces.
     *
     * @param namespace   owning namespace (e.g. {@code "croppy"} or {@code "croppy_cuisine"})
     * @param newCatalogs map of locale to flattened messages
     */
    public void setNamespaceCatalogs(String namespace, Map<LocaleRef, Map<String, String>> newCatalogs) {
        String normalized = normalizeNamespace(namespace);
        Objects.requireNonNull(newCatalogs, "newCatalogs cannot be null");

        Map<LocaleRef, Map<String, String>> immutableBucket = copyLocaleMap(newCatalogs);
        namespacesRef.updateAndGet(current -> {
            Map<String, Map<LocaleRef, Map<String, String>>> updated = new HashMap<>(current);
            updated.put(normalized, immutableBucket);
            return Collections.unmodifiableMap(updated);
        });
        this.reportedMissingKeys.clear();
    }

    /**
     * Removes an entire namespace bucket (such as when an addon is disabled or unloaded).
     *
     * @param namespace namespace to purge
     */
    public void removeNamespace(String namespace) {
        if (namespace == null || namespace.isBlank()) {
            return;
        }
        String normalized = normalizeNamespace(namespace);
        namespacesRef.updateAndGet(current -> {
            if (!current.containsKey(normalized)) {
                return current;
            }
            Map<String, Map<LocaleRef, Map<String, String>>> updated = new HashMap<>(current);
            updated.remove(normalized);
            return Collections.unmodifiableMap(updated);
        });
        this.reportedMissingKeys.clear();
    }

    /**
     * Adds or updates translations for a single locale in the core {@code "croppy"} namespace atomically.
     *
     * @param locale   locale reference
     * @param messages messages map
     */
    public void registerLocale(LocaleRef locale, Map<String, String> messages) {
        registerLocale(MessageKey.DEFAULT_NAMESPACE, locale, messages);
    }

    /**
     * Adds or updates translations for a single locale within the specified namespace atomically.
     *
     * @param namespace owning namespace
     * @param locale    locale reference
     * @param messages  messages map
     */
    public void registerLocale(String namespace, LocaleRef locale, Map<String, String> messages) {
        String normalized = normalizeNamespace(namespace);
        Objects.requireNonNull(locale, "locale cannot be null");
        Objects.requireNonNull(messages, "messages cannot be null");

        namespacesRef.updateAndGet(current -> {
            Map<String, Map<LocaleRef, Map<String, String>>> updatedNamespaces = new HashMap<>(current);
            Map<LocaleRef, Map<String, String>> existingBucket = updatedNamespaces.getOrDefault(normalized, Collections.emptyMap());
            Map<LocaleRef, Map<String, String>> updatedBucket = new HashMap<>(existingBucket);
            updatedBucket.put(locale, Map.copyOf(messages));
            updatedNamespaces.put(normalized, Collections.unmodifiableMap(updatedBucket));
            return Collections.unmodifiableMap(updatedNamespaces);
        });
    }

    /**
     * Returns an unmodifiable set of all namespaces currently registered in this catalog.
     */
    public Set<String> getNamespaces() {
        return namespacesRef.get().keySet();
    }

    /**
     * Returns an immutable snapshot of all locales and flattened messages registered for the given namespace.
     */
    public Map<LocaleRef, Map<String, String>> getCatalogSnapshot(String namespace) {
        if (namespace == null || namespace.isBlank()) {
            return Collections.emptyMap();
        }
        return namespacesRef.get().getOrDefault(normalizeNamespace(namespace), Collections.emptyMap());
    }

    /**
     * Returns the supported locales for a specific namespace.
     */
    public Set<LocaleRef> getSupportedLocales(String namespace) {
        return getCatalogSnapshot(namespace).keySet();
    }

    @Override
    public Optional<String> getTemplate(LocaleRef targetLocale, MessageKey key) {
        Objects.requireNonNull(key, "key cannot be null");
        LocaleRef locale = (targetLocale != null) ? targetLocale : defaultLocale;
        Map<LocaleRef, Map<String, String>> catalogs = namespacesRef.get().get(key.namespace());
        if (catalogs == null || catalogs.isEmpty()) {
            return Optional.empty();
        }

        // 1. Requested Locale + same-language fallback chain
        String template = resolveForLanguage(catalogs, locale, key);
        if (template != null) {
            return Optional.of(template);
        }

        // 2. Server Default Locale + its same-language fallback chain
        if (!locale.equals(defaultLocale)) {
            template = resolveForLanguage(catalogs, defaultLocale, key);
            if (template != null) {
                return Optional.of(template);
            }
        }

        // 3. Source Locale (en-US) + its same-language fallback chain
        if (!locale.equals(sourceLocale) && !defaultLocale.equals(sourceLocale)) {
            template = resolveForLanguage(catalogs, sourceLocale, key);
            if (template != null) {
                return Optional.of(template);
            }
        }

        return Optional.empty();
    }

    /**
     * Resolves a translation key strictly within the target locale's own language family
     * (exact -> base language -> configured fallback -> deterministic same-language sibling),
     * without falling back to {@code defaultLocale} or {@code sourceLocale}.
     */
    public Optional<String> getTemplateWithinLanguage(LocaleRef targetLocale, MessageKey key) {
        Objects.requireNonNull(key, "key cannot be null");
        LocaleRef locale = (targetLocale != null) ? targetLocale : defaultLocale;
        Map<LocaleRef, Map<String, String>> catalogs = namespacesRef.get().get(key.namespace());
        if (catalogs == null || catalogs.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(resolveForLanguage(catalogs, locale, key));
    }

    private String resolveForLanguage(Map<LocaleRef, Map<String, String>> catalogs, LocaleRef target, MessageKey key) {
        // 1. Exact locale match
        String template = lookup(catalogs, target, key);
        if (template != null) {
            return template;
        }

        // 2. Base language of target locale (e.g. es-AR -> es)
        LocaleRef base = target.baseLanguage();
        if (target.hasCountry()) {
            template = lookup(catalogs, base, key);
            if (template != null) {
                return template;
            }
        }

        // 3. Configured primary fallback for base language (e.g. es -> es-ES)
        LocaleRef configuredFallback = languageFallbacks.get(target.language());
        if (configuredFallback != null && !configuredFallback.equals(target) && !configuredFallback.equals(base)) {
            template = lookup(catalogs, configuredFallback, key);
            if (template != null) {
                return template;
            }
        }

        // 4. Deterministic same-language sibling in this namespace (e.g. es-VE -> es-ES)
        List<LocaleRef> siblings = new ArrayList<>();
        for (LocaleRef candidate : catalogs.keySet()) {
            if (candidate.language().equals(target.language())
                    && !candidate.equals(target)
                    && !candidate.equals(base)
                    && !candidate.equals(configuredFallback)) {
                siblings.add(candidate);
            }
        }
        if (!siblings.isEmpty()) {
            siblings.sort(Comparator.naturalOrder());
            for (LocaleRef sibling : siblings) {
                template = lookup(catalogs, sibling, key);
                if (template != null) {
                    return template;
                }
            }
        }

        return null;
    }

    private String lookup(Map<LocaleRef, Map<String, String>> catalogs, LocaleRef locale, MessageKey key) {
        Map<String, String> localeMap = catalogs.get(locale);
        if (localeMap == null) {
            return null;
        }
        String val = localeMap.get(key.key());
        if (val != null) {
            return val;
        }
        if (!MessageKey.DEFAULT_NAMESPACE.equals(key.namespace())) {
            return localeMap.get(key.asString());
        }
        return null;
    }

    @Override
    public boolean hasTranslation(LocaleRef locale, MessageKey key) {
        return getTemplate(locale, key).isPresent();
    }

    @Override
    public Set<LocaleRef> getSupportedLocales() {
        Map<String, Map<LocaleRef, Map<String, String>>> namespaces = namespacesRef.get();
        if (namespaces.isEmpty()) {
            return Set.of();
        }
        Set<LocaleRef> all = new HashSet<>();
        for (Map<LocaleRef, Map<String, String>> bucket : namespaces.values()) {
            all.addAll(bucket.keySet());
        }
        return Collections.unmodifiableSet(all);
    }

    @Override
    public LocaleRef getDefaultLocale() {
        return defaultLocale;
    }

    public void setDefaultLocale(LocaleRef defaultLocale) {
        this.defaultLocale = Objects.requireNonNull(defaultLocale, "defaultLocale cannot be null");
    }

    public LocaleRef getSourceLocale() {
        return sourceLocale;
    }

    public void setSourceLocale(LocaleRef sourceLocale) {
        this.sourceLocale = Objects.requireNonNull(sourceLocale, "sourceLocale cannot be null");
    }

    public Map<String, LocaleRef> getLanguageFallbacks() {
        return languageFallbacks;
    }

    public void setLanguageFallbacks(Map<String, LocaleRef> fallbacks) {
        if (fallbacks == null || fallbacks.isEmpty()) {
            this.languageFallbacks = Collections.emptyMap();
            return;
        }
        Map<String, LocaleRef> normalized = new HashMap<>();
        for (Map.Entry<String, LocaleRef> entry : fallbacks.entrySet()) {
            if (entry.getKey() != null && !entry.getKey().isBlank() && entry.getValue() != null) {
                normalized.put(entry.getKey().trim().toLowerCase(Locale.ROOT), entry.getValue());
            }
        }
        this.languageFallbacks = Collections.unmodifiableMap(normalized);
    }

    /**
     * Records a missing key and returns true if this is the first time it has been reported.
     */
    public boolean markMissingKeyReported(String keyString) {
        return reportedMissingKeys.add(keyString);
    }

    public void clear() {
        namespacesRef.set(Collections.emptyMap());
        reportedMissingKeys.clear();
    }

    private static String normalizeNamespace(String namespace) {
        if (namespace == null || namespace.isBlank()) {
            throw new IllegalArgumentException("namespace cannot be null or blank");
        }
        return namespace.trim().toLowerCase(Locale.ROOT);
    }

    private static Map<LocaleRef, Map<String, String>> copyLocaleMap(Map<LocaleRef, Map<String, String>> source) {
        Map<LocaleRef, Map<String, String>> copy = new HashMap<>();
        for (Map.Entry<LocaleRef, Map<String, String>> entry : source.entrySet()) {
            copy.put(entry.getKey(), Map.copyOf(entry.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }
}
