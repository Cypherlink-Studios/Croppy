package dev.darkblade.croppy.platform.paper.i18n;

import dev.darkblade.croppy.api.i18n.MessageKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.Objects;

/**
 * Compiles MiniMessage templates into Minecraft resource-pack-compatible plain text
 * and style-preserving {@link Component#translatable(String, String)} components.
 * <p>
 * Per-character tags such as {@code <gradient>} or {@code <rainbow>} degrade safely by
 * extracting the leading character style onto the translatable component so native
 * client-side localization works without breaking item stacking.
 */
public final class MiniMessageTranslatableCompiler {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private MiniMessageTranslatableCompiler() {
    }

    /**
     * Converts a {@link MessageKey} into a Minecraft resource pack lang JSON key
     * (e.g. {@code "croppy_cuisine.content.item.parrilla.name"}).
     */
    public static String toResourcePackKey(MessageKey key) {
        Objects.requireNonNull(key, "key cannot be null");
        return key.namespace() + "." + key.key();
    }

    /**
     * Strips MiniMessage formatting tags into plain text suitable for Minecraft {@code lang/*.json}.
     */
    public static String toPlainText(String miniMessageTemplate) {
        if (miniMessageTemplate == null || miniMessageTemplate.isEmpty()) {
            return "";
        }
        Component parsed = MINI_MESSAGE.deserialize(miniMessageTemplate);
        return PLAIN.serialize(parsed);
    }

    /**
     * Builds a {@link Component#translatable(String, String)} carrying the leading Adventure
     * {@link Style} extracted from {@code serverDefaultTemplate} and a safe plain-text fallback.
     */
    public static Component buildTranslatable(String rpKey, String serverDefaultTemplate) {
        Objects.requireNonNull(rpKey, "rpKey cannot be null");
        String safeTemplate = serverDefaultTemplate != null ? serverDefaultTemplate : "";
        Component parsed = MINI_MESSAGE.deserialize(safeTemplate);
        String plainFallback = PLAIN.serialize(parsed);
        Style leadingStyle = extractLeadingStyle(parsed);

        return Component.translatable(rpKey, plainFallback)
                .style(leadingStyle)
                .decoration(TextDecoration.ITALIC, false);
    }

    /**
     * Walks down the first styled leaf/node of an Adventure {@link Component} tree to extract
     * the dominant color and decorations (including the leading color of {@code <gradient>}).
     */
    static Style extractLeadingStyle(Component component) {
        if (component == null) {
            return Style.empty();
        }
        Style current = component.style();
        if (current.color() != null) {
            return current;
        }
        for (Component child : component.children()) {
            if (child instanceof TextComponent tc && tc.content().isEmpty() && child.children().isEmpty()) {
                continue;
            }
            Style childStyle = extractLeadingStyle(child);
            if (childStyle.color() != null || !childStyle.decorations().isEmpty()) {
                return current.merge(childStyle, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
            }
        }
        return current;
    }
}
