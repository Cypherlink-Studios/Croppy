package dev.darkblade.croppy.platform.paper.glyph;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.glyph.GlyphRegistry;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.core.glyph.GlyphFontCompiler;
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
