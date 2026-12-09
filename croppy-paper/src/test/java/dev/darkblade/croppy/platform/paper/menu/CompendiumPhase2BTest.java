package dev.darkblade.croppy.platform.paper.menu;

import dev.darkblade.croppy.api.crafting.CraftingRecipe;
import dev.darkblade.croppy.api.crafting.IngredientChoice;
import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.glyph.GlyphDisplayMode;
import dev.darkblade.croppy.api.guide.GuideDefinition;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.menu.MenuDefinition;
import dev.darkblade.croppy.api.resourcepack.PackBuildResult;
import dev.darkblade.croppy.api.resourcepack.ResourcePackService;
import dev.darkblade.croppy.core.crafting.DefaultCraftingRecipeRegistry;
import dev.darkblade.croppy.core.glyph.DefaultGlyphRegistry;
import dev.darkblade.croppy.core.glyph.YamlGlyphLoader;
import dev.darkblade.croppy.core.guide.DefaultGuideRegistry;
import dev.darkblade.croppy.core.guide.YamlGuideLoader;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import dev.darkblade.croppy.core.i18n.YamlLocaleLoader;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import dev.darkblade.croppy.core.menu.DefaultMenuRegistry;
import dev.darkblade.croppy.core.menu.YamlMenuLoader;
import dev.darkblade.croppy.core.recipe.DefaultRecipeRegistry;
import dev.darkblade.croppy.platform.paper.glyph.GlyphTagResolver;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompendiumPhase2BTest {

    @Test
    void craftingDetailBuildsExactShapedAndShapelessGridsAndResolvesTags() {
        CraftingRecipe shaped = CraftingRecipe.shaped(
                Key.of("croppy", "wooden_can"),
                "watering_cans",
                "equipment",
                Key.of("croppy", "wooden_can"),
                1,
                List.of("P P", "PBP", " P "),
                Map.of(
                        'P', new IngredientChoice("#minecraft:planks"),
                        'B', new IngredientChoice("minecraft:bucket")
                )
        );

        Map<Integer, IngredientChoice> shapedGrid = CraftingDetailMenuController.buildGridSlots(shaped);
        assertEquals(6, shapedGrid.size());
        assertEquals("#minecraft:planks", shapedGrid.get(0).identifier());
        assertFalse(shapedGrid.containsKey(1));
        assertEquals("#minecraft:planks", shapedGrid.get(2).identifier());
        assertEquals("minecraft:bucket", shapedGrid.get(4).identifier());
        assertEquals("#minecraft:planks", shapedGrid.get(7).identifier());

        CraftingRecipe shapeless = CraftingRecipe.shapeless(
                Key.of("croppy", "growth_fertilizer"),
                "fertilizers",
                "misc",
                Key.of("croppy", "growth_fertilizer"),
                2,
                List.of(
                        new IngredientChoice("minecraft:bone_meal", 2),
                        new IngredientChoice("minecraft:wheat_seeds", 1)
                )
        );

        Map<Integer, IngredientChoice> shapelessGrid = CraftingDetailMenuController.buildGridSlots(shapeless);
        assertEquals(3, shapelessGrid.size());
        assertEquals("minecraft:bone_meal", shapelessGrid.get(0).identifier());
        assertEquals("minecraft:bone_meal", shapelessGrid.get(1).identifier());
        assertEquals("minecraft:wheat_seeds", shapelessGrid.get(2).identifier());

        assertEquals(Material.OAK_PLANKS, CraftingDetailMenuController.resolveTagRepresentativeMaterial("#minecraft:planks"));
        assertEquals(Material.OAK_LOG, CraftingDetailMenuController.resolveTagRepresentativeMaterial("#minecraft:logs"));
    }

    @Test
    void craftingBrowserFiltersByCategoryAndSearchAndHubComputesCounts() {
        DefaultMenuRegistry menuRegistry = new DefaultMenuRegistry();
        DefaultCraftingRecipeRegistry craftingRegistry = new DefaultCraftingRecipeRegistry();
        DefaultGuideRegistry guideRegistry = new DefaultGuideRegistry();
        DefaultRecipeRegistry recipeRegistry = new DefaultRecipeRegistry();
        DefaultItemRegistry itemRegistry = new DefaultItemRegistry();

        CraftingRecipe pot = CraftingRecipe.shaped(
                Key.of("croppy", "cooking_pot"), "stations", "building",
                Key.of("croppy", "cooking_pot"), 1,
                List.of("I I", "ICI", "III"),
                Map.of('I', new IngredientChoice("minecraft:iron_ingot"), 'C', new IngredientChoice("minecraft:cauldron"))
        );
        CraftingRecipe can = CraftingRecipe.shaped(
                Key.of("croppy", "wooden_can"), "cans", "equipment",
                Key.of("croppy", "wooden_can"), 1,
                List.of("P", "B"),
                Map.of('P', new IngredientChoice("#minecraft:planks"), 'B', new IngredientChoice("minecraft:bucket"))
        );
        craftingRegistry.register(pot);
        craftingRegistry.register(can);

        guideRegistry.register(new GuideDefinition(
                Key.of("croppy", "getting_started"), Key.of("croppy", "getting_started"),
                "Getting Started", "Intro", "Croppy", null, 10, List.of("Hello")
        ));

        ItemFactory itemFactory = new ItemFactory(stubPlugin(), itemRegistry);
        PaperMenuRenderer renderer = new PaperMenuRenderer(itemFactory);
        CraftingMenuController browser = new CraftingMenuController(menuRegistry, craftingRegistry, itemFactory, renderer, null);
        CraftingDetailMenuController detail = new CraftingDetailMenuController(menuRegistry, craftingRegistry, itemFactory, renderer, null, browser);

        assertEquals(List.of("all", "building", "equipment"), browser.resolveAvailableCategories());
        assertEquals(1, browser.filterRecipes("building", null, null).size());
        assertEquals(1, browser.filterRecipes("all", "cauldron", null).size());
        assertEquals(Optional.of(pot), detail.findByResultItem(Key.of("croppy", "cooking_pot")));

        CompendiumHubController hub = new CompendiumHubController(
                menuRegistry, recipeRegistry, null, craftingRegistry, guideRegistry, itemFactory, renderer, null);
        CompendiumHubController.HubCounts counts = hub.computeCounts(null);
        assertEquals(2, counts.totalCraftingRecipes());
        assertEquals(1, counts.totalGuides());
    }

    @Test
    void bundledMenusGuidesGlyphsAndBookRendererValidateCleanly() throws Exception {
        Path resourcesDir = Path.of("src/main/resources");
        Path repoResourcePack = Path.of("../resourcepack");

        // 1. Validate all 4 new declarative menu YAMLs parse without error
        YamlMenuLoader menuLoader = new YamlMenuLoader();
        for (String menuFile : List.of(
                "menus/compendium_hub_menu.yml",
                "menus/crafting_menu.yml",
                "menus/crafting_detail_menu.yml",
                "menus/guide_menu.yml",
                "menus/recipes_menu.yml"
        )) {
            Path p = resourcesDir.resolve(menuFile);
            assertTrue(Files.exists(p), "Expected bundled menu " + menuFile);
            MenuDefinition def = menuLoader.load(Files.newInputStream(p), p.getFileName().toString());
            assertNotNull(def);
        }

        // 2. Validate bundled glyphs/guides.yml and confirm EVERY PNG texture exists in resourcepack/
        DefaultGlyphRegistry glyphRegistry = new DefaultGlyphRegistry();
        YamlGlyphLoader glyphLoader = new YamlGlyphLoader();
        List<GlyphDefinition> bundledGlyphs = glyphLoader.loadFile(resourcesDir.resolve("glyphs/guides.yml"), "croppy");
        assertEquals(12, bundledGlyphs.size());
        for (GlyphDefinition glyph : bundledGlyphs) {
            glyphRegistry.register(glyph);
            Path expectedPng = repoResourcePack.resolve(glyph.textureResourcePath());
            assertTrue(Files.exists(expectedPng),
                    "Bundled guide glyph '" + glyph.key() + "' references missing texture: " + expectedPng);
        }

        // 3. Validate all 8 Seed-to-Table core guides load cleanly
        DefaultGuideRegistry guideRegistry = new DefaultGuideRegistry();
        YamlGuideLoader guideLoader = new YamlGuideLoader();
        for (String guideFile : List.of(
                "guides/getting_started.yml",
                "guides/crops_and_soil.yml",
                "guides/watering_and_rain.yml",
                "guides/fertilizers_and_quality.yml",
                "guides/stations_and_heat.yml",
                "guides/cooking_and_recipes.yml",
                "guides/serving_plates.yml",
                "guides/food_and_effects.yml"
        )) {
            List<GuideDefinition> loaded = guideLoader.loadFile(resourcesDir.resolve(guideFile), "croppy");
            assertEquals(1, loaded.size());
            guideRegistry.register(loaded.get(0));
        }
        assertEquals(8, guideRegistry.size());

        // 4. Load real EN and ES locales and verify GuideBookRenderer renders glyphs, fallbacks, and click links
        YamlLocaleLoader localeLoader = new YamlLocaleLoader();
        Map<LocaleRef, Map<String, String>> locales = localeLoader.loadDirectory(resourcesDir.resolve("locales"), NoOpCroppyLogger.INSTANCE);
        DefaultMessageCatalog catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        catalog.setCatalogs(locales);
        PaperMessageService messageService = new PaperMessageService(catalog, NoOpCroppyLogger.INSTANCE);

        UUID packPlayer = UUID.randomUUID();
        UUID noPackPlayer = UUID.randomUUID();
        Set<UUID> loadedPlayers = Set.of(packPlayer);
        ResourcePackService stubPack = new ResourcePackService() {
            @Override public CompletableFuture<PackBuildResult> buildPackAsync() { return CompletableFuture.completedFuture(null); }
            @Override public Optional<PackBuildResult> getActivePack() { return Optional.empty(); }
            @Override public boolean sendPack(UUID playerUniqueId) { return false; }
            @Override public int sendPackToAll() { return 0; }
            @Override public boolean hasLoadedPack(UUID playerUniqueId) { return loadedPlayers.contains(playerUniqueId); }
        };
        messageService.configureGlyphs(glyphRegistry, () -> stubPack, () -> GlyphDisplayMode.AUTO);

        GuideBookRenderer bookRenderer = new GuideBookRenderer(messageService);
        GuideDefinition gettingStarted = guideRegistry.get(Key.of("croppy", "getting_started")).orElseThrow();

        // Pack-loaded player gets PUA glyph colored WHITE + clickable /croppy compendium link
        Book enBook = bookRenderer.buildBook(packPlayer, LocaleRef.EN_US, gettingStarted);
        assertEquals(4, enBook.pages().size());
        char expectedGlyph = glyphRegistry.getCodepoint(Key.of("croppy", "guide/recipe_book")).orElseThrow();
        List<TextComponent> page1Nodes = collectTextNodes(enBook.pages().get(0));
        assertTrue(page1Nodes.stream().anyMatch(n ->
                n.content().equals(String.valueOf(expectedGlyph))
                        && GlyphTagResolver.GLYPH_FONT.equals(n.font())
                        && NamedTextColor.WHITE.equals(n.color())),
                "Expected WHITE croppy:glyphs PUA character on book page 1");
        assertTrue(hasClickCommand(enBook.pages().get(0), "/croppy compendium"),
                "Expected clickable /croppy compendium link on page 1");
        assertTrue(hasClickCommand(enBook.pages().get(3), "/croppy guide read croppy:crops_and_soil"),
                "Expected clickable Next chapter link on page 4");

        // Player without pack in es-ES gets Spanish localized text + fallback [Compendium] without raw tags
        Book esFallbackBook = bookRenderer.buildBook(noPackPlayer, LocaleRef.ES_ES, gettingStarted);
        String esPage1Plain = PlainTextComponentSerializer.plainText().serialize(esFallbackBook.pages().get(0));
        assertTrue(esPage1Plain.contains("[Compendium]"));
        assertTrue(esPage1Plain.contains("¡Bienvenido a Croppy!"));
        assertFalse(esPage1Plain.contains("<glyph:"));
        assertFalse(esPage1Plain.contains("<i18n:"));

        // GuideMenuController lookup & categories
        ItemFactory itemFactory = new ItemFactory(stubPlugin(), new DefaultItemRegistry());
        GuideMenuController guideController = new GuideMenuController(
                new DefaultMenuRegistry(), guideRegistry, itemFactory, new PaperMenuRenderer(itemFactory), messageService, bookRenderer);
        assertEquals(5, guideController.resolveAvailableCategories().size());
        assertTrue(guideController.findGuide("getting_started").isPresent());
        assertTrue(guideController.findGuide("croppy:crops_and_soil").isPresent());
        assertTrue(guideController.findGuide("croppy:food_and_effects").isPresent());
    }

    private static List<TextComponent> collectTextNodes(Component root) {
        List<TextComponent> result = new ArrayList<>();
        if (root instanceof TextComponent tc && !tc.content().isEmpty()) {
            result.add(tc);
        }
        for (Component child : root.children()) {
            result.addAll(collectTextNodes(child));
        }
        return result;
    }

    private static boolean hasClickCommand(Component root, String command) {
        ClickEvent click = root.clickEvent();
        if (click != null && click.action() == ClickEvent.Action.RUN_COMMAND && command.equals(click.value())) {
            return true;
        }
        for (Component child : root.children()) {
            if (hasClickCommand(child, command)) {
                return true;
            }
        }
        return false;
    }

    private static org.bukkit.plugin.Plugin stubPlugin() {
        return (org.bukkit.plugin.Plugin) java.lang.reflect.Proxy.newProxyInstance(
                org.bukkit.plugin.Plugin.class.getClassLoader(),
                new Class<?>[]{org.bukkit.plugin.Plugin.class},
                (proxy, method, args) -> "getName".equals(method.getName()) ? "croppy" : null
        );
    }
}
