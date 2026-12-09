package dev.darkblade.croppy.platform.paper.glyph;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.glyph.GlyphRegistry;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.core.glyph.GlyphFontCompiler;
import dev.darkblade.croppy.platform.paper.resourcepack.CraftingPreviewGlyphGenerator;
import dev.darkblade.croppy.platform.paper.resourcepack.ItemIconGlyphGenerator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.ArgumentQueue;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * MiniMessage {@link TagResolver} translating declarative {@code <glyph:ns:id>}, {@code <glyph:id>},
 * and {@code <shift:N>} tags into isolated Adventure {@link Component}s backed by the
 * {@code croppy:glyphs} companion resource pack font, with safe text fallback degradation.
 */
public final class GlyphTagResolver {

    /**
     * Adventure font key corresponding to {@code assets/croppy/font/glyphs.json}.
     */
    public static final net.kyori.adventure.key.Key GLYPH_FONT =
            net.kyori.adventure.key.Key.key(Key.DEFAULT_NAMESPACE, "glyphs");

    /**
     * Number of trailing newline characters appended beneath an active 54px crafting preview glyph
     * so Minecraft hover tooltip frames expand cleanly without clipping the bottom row of the 3x3 grid.
     */
    public static final int CRAFT_PREVIEW_PADDING_LINES = 5;

    private static final MiniMessage PLAIN_FALLBACK_PARSER = MiniMessage.miniMessage();

    private GlyphTagResolver() {}

    /**
     * Creates a {@link TagResolver} using the default {@code croppy} namespace and plain fallback parser.
     *
     * @param registry  glyph registry supplying definitions and deterministic PUA codepoints
     * @param useGlyphs true to emit font {@code croppy:glyphs} characters, false to emit fallbacks
     * @return composite tag resolver for {@code glyph} and {@code shift} tags
     */
    public static TagResolver create(GlyphRegistry registry, boolean useGlyphs) {
        return create(registry, useGlyphs, Key.DEFAULT_NAMESPACE, PLAIN_FALLBACK_PARSER);
    }

    /**
     * Creates a {@link TagResolver} resolving {@code <glyph:...>} and {@code <shift:N>} tags.
     *
     * <p>Active bitmap glyphs are emitted as self-closing components with {@code font(croppy:glyphs)}
     * and {@code color(NamedTextColor.WHITE)} so dark GUIs do not tint PNG bitmaps, parchment Written
     * Books do not render them as black silhouettes, and styling never leaks to subsequent text.
     *
     * @param registry         glyph registry (may be null; if null, {@code <glyph:...>} yields empty while {@code <shift:N>} still operates)
     * @param useGlyphs        true to emit font glyphs/shifts, false to emit fallbacks / empty shifts
     * @param defaultNamespace namespace applied when {@code <glyph:id>} omits an explicit namespace
     * @param fallbackParser   MiniMessage instance (without {@link GlyphTagResolver}) used to render fallback text
     * @return composite tag resolver
     */
    public static TagResolver create(
            GlyphRegistry registry,
            boolean useGlyphs,
            String defaultNamespace,
            MiniMessage fallbackParser
    ) {
        String resolvedNs = (defaultNamespace == null || defaultNamespace.isBlank())
                ? Key.DEFAULT_NAMESPACE
                : defaultNamespace.trim().toLowerCase(Locale.ROOT);
        MiniMessage safeFallbackParser = Objects.requireNonNullElse(fallbackParser, PLAIN_FALLBACK_PARSER);

        return TagResolver.builder()
                .tag("glyph", (args, ctx) -> resolveGlyphTag(args, registry, useGlyphs, resolvedNs, safeFallbackParser))
                .tag("craft_preview", (args, ctx) -> resolveCraftPreviewTag(args, registry, useGlyphs, resolvedNs, safeFallbackParser))
                .tag("icon", (args, ctx) -> resolveIconTag(args, registry, useGlyphs, resolvedNs))
                .tag("shift", (args, ctx) -> resolveShiftTag(args, useGlyphs))
                .build();
    }

    private static Tag resolveGlyphTag(
            ArgumentQueue args,
            GlyphRegistry registry,
            boolean useGlyphs,
            String defaultNamespace,
            MiniMessage fallbackParser
    ) {
        if (registry == null || !args.hasNext()) {
            return Tag.selfClosingInserting(Component.empty());
        }

        String first = args.pop().value().trim();
        if (first.isEmpty()) {
            return Tag.selfClosingInserting(Component.empty());
        }

        String namespace;
        String value;
        if (args.hasNext()) {
            namespace = first;
            value = args.pop().value().trim();
        } else {
            namespace = defaultNamespace;
            value = first;
        }

        Key key;
        try {
            key = Key.of(namespace, value);
        } catch (IllegalArgumentException ignored) {
            return Tag.selfClosingInserting(Component.empty());
        }

        Optional<GlyphDefinition> defOpt = registry.get(key);
        if (defOpt.isEmpty()) {
            return Tag.selfClosingInserting(Component.empty());
        }

        if (useGlyphs) {
            Optional<Character> codepoint = registry.getCodepoint(key);
            if (codepoint.isPresent()) {
                Component glyphComponent = Component.text(String.valueOf(codepoint.get()))
                        .font(GLYPH_FONT)
                        .color(NamedTextColor.WHITE);
                return Tag.selfClosingInserting(glyphComponent);
            }
        }

        String fallback = defOpt.get().fallback();
        if (fallback == null || fallback.isEmpty()) {
            return Tag.selfClosingInserting(Component.empty());
        }
        return Tag.selfClosingInserting(fallbackParser.deserialize(fallback));
    }

    private static Tag resolveCraftPreviewTag(
            ArgumentQueue args,
            GlyphRegistry registry,
            boolean useGlyphs,
            String defaultNamespace,
            MiniMessage fallbackParser
    ) {
        if (registry == null || !args.hasNext()) {
            return Tag.selfClosingInserting(Component.empty());
        }

        String first = args.pop().value().trim();
        String namespace;
        String recipeValue;
        if (args.hasNext()) {
            namespace = first;
            recipeValue = args.pop().value().trim();
        } else {
            namespace = defaultNamespace;
            recipeValue = first;
        }

        Key recipeKey;
        try {
            recipeKey = Key.of(namespace, recipeValue);
        } catch (IllegalArgumentException ignored) {
            return Tag.selfClosingInserting(Component.empty());
        }

        Key previewKey = CraftingPreviewGlyphGenerator.previewGlyphKey(recipeKey);
        Optional<GlyphDefinition> defOpt = registry.get(previewKey);
        if (defOpt.isEmpty()) {
            return Tag.selfClosingInserting(Component.empty());
        }

        if (useGlyphs) {
            Optional<Character> codepoint = registry.getCodepoint(previewKey);
            if (codepoint.isPresent()) {
                Component glyphComponent = Component.text(String.valueOf(codepoint.get()))
                        .font(GLYPH_FONT)
                        .color(NamedTextColor.WHITE);
                Component padded = Component.empty()
                        .append(glyphComponent)
                        .append(Component.text("\n".repeat(CRAFT_PREVIEW_PADDING_LINES)));
                return Tag.selfClosingInserting(padded);
            }
        }

        String fallback = defOpt.get().fallback();
        if (fallback == null || fallback.isEmpty()) {
            return Tag.selfClosingInserting(Component.empty());
        }
        return Tag.selfClosingInserting(fallbackParser.deserialize(fallback));
    }

    private static Tag resolveIconTag(
            ArgumentQueue args,
            GlyphRegistry registry,
            boolean useGlyphs,
            String defaultNamespace
    ) {
        if (!useGlyphs || registry == null || !args.hasNext()) {
            return Tag.selfClosingInserting(Component.empty());
        }

        String a1 = args.pop().value().trim();
        String namespace;
        String itemValue;
        boolean large = false;

        if (!args.hasNext()) {
            // <icon:stove>
            namespace = defaultNamespace;
            itemValue = a1;
        } else {
            String a2 = args.pop().value().trim();
            if (!args.hasNext()) {
                // <icon:stove:lg> vs <icon:croppy:stove>
                if ("lg".equalsIgnoreCase(a2) || "large".equalsIgnoreCase(a2)) {
                    namespace = defaultNamespace;
                    itemValue = a1;
                    large = true;
                } else if ("inline".equalsIgnoreCase(a2) || "sm".equalsIgnoreCase(a2)) {
                    namespace = defaultNamespace;
                    itemValue = a1;
                } else {
                    namespace = a1;
                    itemValue = a2;
                }
            } else {
                // <icon:croppy:stove:lg>
                String a3 = args.pop().value().trim();
                namespace = a1;
                itemValue = a2;
                large = "lg".equalsIgnoreCase(a3) || "large".equalsIgnoreCase(a3);
            }
        }

        Key itemKey;
        try {
            itemKey = Key.of(namespace, itemValue);
        } catch (IllegalArgumentException ignored) {
            return Tag.selfClosingInserting(Component.empty());
        }

        Key iconGlyphKey = ItemIconGlyphGenerator.iconGlyphKey(itemKey, large);
        Optional<Character> codepoint = registry.getCodepoint(iconGlyphKey);
        if (codepoint.isEmpty()) {
            return Tag.selfClosingInserting(Component.empty());
        }

        Component iconComponent = Component.text(String.valueOf(codepoint.get()))
                .font(GLYPH_FONT)
                .color(NamedTextColor.WHITE);
        return Tag.selfClosingInserting(iconComponent);
    }

    private static Tag resolveShiftTag(ArgumentQueue args, boolean useGlyphs) {
        if (!useGlyphs || !args.hasNext()) {
            return Tag.selfClosingInserting(Component.empty());
        }
        String raw = args.pop().value().trim();
        int pixels;
        try {
            pixels = Integer.parseInt(raw);
        } catch (NumberFormatException ignored) {
            return Tag.selfClosingInserting(Component.empty());
        }

        String encoded = GlyphFontCompiler.encodeShift(pixels);
        if (encoded.isEmpty()) {
            return Tag.selfClosingInserting(Component.empty());
        }
        return Tag.selfClosingInserting(Component.text(encoded).font(GLYPH_FONT));
    }
}
