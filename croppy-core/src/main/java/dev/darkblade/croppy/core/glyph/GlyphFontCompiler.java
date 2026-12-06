package dev.darkblade.croppy.core.glyph;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.glyph.GlyphRegistry;
import dev.darkblade.croppy.api.identifier.Key;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Compiles registered {@link GlyphDefinition}s and binary pixel-shift space advances into strict
 * UTF-8 JSON at {@code assets/croppy/font/glyphs.json}, compatible with Minecraft 1.21.4–1.21.11.
 */
public final class GlyphFontCompiler {

    /**
     * Relative asset path of the generated glyph font definition inside the resource pack.
     */
    public static final String FONT_ASSET_PATH = "assets/croppy/font/glyphs.json";

    /**
     * Maximum absolute pixel shift accepted by {@link #encodeShift(int)}.
     */
    public static final int MAX_SHIFT_PIXELS = 1024;

    private static final int[] SHIFT_POWERS = {128, 64, 32, 16, 8, 4, 2, 1};
    private static final char[] NEGATIVE_SHIFT_CHARS = {
            '\uF707', '\uF706', '\uF705', '\uF704', '\uF703', '\uF702', '\uF701', '\uF700'
    };
    private static final char[] POSITIVE_SHIFT_CHARS = {
            '\uF70F', '\uF70E', '\uF70D', '\uF70C', '\uF70B', '\uF70A', '\uF709', '\uF708'
    };

    private GlyphFontCompiler() {}

    /**
     * Compiles {@code assets/croppy/font/glyphs.json} beneath {@code stagingRoot}.
     * Always writes the {@code space} shift provider even if zero custom bitmap glyphs are registered.
     *
     * @param registry    glyph registry supplying definitions and deterministic PUA codepoints
     * @param stagingRoot temporary staging directory root (will receive {@code assets/croppy/font/glyphs.json})
     * @return number of bitmap glyph providers written
     * @throws IOException if writing fails
     */
    public static int compile(GlyphRegistry registry, Path stagingRoot) throws IOException {
        Objects.requireNonNull(registry, "registry cannot be null");
        Objects.requireNonNull(stagingRoot, "stagingRoot cannot be null");

        Path fontFile = stagingRoot.resolve(FONT_ASSET_PATH);
        Files.createDirectories(fontFile.getParent());

        Map<Key, Character> assigned = registry.getAssignedCodepoints();
        String json = buildFontJson(registry, assigned);
        Files.writeString(fontFile, json, StandardCharsets.UTF_8);
        return assigned.size();
    }

    /**
     * Builds the strict JSON string for {@code assets/croppy/font/glyphs.json}.
     */
    public static String buildFontJson(GlyphRegistry registry, Map<Key, Character> assignedCodepoints) {
        Objects.requireNonNull(registry, "registry cannot be null");
        Objects.requireNonNull(assignedCodepoints, "assignedCodepoints cannot be null");

        StringBuilder sb = new StringBuilder(1024);
        sb.append("{\n");
        sb.append("  \"providers\": [\n");

        // 1. Binary power-of-two horizontal shift space provider (U+F700..U+F70F)
        sb.append("    {\n");
        sb.append("      \"type\": \"space\",\n");
        sb.append("      \"advances\": {\n");
        for (int i = SHIFT_POWERS.length - 1; i >= 0; i--) {
            sb.append("        \"").append(escapeUnicodeChar(NEGATIVE_SHIFT_CHARS[i]))
                    .append("\": -").append(SHIFT_POWERS[i]).append(",\n");
        }
        for (int i = SHIFT_POWERS.length - 1; i >= 0; i--) {
            sb.append("        \"").append(escapeUnicodeChar(POSITIVE_SHIFT_CHARS[i]))
                    .append("\": ").append(SHIFT_POWERS[i]);
            if (i > 0) {
                sb.append(',');
            }
            sb.append('\n');
        }
        sb.append("      }\n");
        sb.append("    }");

        // 2. Deterministic bitmap providers for all registered glyphs
        for (Map.Entry<Key, Character> entry : assignedCodepoints.entrySet()) {
            GlyphDefinition def = registry.get(entry.getKey()).orElse(null);
            if (def == null) {
                continue;
            }
            sb.append(",\n");
            sb.append("    {\n");
            sb.append("      \"type\": \"bitmap\",\n");
            sb.append("      \"file\": \"").append(escapeJsonString(def.fontFileReference())).append("\",\n");
            sb.append("      \"ascent\": ").append(def.ascent()).append(",\n");
            sb.append("      \"height\": ").append(def.height()).append(",\n");
            sb.append("      \"chars\": [\"").append(escapeUnicodeChar(entry.getValue())).append("\"]\n");
            sb.append("    }");
        }

        sb.append("\n  ]\n");
        sb.append("}\n");
        return sb.toString();
    }

    /**
     * Encodes an integer horizontal pixel offset (clamped to {@code [-1024, 1024]}) into the
     * minimal sequence of {@code U+F700–U+F70F} characters declared by the {@code croppy:glyphs}
     * {@code space} provider.
     *
     * @param pixels pixel offset (negative shifts left, positive shifts right, 0 returns empty string)
     * @return encoded shift string for font {@code croppy:glyphs}
     */
    public static String encodeShift(int pixels) {
        if (pixels == 0) {
            return "";
        }
        int clamped = Math.max(-MAX_SHIFT_PIXELS, Math.min(MAX_SHIFT_PIXELS, pixels));
        boolean negative = clamped < 0;
        int remaining = Math.abs(clamped);
        char[] palette = negative ? NEGATIVE_SHIFT_CHARS : POSITIVE_SHIFT_CHARS;

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < SHIFT_POWERS.length && remaining > 0; i++) {
            int step = SHIFT_POWERS[i];
            while (remaining >= step) {
                sb.append(palette[i]);
                remaining -= step;
            }
        }
        return sb.toString();
    }

    private static String escapeUnicodeChar(char ch) {
        return String.format(Locale.ROOT, "\\u%04X", (int) ch);
    }

    private static String escapeJsonString(String value) {
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format(Locale.ROOT, "\\u%04X", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
