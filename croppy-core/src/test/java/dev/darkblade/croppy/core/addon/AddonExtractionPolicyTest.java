package dev.darkblade.croppy.core.addon;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import dev.darkblade.croppy.core.i18n.LocaleValidationReport;
import dev.darkblade.croppy.core.i18n.LocaleValidator;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AddonExtractionPolicyTest {

    @Test
    void testDefaultExtractionPolicyHasConfigTrueAndAllOthersFalse() {
        AddonExtractionPolicy policy = AddonExtractionPolicy.defaults();
        assertEquals(15, AddonResourceCategory.values().length);
        assertEquals(AddonResourceCategory.PAINTINGS,
                AddonResourceCategory.fromConfigKey("paintings").orElseThrow());
        assertEquals(AddonResourceCategory.GLYPHS,
                AddonResourceCategory.fromConfigKey("glyphs").orElseThrow());
        assertEquals(AddonResourceCategory.GUIDES,
                AddonResourceCategory.fromConfigKey("guides").orElseThrow());
        assertEquals(AddonResourceCategory.SOUNDS,
                AddonResourceCategory.fromConfigKey("sounds").orElseThrow());
        assertTrue(policy.shouldExtract("croppy-cuisine", AddonResourceCategory.CONFIG));
        for (AddonResourceCategory category : AddonResourceCategory.values()) {
            if (category != AddonResourceCategory.CONFIG) {
                assertFalse(policy.shouldExtract("croppy-cuisine", category),
                        "Expected default false for " + category);
            }
        }
    }

    @Test
    void testPerAddonOverridesTakePrecedenceOverGlobals() {
        Map<AddonResourceCategory, Boolean> globals = new EnumMap<>(AddonResourceCategory.class);
        globals.put(AddonResourceCategory.CONFIG, true);
        globals.put(AddonResourceCategory.LOCALES, false);
        globals.put(AddonResourceCategory.ITEMS, true);

        Map<AddonResourceCategory, Boolean> cuisineOverride = new EnumMap<>(AddonResourceCategory.class);
        cuisineOverride.put(AddonResourceCategory.LOCALES, true);
        cuisineOverride.put(AddonResourceCategory.ITEMS, false);

        AddonExtractionPolicy policy = new AddonExtractionPolicy(globals, Map.of("croppy-cuisine", cuisineOverride));

        assertTrue(policy.shouldExtract("croppy-cuisine", AddonResourceCategory.LOCALES));
        assertFalse(policy.shouldExtract("croppy-cuisine", AddonResourceCategory.ITEMS));
        assertTrue(policy.shouldExtract("croppy-cuisine", AddonResourceCategory.CONFIG));

        assertFalse(policy.shouldExtract("croppy-brewery", AddonResourceCategory.LOCALES));
        assertTrue(policy.shouldExtract("croppy-brewery", AddonResourceCategory.ITEMS));
    }

    @Test
    void testValidateNamespaceReportsMissingSecondaryKeys() {
        DefaultMessageCatalog catalog = new DefaultMessageCatalog();
        catalog.setNamespaceCatalogs("croppy_coffee", Map.of(
                LocaleRef.EN_US, Map.of("a", "A", "b", "B"),
                LocaleRef.ES_ES, Map.of("a", "A_es")
        ));

        LocaleValidator validator = new LocaleValidator();
        LocaleValidationReport report = validator.validateNamespace(catalog, "croppy_coffee", LocaleRef.EN_US);
        assertTrue(report.hasWarnings());
        assertEquals(java.util.Set.of("b"), report.missingKeysPerLocale().get(LocaleRef.ES_ES));
        assertFalse(report.hasErrors());
    }
}
