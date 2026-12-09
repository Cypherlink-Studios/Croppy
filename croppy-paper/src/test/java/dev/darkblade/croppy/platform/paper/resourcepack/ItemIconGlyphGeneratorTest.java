package dev.darkblade.croppy.platform.paper.resourcepack;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.core.glyph.DefaultGlyphRegistry;
import dev.darkblade.croppy.core.glyph.GlyphFontCompiler;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import dev.darkblade.croppy.platform.paper.glyph.GlyphTagResolver;
import net.kyori.adventure.text.Component;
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
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ItemIconGlyphGeneratorTest {

    private static final Path RESOURCEPACK_DIR = resolveProjectRoot().resolve("resourcepack");

    @Test
    void generatesSharedPngFor2dItemsAnd3dStationsAndCleansStaleEntries(@TempDir Path tempDir) throws IOException {
        DefaultItemRegistry itemRegistry = new DefaultItemRegistry();
        itemRegistry.register(simpleItem("croppy", "wooden_can"));
        itemRegistry.register(simpleItem("croppy", "cooking_pot"));
        itemRegistry.register(simpleItem("croppy", "stove"));
        itemRegistry.register(simpleItem("croppy", "missing_texture_item"));

        DefaultGlyphRegistry glyphRegistry = new DefaultGlyphRegistry();
        // Stale auto-generated entries should be cleared on rebuild
        glyphRegistry.register(new GlyphDefinition(
                Key.of("croppy", "item_icon/stale_item"),
                Key.of("croppy", "font/item_icon/croppy/stale_item"),
                10, 8, ""
        ));
        glyphRegistry.register(new GlyphDefinition(
                Key.of("croppy", "item_icon_lg/stale_item"),
                Key.of("croppy", "font/item_icon/croppy/stale_item"),
                16, 12, ""
        ));

        PreviewIconResolver resolver = new PreviewIconResolver(
                RESOURCEPACK_DIR,
                List.of(),
                ItemIconGlyphGeneratorTest.class.getClassLoader()
        );

        int count = ItemIconGlyphGenerator.generate(itemRegistry, glyphRegistry, resolver, tempDir, null);
        assertEquals(3, count, "Expected 3 valid items (2D wooden_can + 3D cooking_pot & stove), skipping untextured item");

        assertTrue(glyphRegistry.get(Key.of("croppy", "item_icon/stale_item")).isEmpty());
        assertTrue(glyphRegistry.get(Key.of("croppy", "item_icon_lg/stale_item")).isEmpty());
        assertTrue(glyphRegistry.get(Key.of("croppy", "item_icon/missing_texture_item")).isEmpty());

        Path potPng = tempDir.resolve("assets/croppy/textures/font/item_icon/croppy/cooking_pot.png");
        assertTrue(Files.isRegularFile(potPng));
        BufferedImage potImg = ImageIO.read(potPng.toFile());
        assertEquals(16, potImg.getWidth());
        assertEquals(16, potImg.getHeight());
        assertEquals(0, (potImg.getRGB(0, 0) >>> 24) & 0xFF, "3D isometric cooking_pot icon should have transparent corner");

        GlyphDefinition inlineDef = glyphRegistry.get(Key.of("croppy", "item_icon/cooking_pot")).orElseThrow();
        GlyphDefinition largeDef = glyphRegistry.get(Key.of("croppy", "item_icon_lg/cooking_pot")).orElseThrow();
        assertEquals(inlineDef.texture(), largeDef.texture(), "Inline and :lg glyphs must share the same PNG texture");
        assertEquals(ItemIconGlyphGenerator.INLINE_HEIGHT, inlineDef.height());
        assertEquals(ItemIconGlyphGenerator.LARGE_HEIGHT, largeDef.height());

        GlyphFontCompiler.compile(glyphRegistry, tempDir);
        String fontJson = Files.readString(tempDir.resolve("assets/croppy/font/glyphs.json"), StandardCharsets.UTF_8);
        assertTrue(fontJson.contains("croppy:font/item_icon/croppy/cooking_pot.png"));
        assertTrue(fontJson.contains("croppy:font/item_icon/croppy/wooden_can.png"));
    }

    @Test
    void iconTagResolvesInlineLargeUnnamespacedFallbackAndUnknown() {
        DefaultGlyphRegistry glyphRegistry = new DefaultGlyphRegistry();
        Key inlineKey = ItemIconGlyphGenerator.iconGlyphKey(Key.of("croppy", "stove"), false);
        Key largeKey = ItemIconGlyphGenerator.iconGlyphKey(Key.of("croppy", "stove"), true);
        glyphRegistry.register(new GlyphDefinition(inlineKey, Key.of("croppy", "font/item_icon/croppy/stove"), 10, 8, ""));
        glyphRegistry.register(new GlyphDefinition(largeKey, Key.of("croppy", "font/item_icon/croppy/stove"), 16, 12, ""));

        char inlineChar = glyphRegistry.getCodepoint(inlineKey).orElseThrow();
        char largeChar = glyphRegistry.getCodepoint(largeKey).orElseThrow();

        MiniMessage activeMm = MiniMessage.builder()
                .editTags(tags -> tags.resolver(GlyphTagResolver.create(glyphRegistry, true)))
                .build();

        Component c1 = activeMm.deserialize("<gold><icon:croppy:stove> Stove</gold>");
        assertTrue(PlainTextComponentSerializer.plainText().serialize(c1).indexOf(inlineChar) >= 0);
        assertTrue(containsWhiteGlyph(c1, inlineChar));

        Component c2 = activeMm.deserialize("<icon:stove>");
        assertEquals(String.valueOf(inlineChar), PlainTextComponentSerializer.plainText().serialize(c2));

        Component c3 = activeMm.deserialize("<icon:croppy:stove:lg>");
        assertEquals(String.valueOf(largeChar), PlainTextComponentSerializer.plainText().serialize(c3));

        Component c4 = activeMm.deserialize("<icon:stove:lg>");
        assertEquals(String.valueOf(largeChar), PlainTextComponentSerializer.plainText().serialize(c4));

        // Unknown item degrades cleanly to empty
        Component unknown = activeMm.deserialize("<icon:croppy:does_not_exist>");
        assertEquals("", PlainTextComponentSerializer.plainText().serialize(unknown));

        // Disabled glyphs (no resource pack) degrade cleanly to empty without breaking surrounding text
        MiniMessage fallbackMm = MiniMessage.builder()
                .editTags(tags -> tags.resolver(GlyphTagResolver.create(glyphRegistry, false)))
                .build();
        Component fallback = fallbackMm.deserialize("<gold><icon:croppy:stove>Stove</gold>");
        assertEquals("Stove", PlainTextComponentSerializer.plainText().serialize(fallback));
    }

    private static ItemDefinition simpleItem(String ns, String id) {
        return new ItemDefinition(
                Key.of(ns, id),
                "misc",
                "minecraft:paper",
                0,
                Key.of(ns, id),
                null,
                id,
                List.of(),
                Map.of(),
                null,
                null
        );
    }

    private static boolean containsWhiteGlyph(Component comp, char target) {
        String plain = PlainTextComponentSerializer.plainText().serialize(comp);
        if (GlyphTagResolver.GLYPH_FONT.equals(comp.font())
                && NamedTextColor.WHITE.equals(comp.color())
                && plain.indexOf(target) >= 0) {
            return true;
        }
        for (Component child : comp.children()) {
            if (containsWhiteGlyph(child, target)) {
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
