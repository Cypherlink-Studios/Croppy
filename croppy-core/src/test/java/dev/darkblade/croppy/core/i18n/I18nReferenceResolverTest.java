package dev.darkblade.croppy.core.i18n;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.identifier.Key;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class I18nReferenceResolverTest {

    private DefaultMessageCatalog catalog;

    @BeforeEach
    void setUp() {
        catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        catalog.setCatalogs(Map.of(
                LocaleRef.EN_US, Map.of(
                        "general.cancel", "Cancel",
                        "content.item.croppy.wheat.name", "<yellow>Wheat</yellow>"
                ),
                LocaleRef.ES_ES, Map.of(
                        "general.cancel", "Cancelar",
                        "content.item.croppy.wheat.name", "<yellow>Trigo</yellow>"
                )
        ));
        catalog.setNamespaceCatalogs("croppy_cuisine", Map.of(
                LocaleRef.EN_US, Map.of(
                        "station.parrilla.title", "Parrilla",
                        "menu.parrilla.lore", "Line A\nLine B",
                        "content.item.asado.name", "<gold>Asado</gold>",
                        "nested.outer", "Outer -> <i18n:nested.inner>",
                        "nested.inner", "Inner Value",
                        "cycle.a", "<i18n:cycle.b>",
                        "cycle.b", "<i18n:cycle.a>"
                ),
                LocaleRef.ES_ES, Map.of(
                        "station.parrilla.title", "Parrilla Argentina",
                        "menu.parrilla.lore", "Línea A\nLínea B",
                        "content.item.asado.name", "<gold>Asado Criollo</gold>"
                )
        ));
    }

    @Test
    void testStandaloneAndInlineResolution() {
        String standalone = I18nReferenceResolver.resolveInline(
                catalog, LocaleRef.ES_ES, "croppy_cuisine", "<i18n:station.parrilla.title>");
        assertEquals("Parrilla Argentina", standalone);

        String inline = I18nReferenceResolver.resolveInline(
                catalog, LocaleRef.ES_ES, "croppy_cuisine",
                "<gold><i18n:station.parrilla.title></gold> <gray>({slots.occupied}/4)</gray>");
        assertEquals("<gold>Parrilla Argentina</gold> <gray>({slots.occupied}/4)</gray>", inline);
    }

    @Test
    void testCrossNamespaceReadOnlyResolution() {
        String resolved = I18nReferenceResolver.resolveInline(
                catalog, LocaleRef.ES_ES, "croppy_cuisine", "<red><i18n:croppy:general.cancel></red>");
        assertEquals("<red>Cancelar</red>", resolved);
    }

    @Test
    void testListExpansionAndImplicitContentResolution() {
        List<String> lines = I18nReferenceResolver.resolveLines(
                catalog, LocaleRef.ES_ES, "croppy_cuisine",
                List.of("<i18n:menu.parrilla.lore>", "Footer"));
        assertEquals(List.of("Línea A", "Línea B", "Footer"), lines);

        // Implicit namespace-scoped override
        String asadoName = I18nReferenceResolver.resolveContentField(
                catalog, LocaleRef.ES_ES, "item", Key.of("croppy_cuisine", "asado"), "name", "Literal Asado");
        assertEquals("<gold>Asado Criollo</gold>", asadoName);

        // Legacy core override backwards compatibility
        String wheatName = I18nReferenceResolver.resolveContentField(
                catalog, LocaleRef.ES_ES, "item", Key.of("croppy", "wheat"), "name", "Literal Wheat");
        assertEquals("<yellow>Trigo</yellow>", wheatName);

        // Literal fallback when no override exists
        String fallback = I18nReferenceResolver.resolveContentField(
                catalog, LocaleRef.ES_ES, "item", Key.of("croppy_cuisine", "unknown"), "name", "<white>Raw</white>");
        assertEquals("<white>Raw</white>", fallback);
    }

    @Test
    void testNestedAndCycleBoundedAndMissingKey() {
        assertEquals("Outer -> Inner Value",
                I18nReferenceResolver.resolveInline(catalog, LocaleRef.EN_US, "croppy_cuisine", "<i18n:nested.outer>"));
        assertDoesNotThrow(() ->
                I18nReferenceResolver.resolveInline(catalog, LocaleRef.EN_US, "croppy_cuisine", "<i18n:cycle.a>"));
        assertEquals("<missing:croppy_cuisine:does.not.exist>",
                I18nReferenceResolver.resolveInline(catalog, LocaleRef.EN_US, "croppy_cuisine", "<i18n:does.not.exist>"));
    }
}
