package dev.darkblade.croppy.platform.paper.resourcepack;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.glyph.GlyphRegistry;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.item.ItemRegistry;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Generates 16x16 inline and large icon glyphs for every registered {@link ItemDefinition}
 * (both flat 2D sprites and 3D isometric Blockbench station/cookware renders via
 * {@link PreviewIconResolver} + {@link ModelIsometricRenderer}) so any menu, chat message,
 * actionbar, hologram, or guide can embed {@code <icon:ns:id>} or {@code <icon:ns:id:lg>}.
 */
public final class ItemIconGlyphGenerator {

    public static final String INLINE_GLYPH_PREFIX = "item_icon/";
    public static final String LARGE_GLYPH_PREFIX = "item_icon_lg/";

    public static final int INLINE_HEIGHT = 10;
    public static final int INLINE_ASCENT = 8;

    public static final int LARGE_HEIGHT = 16;
    public static final int LARGE_ASCENT = 12;

    private ItemIconGlyphGenerator() {}

    /**
     * Computes the canonical auto-generated glyph key for an item icon.
     *
     * @param itemKey item identifier
     * @param large   true for 16px header variant ({@code :lg}), false for 10px inline variant
     */
    public static Key iconGlyphKey(Key itemKey, boolean large) {
        Objects.requireNonNull(itemKey, "itemKey cannot be null");
        String prefix = large ? LARGE_GLYPH_PREFIX : INLINE_GLYPH_PREFIX;
        return Key.of(itemKey.namespace(), prefix + itemKey.value());
    }

    /**
     * Generates one shared 16x16 PNG per registered item into {@code generatedOutputRoot} and
     * registers both inline ({@code item_icon/*}) and large ({@code item_icon_lg/*}) glyphs
     * in {@code glyphRegistry}.
     *
     * @return number of item icons generated
     */
    public static int generate(
            ItemRegistry itemRegistry,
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

        // Clear stale auto-generated item icon glyphs on reload/rebuild
        glyphRegistry.unregisterAll(def -> {
            String val = def.key().value();
            return val.startsWith(INLINE_GLYPH_PREFIX) || val.startsWith(LARGE_GLYPH_PREFIX);
        });

        if (itemRegistry == null || itemRegistry.isEmpty()) {
            return 0;
        }

        List<Key> sortedKeys = itemRegistry.values().stream()
                .map(ItemDefinition::getKey)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();

        int generatedCount = 0;
        for (Key itemKey : sortedKeys) {
            Optional<BufferedImage> iconOpt = iconResolver.findIcon(itemKey.asString());
            if (iconOpt.isEmpty()) {
                continue;
            }

            String ns = itemKey.namespace();
            String val = itemKey.value();
            Path outFile = generatedOutputRoot.resolve(
                    "assets/croppy/textures/font/item_icon/" + ns + "/" + val + ".png"
            );
            Files.createDirectories(outFile.getParent());
            ImageIO.write(iconOpt.get(), "PNG", outFile.toFile());

            Key sharedTextureKey = Key.of(Key.DEFAULT_NAMESPACE, "font/item_icon/" + ns + "/" + val);

            glyphRegistry.register(new GlyphDefinition(
                    iconGlyphKey(itemKey, false),
                    sharedTextureKey,
                    INLINE_HEIGHT,
                    INLINE_ASCENT,
                    ""
            ));
            glyphRegistry.register(new GlyphDefinition(
                    iconGlyphKey(itemKey, true),
                    sharedTextureKey,
                    LARGE_HEIGHT,
                    LARGE_ASCENT,
                    ""
            ));
            generatedCount++;
        }

        if (logger != null && generatedCount > 0) {
            int finalCount = generatedCount;
            logger.debug(LogChannel.PACK, () -> "Generated " + finalCount + " inline/large item icon glyphs.");
        }
        return generatedCount;
    }
}
