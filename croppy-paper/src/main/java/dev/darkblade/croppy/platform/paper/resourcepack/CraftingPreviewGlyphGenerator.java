package dev.darkblade.croppy.platform.paper.resourcepack;

import dev.darkblade.croppy.api.crafting.CraftingRecipe;
import dev.darkblade.croppy.api.crafting.CraftingRecipeRegistry;
import dev.darkblade.croppy.api.crafting.CraftingType;
import dev.darkblade.croppy.api.crafting.IngredientChoice;
import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.glyph.GlyphRegistry;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Synthesizes 3x3 crafting grid preview PNGs for every registered {@link CraftingRecipe}
 * (both Croppy Core and installed addons) during companion resource pack compilation and
 * auto-registers their {@link GlyphDefinition}s in {@link GlyphRegistry}.
 */
public final class CraftingPreviewGlyphGenerator {

    public static final String GLYPH_VALUE_PREFIX = "craft_preview/";
    public static final String TEMPLATE_RESOURCE_PATH = "preview/craft_preview_grid.png";

    public static final int PREVIEW_WIDTH = 120;
    public static final int PREVIEW_HEIGHT = 60;
    public static final int GLYPH_HEIGHT = 54;
    public static final int GLYPH_ASCENT = 8;

    public static final int GRID_ORIGIN_X = 4;
    public static final int GRID_ORIGIN_Y = 4;
    public static final int SLOT_PITCH = 18;
    public static final int OUTPUT_ICON_X = 95;
    public static final int OUTPUT_ICON_Y = 22;

    public static final String DEFAULT_FALLBACK = "<gray>Click to view 3x3 recipe</gray>";

    /**
     * Minimal 3x5 pixel-art bitmaps for digits 0-9 (rendered on output slot when resultAmount > 1).
     */
    private static final int[][] DIGIT_BITMAPS = {
            {0b111, 0b101, 0b101, 0b101, 0b111}, // 0
            {0b010, 0b110, 0b010, 0b010, 0b111}, // 1
            {0b111, 0b001, 0b111, 0b100, 0b111}, // 2
            {0b111, 0b001, 0b111, 0b001, 0b111}, // 3
            {0b101, 0b101, 0b111, 0b001, 0b001}, // 4
            {0b111, 0b100, 0b111, 0b001, 0b111}, // 5
            {0b111, 0b100, 0b111, 0b101, 0b111}, // 6
            {0b111, 0b001, 0b001, 0b010, 0b010}, // 7
            {0b111, 0b101, 0b111, 0b101, 0b111}, // 8
            {0b111, 0b101, 0b111, 0b001, 0b111}  // 9
    };

    private CraftingPreviewGlyphGenerator() {}

    /**
     * Computes the canonical auto-generated glyph key for a crafting recipe key.
     */
    public static Key previewGlyphKey(Key recipeKey) {
        Objects.requireNonNull(recipeKey, "recipeKey cannot be null");
        return Key.of(recipeKey.namespace(), GLYPH_VALUE_PREFIX + recipeKey.value());
    }

    /**
     * Generates composite 3x3 crafting preview PNGs into {@code generatedOutputRoot} and
     * registers their {@link GlyphDefinition}s in {@code glyphRegistry}.
     *
     * @return number of crafting preview glyphs generated
     */
    public static int generate(
            CraftingRecipeRegistry recipeRegistry,
            GlyphRegistry glyphRegistry,
            Path basePackDir,
            List<Path> addonAssetSources,
            Path generatedOutputRoot,
            CroppyLogger logger
    ) throws IOException {
        return generate(
                recipeRegistry,
                glyphRegistry,
                new PreviewIconResolver(basePackDir, addonAssetSources, CraftingPreviewGlyphGenerator.class.getClassLoader()),
                generatedOutputRoot,
                logger
        );
    }

    /**
     * Generates composite 3x3 crafting preview PNGs using an explicit {@link PreviewIconResolver}
     * (supporting isolated unit testing).
     */
    public static int generate(
            CraftingRecipeRegistry recipeRegistry,
            GlyphRegistry glyphRegistry,
            PreviewIconResolver iconResolver,
            Path generatedOutputRoot,
            CroppyLogger logger
    ) throws IOException {
        Objects.requireNonNull(iconResolver, "iconResolver cannot be null");
        Objects.requireNonNull(generatedOutputRoot, "generatedOutputRoot cannot be null");

        if (glyphRegistry == null) {
            return 0;
        }

        // Clear stale auto-generated craft_preview glyphs on reload/rebuild
        glyphRegistry.unregisterAll(def -> def.key().value().startsWith(GLYPH_VALUE_PREFIX));

        if (recipeRegistry == null || recipeRegistry.isEmpty()) {
            return 0;
        }

        BufferedImage template = loadTemplateImage();
        List<CraftingRecipe> sortedRecipes = recipeRegistry.values().stream()
                .sorted(Comparator.comparing(CraftingRecipe::key))
                .toList();

        int generatedCount = 0;
        for (CraftingRecipe recipe : sortedRecipes) {
            BufferedImage preview = compositeRecipe(template, recipe, iconResolver);
            String ns = recipe.key().namespace();
            String val = recipe.key().value();

            Path outFile = generatedOutputRoot.resolve(
                    "assets/croppy/textures/font/craft_preview/" + ns + "/" + val + ".png"
            );
            Files.createDirectories(outFile.getParent());
            ImageIO.write(preview, "PNG", outFile.toFile());

            Key glyphKey = previewGlyphKey(recipe.key());
            Key textureKey = Key.of(Key.DEFAULT_NAMESPACE, "font/craft_preview/" + ns + "/" + val);
            GlyphDefinition def = new GlyphDefinition(
                    glyphKey,
                    textureKey,
                    GLYPH_HEIGHT,
                    GLYPH_ASCENT,
                    DEFAULT_FALLBACK
            );
            glyphRegistry.register(def);
            generatedCount++;
        }

        if (logger != null && generatedCount > 0) {
            int finalCount = generatedCount;
            logger.debug(LogChannel.PACK, () -> "Generated " + finalCount + " crafting preview glyphs.");
        }
        return generatedCount;
    }

    static BufferedImage compositeRecipe(
            BufferedImage template,
            CraftingRecipe recipe,
            PreviewIconResolver iconResolver
    ) {
        BufferedImage canvas = new BufferedImage(PREVIEW_WIDTH, PREVIEW_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        try {
            g.drawImage(template, 0, 0, null);

            if (recipe.type() == CraftingType.SHAPED) {
                List<String> shape = recipe.shape();
                int rowOffset = (shape.size() == 1) ? 1 : 0;
                for (int r = 0; r < shape.size() && (r + rowOffset) < 3; r++) {
                    String row = shape.get(r);
                    for (int c = 0; c < row.length() && c < 3; c++) {
                        char symbol = row.charAt(c);
                        if (symbol == ' ') {
                            continue;
                        }
                        IngredientChoice choice = recipe.shapedIngredients().get(symbol);
                        if (choice == null) {
                            continue;
                        }
                        BufferedImage icon = iconResolver.resolveIcon(choice.identifier());
                        int x = GRID_ORIGIN_X + c * SLOT_PITCH;
                        int y = GRID_ORIGIN_Y + (r + rowOffset) * SLOT_PITCH;
                        g.drawImage(icon, x, y, null);
                    }
                }
            } else if (recipe.type() == CraftingType.SHAPELESS) {
                int slot = 0;
                for (IngredientChoice choice : recipe.shapelessIngredients()) {
                    BufferedImage icon = iconResolver.resolveIcon(choice.identifier());
                    for (int i = 0; i < choice.amount() && slot < 9; i++, slot++) {
                        int c = slot % 3;
                        int r = slot / 3;
                        int x = GRID_ORIGIN_X + c * SLOT_PITCH;
                        int y = GRID_ORIGIN_Y + r * SLOT_PITCH;
                        g.drawImage(icon, x, y, null);
                    }
                }
            }

            BufferedImage resultIcon = iconResolver.resolveIcon(recipe.resultItemKey());
            g.drawImage(resultIcon, OUTPUT_ICON_X, OUTPUT_ICON_Y, null);

            if (recipe.resultAmount() > 1) {
                drawStackCount(g, recipe.resultAmount(), OUTPUT_ICON_X + 16, OUTPUT_ICON_Y + 16);
            }
        } finally {
            g.dispose();
        }
        return canvas;
    }

    static BufferedImage loadTemplateImage() throws IOException {
        try (InputStream in = CraftingPreviewGlyphGenerator.class.getClassLoader()
                .getResourceAsStream(TEMPLATE_RESOURCE_PATH)) {
            if (in == null) {
                throw new IOException("Missing crafting preview template resource: " + TEMPLATE_RESOURCE_PATH);
            }
            BufferedImage img = ImageIO.read(in);
            if (img == null) {
                throw new IOException("Failed to decode crafting preview template: " + TEMPLATE_RESOURCE_PATH);
            }
            return img;
        }
    }

    private static void drawStackCount(Graphics2D g, int amount, int rightX, int bottomY) {
        String text = String.valueOf(Math.min(amount, 99));
        int totalWidth = text.length() * 4 - 1;
        int startX = rightX - totalWidth;
        int startY = bottomY - 5;

        // 1px dark drop shadow for readability over bright icons
        g.setColor(new Color(0x20, 0x20, 0x20, 0xFF));
        drawDigits(g, text, startX + 1, startY + 1);

        g.setColor(Color.WHITE);
        drawDigits(g, text, startX, startY);
    }

    private static void drawDigits(Graphics2D g, String text, int startX, int startY) {
        for (int i = 0; i < text.length(); i++) {
            int digit = text.charAt(i) - '0';
            if (digit < 0 || digit > 9) {
                continue;
            }
            int[] rows = DIGIT_BITMAPS[digit];
            int dx = startX + i * 4;
            for (int r = 0; r < rows.length; r++) {
                int bits = rows[r];
                for (int c = 0; c < 3; c++) {
                    if ((bits & (1 << (2 - c))) != 0) {
                        g.fillRect(dx + c, startY + r, 1, 1);
                    }
                }
            }
        }
    }
}
