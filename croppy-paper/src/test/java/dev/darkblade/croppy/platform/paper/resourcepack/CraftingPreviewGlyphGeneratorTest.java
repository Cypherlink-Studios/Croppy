package dev.darkblade.croppy.platform.paper.resourcepack;

import dev.darkblade.croppy.api.crafting.CraftingRecipe;
import dev.darkblade.croppy.api.crafting.IngredientChoice;
import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.core.crafting.DefaultCraftingRecipeRegistry;
import dev.darkblade.croppy.core.crafting.YamlCraftingRecipeLoader;
import dev.darkblade.croppy.core.glyph.DefaultGlyphRegistry;
import dev.darkblade.croppy.core.glyph.GlyphFontCompiler;
import dev.darkblade.croppy.platform.paper.glyph.GlyphTagResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class CraftingPreviewGlyphGeneratorTest {

    private static final Path PROJECT_ROOT = resolveProjectRoot();
    private static final Path RESOURCEPACK_DIR = PROJECT_ROOT.resolve("resourcepack");
    private static final Path CRAFTING_DIR = PROJECT_ROOT.resolve("croppy-paper/src/main/resources/crafting");
    private static final Path LOCALES_DIR = PROJECT_ROOT.resolve("croppy-paper/src/main/resources/locales");
    private static final Pattern CRAFT_PREVIEW_TAG = Pattern.compile("<craft_preview:([a-z0-9_.-]+):([a-z0-9_./-]+)>");

    @Test
    void baseTemplateHasExpectedDimensions() throws IOException {
        BufferedImage template = CraftingPreviewGlyphGenerator.loadTemplateImage();
        assertEquals(CraftingPreviewGlyphGenerator.PREVIEW_WIDTH, template.getWidth());
        assertEquals(CraftingPreviewGlyphGenerator.PREVIEW_HEIGHT, template.getHeight());
    }

    @Test
    void iconResolverResolvesVanillaCustomModelTagAndFallback() {
        PreviewIconResolver resolver = new PreviewIconResolver(
                RESOURCEPACK_DIR,
                List.of(),
                CraftingPreviewGlyphGeneratorTest.class.getClassLoader()
        );

        // Vanilla item + block from build-time extracted vanilla_icons/
        assertTrue(resolver.findIcon("minecraft:iron_ingot").isPresent(), "Expected vanilla iron_ingot icon");
        assertTrue(resolver.findIcon("minecraft:quartz_block").isPresent(), "Expected vanilla quartz_block icon");
        assertTrue(resolver.findIcon("#minecraft:planks").isPresent(), "Expected tag #minecraft:planks representative icon");

        // Custom item direct texture & model-referenced texture
        assertTrue(resolver.findIcon("croppy:wooden_can").isPresent(), "Expected custom croppy:wooden_can icon");
        assertTrue(resolver.findIcon("croppy:inspector").isPresent(), "Expected custom croppy:inspector icon via model JSON");
        assertTrue(resolver.findIcon("croppy:stove").isPresent(), "Expected custom croppy:stove icon via block/model texture");

        // Missing texture falls back safely without throwing
        assertTrue(resolver.findIcon("croppy:does_not_exist_xyz").isEmpty());
        BufferedImage fallback = resolver.resolveIcon("croppy:does_not_exist_xyz");
        assertNotNull(fallback);
        assertEquals(16, fallback.getWidth());
        assertEquals(16, fallback.getHeight());
    }

    @Test
    void isometricRendererProducesTransparentSilhouetteFor3dModels() {
        PreviewIconResolver resolver = new PreviewIconResolver(
                RESOURCEPACK_DIR,
                List.of(),
                CraftingPreviewGlyphGeneratorTest.class.getClassLoader()
        );

        for (String modelId : List.of("croppy:cooking_pot", "croppy:skillet", "croppy:stove")) {
            BufferedImage icon = resolver.findIcon(modelId).orElseThrow(
                    () -> new AssertionError("Expected 3D isometric icon for " + modelId)
            );
            assertEquals(16, icon.getWidth());
            assertEquals(16, icon.getHeight());
            // A true isometric 3D render always has transparent corner pixels (unlike a raw UV atlas)
            int topLeftAlpha = (icon.getRGB(0, 0) >>> 24) & 0xFF;
            assertEquals(0, topLeftAlpha, modelId + " should have transparent background outside 3D isometric silhouette");
            // And must have opaque rendered pixels in the center
            int opaquePixels = 0;
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    if (((icon.getRGB(x, y) >>> 24) & 0xFF) >= 128) {
                        opaquePixels++;
                    }
                }
            }
            assertTrue(opaquePixels >= 40, modelId + " rendered too few pixels: " + opaquePixels);
        }
    }

    @Test
    void generatesShapedAndShapelessPreviewsAndCompilesIntoGlyphsJson(@TempDir Path tempDir) throws IOException {
        DefaultCraftingRecipeRegistry recipeRegistry = new DefaultCraftingRecipeRegistry();
        recipeRegistry.register(CraftingRecipe.shaped(
                Key.of("croppy", "plate_clean"),
                "croppy",
                "misc",
                Key.of("croppy", "plate_clean"),
                3,
                List.of("QQ"),
                Map.of('Q', new IngredientChoice("minecraft:quartz_block"))
        ));
        recipeRegistry.register(CraftingRecipe.shapeless(
                Key.of("testaddon", "quick_mix"),
                "testaddon",
                "misc",
                Key.of("croppy", "tomato_soup"),
                1,
                List.of(
                        new IngredientChoice("minecraft:bowl", 1),
                        new IngredientChoice("#minecraft:planks", 2)
                )
        ));

        DefaultGlyphRegistry glyphRegistry = new DefaultGlyphRegistry();
        // Pre-seed a stale auto-generated glyph to verify cleanup on rebuild
        glyphRegistry.register(new GlyphDefinition(
                Key.of("croppy", "craft_preview/stale_recipe"),
                Key.of("croppy", "font/craft_preview/croppy/stale_recipe"),
                54,
                8,
                "stale"
        ));

        int generated = CraftingPreviewGlyphGenerator.generate(
                recipeRegistry,
                glyphRegistry,
                RESOURCEPACK_DIR,
                List.of(),
                tempDir,
                null
        );

        assertEquals(2, generated);
        assertTrue(glyphRegistry.get(Key.of("croppy", "craft_preview/stale_recipe")).isEmpty(),
                "Stale auto-generated preview glyphs must be cleared on rebuild");

        Path platePng = tempDir.resolve("assets/croppy/textures/font/craft_preview/croppy/plate_clean.png");
        Path addonPng = tempDir.resolve("assets/croppy/textures/font/craft_preview/testaddon/quick_mix.png");
        assertTrue(Files.isRegularFile(platePng), "Expected generated core preview PNG");
        assertTrue(Files.isRegularFile(addonPng), "Expected generated addon preview PNG");

        BufferedImage decoded = ImageIO.read(platePng.toFile());
        assertEquals(120, decoded.getWidth());
        assertEquals(60, decoded.getHeight());

        // Compile font JSON and confirm both preview glyphs are present
        GlyphFontCompiler.compile(glyphRegistry, tempDir);
        Path fontJson = tempDir.resolve("assets/croppy/font/glyphs.json");
        assertTrue(Files.isRegularFile(fontJson));
        String jsonContent = Files.readString(fontJson, StandardCharsets.UTF_8);
        assertTrue(jsonContent.contains("croppy:font/craft_preview/croppy/plate_clean.png"));
        assertTrue(jsonContent.contains("croppy:font/craft_preview/testaddon/quick_mix.png"));
    }

    @Test
    void craftPreviewTagRendersPaddedGlyphWhenActiveAndCleanFallbackWhenDisabled() {
        DefaultGlyphRegistry glyphRegistry = new DefaultGlyphRegistry();
        Key previewKey = CraftingPreviewGlyphGenerator.previewGlyphKey(Key.of("croppy", "stove"));
        glyphRegistry.register(new GlyphDefinition(
                previewKey,
                Key.of("croppy", "font/craft_preview/croppy/stove"),
                CraftingPreviewGlyphGenerator.GLYPH_HEIGHT,
                CraftingPreviewGlyphGenerator.GLYPH_ASCENT,
                CraftingPreviewGlyphGenerator.DEFAULT_FALLBACK
        ));

        String template = "<hover:show_text:'<gold>Rustic Stove</gold><br><craft_preview:croppy:stove><br><gray>Click</gray>'>Stove</hover>";

        MiniMessage activeMm = MiniMessage.builder()
                .editTags(tags -> tags.resolver(GlyphTagResolver.create(glyphRegistry, true)))
                .build();
        Component activeRendered = activeMm.deserialize(template);
        HoverEvent<?> activeHover = activeRendered.hoverEvent();
        assertNotNull(activeHover);
        Component activeTooltip = assertInstanceOf(Component.class, activeHover.value());
        String activePlain = PlainTextComponentSerializer.plainText().serialize(activeTooltip);
        char expectedChar = glyphRegistry.getCodepoint(previewKey).orElseThrow();
        assertTrue(activePlain.indexOf(expectedChar) >= 0, "Active hover tooltip must contain preview glyph PUA char");
        assertTrue(activePlain.contains("\n".repeat(GlyphTagResolver.CRAFT_PREVIEW_PADDING_LINES)),
                "Active hover tooltip must include calibrated vertical padding newlines");
        assertTrue(containsWhiteGlyphFont(activeTooltip), "Preview glyph must be WHITE in croppy:glyphs font");

        MiniMessage fallbackMm = MiniMessage.builder()
                .editTags(tags -> tags.resolver(GlyphTagResolver.create(glyphRegistry, false)))
                .build();
        Component fallbackRendered = fallbackMm.deserialize(template);
        Component fallbackTooltip = assertInstanceOf(Component.class, fallbackRendered.hoverEvent().value());
        String fallbackPlain = PlainTextComponentSerializer.plainText().serialize(fallbackTooltip);
        assertTrue(fallbackPlain.contains("Click to view 3x3 recipe"));
        assertFalse(fallbackPlain.contains("\n\n"), "Fallback tooltip must not emit empty padding lines");

        // Unknown recipe key degrades silently without throwing
        Component unknownRendered = activeMm.deserialize("<craft_preview:croppy:nonexistent>");
        assertEquals("", PlainTextComponentSerializer.plainText().serialize(unknownRendered));
    }

    @Test
    void allCoreLocaleCraftPreviewTagsMatchRegisteredCoreCraftingRecipes() throws IOException {
        YamlCraftingRecipeLoader loader = new YamlCraftingRecipeLoader();
        DefaultCraftingRecipeRegistry coreRecipes = new DefaultCraftingRecipeRegistry();
        loader.loadAll(CRAFTING_DIR, coreRecipes, NoOpCroppyLogger.INSTANCE);
        Set<String> registeredRecipeKeys = new HashSet<>();
        for (CraftingRecipe recipe : coreRecipes.values()) {
            registeredRecipeKeys.add(recipe.key().asString());
        }
        assertFalse(registeredRecipeKeys.isEmpty());

        for (String localeFile : List.of("en-US.yml", "es-ES.yml")) {
            String content = Files.readString(LOCALES_DIR.resolve(localeFile), StandardCharsets.UTF_8);
            Matcher matcher = CRAFT_PREVIEW_TAG.matcher(content);
            int matches = 0;
            while (matcher.find()) {
                matches++;
                String recipeKey = matcher.group(1) + ":" + matcher.group(2);
                assertTrue(registeredRecipeKeys.contains(recipeKey),
                        localeFile + " references unknown craft_preview recipe: " + recipeKey);
            }
            assertTrue(matches >= 10, "Expected core guide crafting links in " + localeFile + " to use <craft_preview:...>");
        }
    }

    private static boolean containsWhiteGlyphFont(Component component) {
        if (GlyphTagResolver.GLYPH_FONT.equals(component.font())
                && NamedTextColor.WHITE.equals(component.color())) {
            return true;
        }
        for (Component child : component.children()) {
            if (containsWhiteGlyphFont(child)) {
                return true;
            }
        }
        return false;
    }

    private static Path resolveProjectRoot() {
        Path cwd = Path.of("").toAbsolutePath();
        if (Files.isDirectory(cwd.resolve("resourcepack"))) {
            return cwd;
        }
        if (cwd.getParent() != null && Files.isDirectory(cwd.getParent().resolve("resourcepack"))) {
            return cwd.getParent();
        }
        return cwd;
    }
}
