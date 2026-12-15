package dev.darkblade.croppy.platform.paper.resourcepack;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class ResourcePackLangCompilerTest {

    @TempDir
    Path tempDir;

    @Test
    void testCompilesCoreAndAddonCatalogsToStrictMinecraftJson() throws Exception {
        DefaultMessageCatalog catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        catalog.setCatalogs(Map.of(
                LocaleRef.EN_US, Map.of("content.item.croppy.wheat.name", "<yellow>Wheat</yellow>"),
                LocaleRef.ES_ES, Map.of("content.item.croppy.wheat.name", "<yellow>Trigo</yellow>")
        ));
        catalog.setNamespaceCatalogs("croppy_cuisine", Map.of(
                LocaleRef.EN_US, Map.of(
                        "content.item.parrilla.name", "<gradient:#ff6600:#ffcc33>Argentine Parrilla</gradient>",
                        "content.item.parrilla.lore", "<gray>Line 1</gray>\n<gold>Line 2</gold>"
                ),
                LocaleRef.ES_ES, Map.of(
                        "content.item.parrilla.name", "<gradient:#ff6600:#ffcc33>Parrilla Argentina</gradient>",
                        "content.item.parrilla.lore", "<gray>Línea 1</gray>\n<gold>Línea 2</gold>"
                )
        ));

        int written = ResourcePackLangCompiler.compile(catalog, tempDir, false, Map.of());
        assertEquals(4, written);

        Path coreEn = tempDir.resolve("assets/croppy/lang/en_us.json");
        Path cuisineEs = tempDir.resolve("assets/croppy_cuisine/lang/es_es.json");
        assertTrue(Files.exists(coreEn));
        assertTrue(Files.exists(cuisineEs));

        String cuisineEsJson = Files.readString(cuisineEs, StandardCharsets.UTF_8);
        assertFalse(cuisineEsJson.contains("<gradient"));
        assertFalse(cuisineEsJson.contains("<gray>"));
        assertTrue(cuisineEsJson.contains("\"croppy_cuisine.content.item.parrilla.name\": \"Parrilla Argentina\""));
        assertTrue(cuisineEsJson.contains("\"croppy_cuisine.content.item.parrilla.lore.0\": \"Línea 1\""));
        assertTrue(cuisineEsJson.contains("\"croppy_cuisine.content.item.parrilla.lore.1\": \"Línea 2\""));
        assertFalse(cuisineEsJson.contains(",\n}"));

        // Verify valid path regex compliance
        Pattern segmentPattern = Pattern.compile("^[a-z0-9_.-]+$");
        try (var walk = Files.walk(tempDir.resolve("assets"))) {
            walk.filter(Files::isRegularFile).forEach(file -> {
                String rel = tempDir.relativize(file).toString().replace('\\', '/');
                for (String seg : rel.split("/")) {
                    assertTrue(segmentPattern.matcher(seg).matches(), "Invalid segment: " + seg);
                }
            });
        }
    }

    @Test
    void testCompilesPaintingVariantAliasesInLangJson(@TempDir Path tempDir) throws Exception {
        DefaultMessageCatalog catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        catalog.setNamespaceCatalogs("croppy_paintings", Map.of(
                LocaleRef.ES_ES, Map.of(
                        "content.painting.asado_evening.title", "<red>Noche de Asado</red>",
                        "content.painting.asado_evening.author", "<gray>Pinturas Croppy</gray>"
                )
        ));

        int written = ResourcePackLangCompiler.compile(catalog, tempDir, false, Map.of());
        assertEquals(1, written);

        Path paintingsEs = tempDir.resolve("assets/croppy_paintings/lang/es_es.json");
        assertTrue(Files.exists(paintingsEs));
        String json = Files.readString(paintingsEs, StandardCharsets.UTF_8);
        assertTrue(json.contains("\"painting.croppy_paintings.asado_evening.title\": \"Noche de Asado\""));
        assertTrue(json.contains("\"painting.croppy_paintings.asado_evening.author\": \"Pinturas Croppy\""));
    }

    @Test
    void testExpandsSpanishVariantsAndMergesPartialRegionalOverrides(@TempDir Path tempDir) throws Exception {
        DefaultMessageCatalog catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        catalog.setLanguageFallbacks(Map.of("es", LocaleRef.ES_ES));
        catalog.setNamespaceCatalogs("croppy_paintings", Map.of(
                LocaleRef.ES_ES, Map.of(
                        "content.painting.asado_evening.title", "<red>Noche de Asado</red>",
                        "content.painting.asado_evening.author", "<gray>Pinturas Croppy</gray>"
                ),
                LocaleRef.of("es", "AR"), Map.of(
                        "content.painting.asado_evening.title", "<red>Asado Porteño</red>"
                )
        ));

        int written = ResourcePackLangCompiler.compile(catalog, tempDir);
        assertEquals(7, written);

        for (String mcLocale : new String[]{"es_ar", "es_cl", "es_ec", "es_es", "es_mx", "es_uy", "es_ve"}) {
            assertTrue(Files.exists(tempDir.resolve("assets/croppy_paintings/lang/" + mcLocale + ".json")),
                    "Missing variant: " + mcLocale);
        }

        String esVeJson = Files.readString(tempDir.resolve("assets/croppy_paintings/lang/es_ve.json"), StandardCharsets.UTF_8);
        assertTrue(esVeJson.contains("\"painting.croppy_paintings.asado_evening.title\": \"Noche de Asado\""));
        assertTrue(esVeJson.contains("\"painting.croppy_paintings.asado_evening.author\": \"Pinturas Croppy\""));

        String esArJson = Files.readString(tempDir.resolve("assets/croppy_paintings/lang/es_ar.json"), StandardCharsets.UTF_8);
        assertTrue(esArJson.contains("\"painting.croppy_paintings.asado_evening.title\": \"Asado Porteño\""));
        assertTrue(esArJson.contains("\"painting.croppy_paintings.asado_evening.author\": \"Pinturas Croppy\""));
    }

    @Test
    void testCustomVariantOverridesRestrictEmittedFiles(@TempDir Path tempDir) throws Exception {
        DefaultMessageCatalog catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        catalog.setCatalogs(Map.of(
                LocaleRef.ES_ES, Map.of("content.item.croppy.wheat.name", "Trigo")
        ));

        int written = ResourcePackLangCompiler.compile(
                catalog,
                tempDir,
                true,
                Map.of("es", java.util.List.of(LocaleRef.of("es", "VE"), LocaleRef.of("es", "UY")))
        );
        assertEquals(3, written); // es_es (loaded) + es_ve + es_uy
        assertTrue(Files.exists(tempDir.resolve("assets/croppy/lang/es_es.json")));
        assertTrue(Files.exists(tempDir.resolve("assets/croppy/lang/es_ve.json")));
        assertTrue(Files.exists(tempDir.resolve("assets/croppy/lang/es_uy.json")));
        assertFalse(Files.exists(tempDir.resolve("assets/croppy/lang/es_mx.json")));
    }
}
