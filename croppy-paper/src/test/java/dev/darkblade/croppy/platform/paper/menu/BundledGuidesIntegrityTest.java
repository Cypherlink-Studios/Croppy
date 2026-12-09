package dev.darkblade.croppy.platform.paper.menu;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.glyph.GlyphDisplayMode;
import dev.darkblade.croppy.api.guide.GuideDefinition;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.core.glyph.DefaultGlyphRegistry;
import dev.darkblade.croppy.core.glyph.YamlGlyphLoader;
import dev.darkblade.croppy.core.guide.DefaultGuideRegistry;
import dev.darkblade.croppy.core.guide.YamlGuideLoader;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import dev.darkblade.croppy.core.i18n.YamlLocaleLoader;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import dev.darkblade.croppy.core.item.YamlItemLoader;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class BundledGuidesIntegrityTest {

    private static final Pattern GLYPH_TAG_PATTERN = Pattern.compile("<glyph:([^>]+)>");
    private static final Pattern I18N_TAG_PATTERN = Pattern.compile("<i18n:([^>]+)>");

    private static final List<ExpectedGuide> EXPECTED_GUIDES = List.of(
            new ExpectedGuide("croppy:getting_started", "croppy:getting_started", 10, "croppy:recipe_book"),
            new ExpectedGuide("croppy:crops_and_soil", "croppy:farming", 20, "croppy:tomato_seeds"),
            new ExpectedGuide("croppy:watering_and_rain", "croppy:farming", 30, "croppy:wooden_can"),
            new ExpectedGuide("croppy:fertilizers_and_quality", "croppy:farming", 40, "croppy:growth_fertilizer"),
            new ExpectedGuide("croppy:stations_and_heat", "croppy:cooking", 50, "croppy:stove"),
            new ExpectedGuide("croppy:cooking_and_recipes", "croppy:cooking", 60, "croppy:tomato_soup"),
            new ExpectedGuide("croppy:serving_plates", "croppy:table", 70, "croppy:plate_clean"),
            new ExpectedGuide("croppy:food_and_effects", "croppy:table", 80, "croppy:fried_egg")
    );

    private record ExpectedGuide(String id, String category, int order, String icon) {}

    @Test
    @DisplayName("Verify all 8 Seed-to-Table bundled core guides load in deterministic order with valid icons")
    void testBundledGuidesLoadAndOrder() throws Exception {
        Path guidesDir = Paths.get("src", "main", "resources", "guides");
        assertTrue(Files.isDirectory(guidesDir), "guides resource directory must exist");

        assertFalse(Files.exists(guidesDir.resolve("farming_basics.yml")), "Legacy farming_basics.yml must be removed");
        assertFalse(Files.exists(guidesDir.resolve("cooking_and_discovery.yml")), "Legacy cooking_and_discovery.yml must be removed");

        DefaultGuideRegistry guideRegistry = new DefaultGuideRegistry();
        YamlGuideLoader guideLoader = new YamlGuideLoader();

        try (Stream<Path> files = Files.list(guidesDir)) {
            List<Path> yamlFiles = files.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
            assertEquals(8, yamlFiles.size(), "Must bundle exactly 8 Seed-to-Table guide YAML files");
            for (Path file : yamlFiles) {
                for (GuideDefinition def : guideLoader.loadFile(file, Key.DEFAULT_NAMESPACE)) {
                    guideRegistry.register(def);
                }
            }
        }

        DefaultItemRegistry itemRegistry = new DefaultItemRegistry();
        new YamlItemLoader().loadAllCategories(Paths.get("src", "main", "resources", "items"), Logger.getAnonymousLogger(), itemRegistry);

        List<GuideDefinition> ordered = guideRegistry.getOrdered();
        assertEquals(EXPECTED_GUIDES.size(), ordered.size(), "GuideRegistry must hold all 8 core guides");

        for (int i = 0; i < EXPECTED_GUIDES.size(); i++) {
            ExpectedGuide expected = EXPECTED_GUIDES.get(i);
            GuideDefinition actual = ordered.get(i);
            assertEquals(expected.id(), actual.key().asString(), "Guide ID mismatch at index " + i);
            assertEquals(expected.category(), actual.category().asString(), "Category mismatch for " + expected.id());
            assertEquals(expected.order(), actual.order(), "Order mismatch for " + expected.id());
            assertEquals(expected.icon(), actual.icon().asString(), "Icon mismatch for " + expected.id());
            assertEquals(4, actual.pages().size(), "Each 4P guide chapter must have exactly 4 pages: " + expected.id());
            assertTrue(itemRegistry.get(actual.icon()).isPresent(),
                    "Guide icon '" + actual.icon() + "' for " + expected.id() + " must exist in bundled items");
        }
    }

    @Test
    @DisplayName("Verify all bundled guide glyphs reference existing companion resource pack PNG textures")
    void testBundledGuideGlyphTexturesExist() throws Exception {
        Path glyphsFile = Paths.get("src", "main", "resources", "glyphs", "guides.yml");
        assertTrue(Files.isRegularFile(glyphsFile), "glyphs/guides.yml must exist");

        YamlGlyphLoader glyphLoader = new YamlGlyphLoader();
        List<GlyphDefinition> glyphs = glyphLoader.loadFile(glyphsFile, Key.DEFAULT_NAMESPACE);
        assertFalse(glyphs.isEmpty(), "glyphs/guides.yml must declare guide glyphs");

        Path rpRoot = Paths.get("..", "resourcepack");
        if (!Files.isDirectory(rpRoot)) {
            rpRoot = Paths.get("resourcepack");
        }
        assertTrue(Files.isDirectory(rpRoot), "Companion resourcepack directory must exist at " + rpRoot.toAbsolutePath());

        for (GlyphDefinition glyph : glyphs) {
            Path textureFile = rpRoot.resolve(glyph.textureResourcePath());
            assertTrue(Files.isRegularFile(textureFile),
                    "Glyph '" + glyph.key() + "' references missing texture: " + textureFile.toAbsolutePath());
        }
    }

    @Test
    @DisplayName("Verify all 8 bundled core guides resolve and render cleanly in en-US and es-ES")
    void testBundledGuidesRenderCleanlyInAllLocales() throws Exception {
        DefaultGuideRegistry guideRegistry = new DefaultGuideRegistry();
        YamlGuideLoader guideLoader = new YamlGuideLoader();
        try (Stream<Path> files = Files.list(Paths.get("src", "main", "resources", "guides"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".yml")).toList()) {
                for (GuideDefinition def : guideLoader.loadFile(file, Key.DEFAULT_NAMESPACE)) {
                    guideRegistry.register(def);
                }
            }
        }

        DefaultGlyphRegistry glyphRegistry = new DefaultGlyphRegistry();
        for (GlyphDefinition glyph : new YamlGlyphLoader().loadFile(
                Paths.get("src", "main", "resources", "glyphs", "guides.yml"), Key.DEFAULT_NAMESPACE)) {
            glyphRegistry.register(glyph);
        }

        DefaultMessageCatalog catalog = new DefaultMessageCatalog();
        YamlLocaleLoader localeLoader = new YamlLocaleLoader();
        for (String code : List.of("en-US", "es-ES")) {
            LocaleRef localeRef = LocaleRef.parse(code);
            Map<String, String> entries = localeLoader.loadFile(
                    Paths.get("src", "main", "resources", "locales", code + ".yml"));
            catalog.registerLocale(localeRef, entries);
        }

        PaperMessageService messageService = new PaperMessageService(catalog, NoOpCroppyLogger.INSTANCE);
        messageService.configureGlyphs(glyphRegistry, () -> null, () -> GlyphDisplayMode.ALWAYS_FALLBACK);
        GuideBookRenderer bookRenderer = new GuideBookRenderer(messageService);

        List<LocaleRef> locales = List.of(LocaleRef.EN_US, LocaleRef.parse("es-ES"));
        PlainTextComponentSerializer plain = PlainTextComponentSerializer.plainText();

        for (LocaleRef locale : locales) {
            for (String cat : List.of("getting_started", "farming", "cooking", "table")) {
                String catKey = "compendium.guide.category." + cat;
                String resolvedCat = messageService.resolveInline(locale, Key.DEFAULT_NAMESPACE, "<i18n:" + catKey + ">");
                assertFalse(I18N_TAG_PATTERN.matcher(resolvedCat).find(),
                        "Missing category key '" + catKey + "' in locale " + locale);
                assertFalse(resolvedCat.isBlank(), "Category label must not be blank for " + catKey);
            }

            for (GuideDefinition guide : guideRegistry.getOrdered()) {
                String resolvedTitle = messageService.resolveInline(locale, guide.key().namespace(), guide.title());
                String resolvedSubtitle = messageService.resolveInline(locale, guide.key().namespace(), guide.subtitle());
                assertFalse(I18N_TAG_PATTERN.matcher(resolvedTitle).find(),
                        "Unresolved <i18n:...> in title of " + guide.key() + " (" + locale + ")");
                assertFalse(I18N_TAG_PATTERN.matcher(resolvedSubtitle).find(),
                        "Unresolved <i18n:...> in subtitle of " + guide.key() + " (" + locale + ")");

                for (int pageIdx = 0; pageIdx < guide.pages().size(); pageIdx++) {
                    String resolvedPage = messageService.resolveInline(
                            locale, guide.key().namespace(), guide.pages().get(pageIdx));
                    assertFalse(I18N_TAG_PATTERN.matcher(resolvedPage).find(),
                            "Unresolved <i18n:...> in " + guide.key() + " page " + (pageIdx + 1) + " (" + locale + ")");
                    assertFalse(resolvedPage.contains("§"),
                            "Legacy section char prohibited in " + guide.key() + " page " + (pageIdx + 1) + " (" + locale + ")");

                    Matcher glyphMatcher = GLYPH_TAG_PATTERN.matcher(resolvedPage);
                    while (glyphMatcher.find()) {
                        Key glyphKey = Key.parse(glyphMatcher.group(1));
                        assertTrue(glyphRegistry.get(glyphKey).isPresent(),
                                "Unknown glyph '" + glyphKey + "' referenced in " + guide.key() + " page " + (pageIdx + 1));
                    }
                }

                Book book = bookRenderer.buildBook(UUID.randomUUID(), locale, guide);
                assertEquals(4, book.pages().size(), "Rendered book must have 4 pages for " + guide.key());
                for (int pageIdx = 0; pageIdx < book.pages().size(); pageIdx++) {
                    Component pageComp = book.pages().get(pageIdx);
                    String plainText = plain.serialize(pageComp);
                    assertFalse(plainText.isBlank(), "Rendered page must not be blank for " + guide.key());
                    assertFalse(plainText.contains("§"), "Rendered page must not contain §");
                    int estimatedLines = estimateBookLines(plainText);
                    assertTrue(estimatedLines <= 13,
                            "Page " + (pageIdx + 1) + " of " + guide.key() + " (" + locale + ") exceeds 13 estimated lines ("
                                    + estimatedLines + " lines):\n" + plainText);
                }
            }
        }
    }

    private static int estimateBookLines(String plainText) {
        String trimmed = plainText.stripTrailing();
        String[] rawLines = trimmed.split("\n", -1);
        int total = 0;
        for (String line : rawLines) {
            if (line.isEmpty()) {
                total += 1;
            } else {
                total += Math.max(1, (int) Math.ceil(line.length() / 21.0));
            }
        }
        return total;
    }
}
