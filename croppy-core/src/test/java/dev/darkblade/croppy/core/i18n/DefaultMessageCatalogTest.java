package dev.darkblade.croppy.core.i18n;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.i18n.MessageKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DefaultMessageCatalogTest {

    private DefaultMessageCatalog catalog;

    @BeforeEach
    void setUp() {
        catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);

        Map<String, String> enUS = Map.of(
                "greeting", "Hello!",
                "only_en", "English only message",
                "shared", "Shared English"
        );

        Map<String, String> es = Map.of(
                "greeting", "¡Hola!",
                "base_only", "Solo en español base"
        );

        Map<String, String> esES = Map.of(
                "greeting", "¡Hola desde España!",
                "shared", "Compartido Español"
        );

        catalog.setCatalogs(Map.of(
                LocaleRef.EN_US, enUS,
                LocaleRef.of("es"), es,
                LocaleRef.ES_ES, esES
        ));
    }

    @Test
    void testDirectMatch() {
        Optional<String> msg = catalog.getTemplate(LocaleRef.ES_ES, MessageKey.of("greeting"));
        assertTrue(msg.isPresent());
        assertEquals("¡Hola desde España!", msg.get());
    }

    @Test
    void testBaseLanguageFallback() {
        // es-AR should fall back to base 'es' for 'greeting' and 'base_only'
        LocaleRef esAR = LocaleRef.of("es", "AR");

        Optional<String> baseMsg = catalog.getTemplate(esAR, MessageKey.of("base_only"));
        assertTrue(baseMsg.isPresent());
        assertEquals("Solo en español base", baseMsg.get());

        Optional<String> greeting = catalog.getTemplate(esAR, MessageKey.of("greeting"));
        assertTrue(greeting.isPresent());
        assertEquals("¡Hola!", greeting.get());
    }

    @Test
    void testSourceLocaleFallback() {
        // Key 'only_en' doesn't exist in es-ES or es, should fall back to en-US
        Optional<String> msg = catalog.getTemplate(LocaleRef.ES_ES, MessageKey.of("only_en"));
        assertTrue(msg.isPresent());
        assertEquals("English only message", msg.get());
    }

    @Test
    void testCompletelyMissingKey() {
        Optional<String> msg = catalog.getTemplate(LocaleRef.ES_ES, MessageKey.of("non_existent"));
        assertTrue(msg.isEmpty());
    }

    @Test
    void testMissingKeyDeduplication() {
        assertTrue(catalog.markMissingKeyReported("missing.key.1"));
        assertFalse(catalog.markMissingKeyReported("missing.key.1"));
        assertTrue(catalog.markMissingKeyReported("missing.key.2"));
    }

    @Test
    void testAtomicReplacement() {
        catalog.setCatalogs(Map.of(
                LocaleRef.EN_US, Map.of("new_key", "New Value")
        ));

        assertTrue(catalog.getTemplate(LocaleRef.EN_US, MessageKey.of("new_key")).isPresent());
        assertTrue(catalog.getTemplate(LocaleRef.EN_US, MessageKey.of("greeting")).isEmpty());
    }

    @Test
    void testMultiNamespaceIsolationAndCoreReloadPreservation() {
        catalog.setNamespaceCatalogs("croppy_brewery", Map.of(
                LocaleRef.EN_US, Map.of("status.ready", "Brew Ready"),
                LocaleRef.ES_ES, Map.of("status.ready", "Bebida Lista")
        ));
        catalog.setNamespaceCatalogs("croppy_cuisine", Map.of(
                LocaleRef.EN_US, Map.of("status.ready", "Grill Ready")
        ));

        // Strict isolation between addons and core
        assertEquals("Brew Ready", catalog.getTemplate(LocaleRef.EN_US, MessageKey.of("croppy_brewery", "status.ready")).orElseThrow());
        assertEquals("Bebida Lista", catalog.getTemplate(LocaleRef.ES_ES, MessageKey.of("croppy_brewery", "status.ready")).orElseThrow());
        assertEquals("Grill Ready", catalog.getTemplate(LocaleRef.ES_ES, MessageKey.of("croppy_cuisine", "status.ready")).orElseThrow());
        assertTrue(catalog.getTemplate(LocaleRef.EN_US, MessageKey.of("croppy", "status.ready")).isEmpty());
        assertTrue(catalog.getTemplate(LocaleRef.EN_US, MessageKey.of("croppy_brewery", "greeting")).isEmpty());

        // Core reload preserves addon namespaces
        catalog.setCatalogs(Map.of(LocaleRef.EN_US, Map.of("reloaded", "Core Reloaded")));
        assertEquals("Core Reloaded", catalog.getTemplate(LocaleRef.EN_US, MessageKey.of("reloaded")).orElseThrow());
        assertEquals("Brew Ready", catalog.getTemplate(LocaleRef.EN_US, MessageKey.of("croppy_brewery", "status.ready")).orElseThrow());

        // Teardown removes only the target namespace
        catalog.removeNamespace("croppy_brewery");
        assertTrue(catalog.getTemplate(LocaleRef.EN_US, MessageKey.of("croppy_brewery", "status.ready")).isEmpty());
        assertEquals("Grill Ready", catalog.getTemplate(LocaleRef.EN_US, MessageKey.of("croppy_cuisine", "status.ready")).orElseThrow());
        assertFalse(catalog.getNamespaces().contains("croppy_brewery"));
        assertTrue(catalog.getNamespaces().contains("croppy_cuisine"));
    }

    @Test
    void testGetTemplateListSplitsMultiline() {
        catalog.setNamespaceCatalogs("croppy_coffee", Map.of(
                LocaleRef.EN_US, Map.of("menu.lore", "Line 1\nLine 2\nLine 3")
        ));
        var lines = catalog.getTemplateList(LocaleRef.EN_US, MessageKey.of("croppy_coffee", "menu.lore")).orElseThrow();
        assertEquals(java.util.List.of("Line 1", "Line 2", "Line 3"), lines);
    }

    @Test
    void testRegionalSiblingFallbackWithoutBaseLocale() {
        DefaultMessageCatalog regionalCatalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        regionalCatalog.setCatalogs(Map.of(
                LocaleRef.EN_US, Map.of("greeting", "Hello!", "only_en", "English only"),
                LocaleRef.ES_ES, Map.of("greeting", "¡Hola!")
        ));

        // es-VE, es-AR, es-UY, es-EC should all resolve to es-ES instead of en-US
        for (String country : new String[]{"VE", "AR", "UY", "EC"}) {
            LocaleRef variant = LocaleRef.of("es", country);
            assertEquals("¡Hola!", regionalCatalog.getTemplate(variant, MessageKey.of("greeting")).orElseThrow());
            assertEquals("English only", regionalCatalog.getTemplate(variant, MessageKey.of("only_en")).orElseThrow());
        }
    }

    @Test
    void testPartialRegionalOverrideInheritsRemainingKeysFromSibling() {
        DefaultMessageCatalog regionalCatalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        regionalCatalog.setCatalogs(Map.of(
                LocaleRef.EN_US, Map.of("greeting", "Hello!", "farewell", "Goodbye!"),
                LocaleRef.ES_ES, Map.of("greeting", "¡Hola!", "farewell", "¡Adiós!"),
                LocaleRef.of("es", "AR"), Map.of("greeting", "¡Che, hola!")
        ));

        LocaleRef esAR = LocaleRef.of("es", "AR");
        assertEquals("¡Che, hola!", regionalCatalog.getTemplate(esAR, MessageKey.of("greeting")).orElseThrow());
        assertEquals("¡Adiós!", regionalCatalog.getTemplate(esAR, MessageKey.of("farewell")).orElseThrow());
    }

    @Test
    void testConfiguredLanguageFallbackDisambiguatesMultipleVariants() {
        DefaultMessageCatalog multiVariantCatalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        multiVariantCatalog.setCatalogs(Map.of(
                LocaleRef.EN_US, Map.of("greeting", "Hello!"),
                LocaleRef.ES_ES, Map.of("greeting", "¡Hola (ES)!"),
                LocaleRef.of("es", "MX"), Map.of("greeting", "¡Hola (MX)!")
        ));

        // Default sorted order picks es-ES first; configuring es -> es-MX flips priority
        assertEquals("¡Hola (ES)!", multiVariantCatalog.getTemplate(LocaleRef.of("es", "VE"), MessageKey.of("greeting")).orElseThrow());

        multiVariantCatalog.setLanguageFallbacks(Map.of("es", LocaleRef.of("es", "MX")));
        assertEquals("¡Hola (MX)!", multiVariantCatalog.getTemplate(LocaleRef.of("es", "VE"), MessageKey.of("greeting")).orElseThrow());
    }

    @Test
    void testRegionalFallbackRespectsAddonNamespaceIsolation() {
        DefaultMessageCatalog addonCatalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        addonCatalog.setCatalogs(Map.of(
                LocaleRef.EN_US, Map.of("core.key", "Core EN"),
                LocaleRef.ES_ES, Map.of("core.key", "Core ES")
        ));
        addonCatalog.setNamespaceCatalogs("croppy_cuisine", Map.of(
                LocaleRef.EN_US, Map.of("dish.name", "Pasta"),
                LocaleRef.of("es", "MX"), Map.of("dish.name", "Pasta MX")
        ));
        addonCatalog.setLanguageFallbacks(Map.of("es", LocaleRef.ES_ES));

        // Addon lacks es-ES, so es-VE falls back to addon's es-MX sibling
        assertEquals("Pasta MX", addonCatalog.getTemplate(LocaleRef.of("es", "VE"), MessageKey.of("croppy_cuisine", "dish.name")).orElseThrow());
        // Core key does not leak into addon namespace
        assertTrue(addonCatalog.getTemplate(LocaleRef.of("es", "VE"), MessageKey.of("croppy_cuisine", "core.key")).isEmpty());
    }
}
