package dev.darkblade.croppy.platform.paper.menu;

import dev.darkblade.croppy.api.guide.GuideDefinition;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Renders declarative {@link GuideDefinition} chapters into native Adventure {@link Book}
 * instances opened via {@link Player#openBook(Book)}, resolving per-player {@code <i18n:...>}
 * references, {@code <glyph:...>} / {@code <shift:N>} tags, and interactive clickable links.
 */
public class GuideBookRenderer {

    private final PaperMessageService messageService;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    public GuideBookRenderer(PaperMessageService messageService) {
        this.messageService = messageService;
    }

    /**
     * Builds and opens a native Written Book UI for the given player without modifying their inventory.
     */
    public void openBook(Player player, GuideDefinition guide) {
        Objects.requireNonNull(player, "player cannot be null");
        Objects.requireNonNull(guide, "guide cannot be null");
        Book book = buildBook(player, guide);
        player.closeInventory();
        player.openBook(book);
    }

    /**
     * Builds an Adventure {@link Book} for the specified online player.
     */
    public Book buildBook(Player player, GuideDefinition guide) {
        Objects.requireNonNull(guide, "guide cannot be null");
        UUID playerId = (player != null) ? player.getUniqueId() : null;
        LocaleRef locale = (messageService != null)
                ? messageService.resolveLocale(player)
                : LocaleRef.EN_US;
        return buildBook(playerId, locale, guide);
    }

    /**
     * Builds an Adventure {@link Book} for an explicit player UUID and target {@link LocaleRef}
     * (supporting headless unit testing).
     */
    public Book buildBook(UUID playerId, LocaleRef locale, GuideDefinition guide) {
        Objects.requireNonNull(guide, "guide cannot be null");
        String namespace = guide.key().namespace();
        LocaleRef resolvedLocale = (locale != null) ? locale : LocaleRef.EN_US;

        Component titleComp = renderText(playerId, resolvedLocale, namespace, guide.title());
        Component authorComp = renderText(playerId, resolvedLocale, namespace, guide.author());

        List<Component> pageComponents = new ArrayList<>(guide.pages().size());
        for (String rawPage : guide.pages()) {
            pageComponents.add(renderText(playerId, resolvedLocale, namespace, rawPage));
        }

        return Book.book(titleComp, authorComp, pageComponents);
    }

    private Component renderText(UUID playerId, LocaleRef locale, String namespace, String raw) {
        if (raw == null || raw.isEmpty()) {
            return Component.empty();
        }
        if (messageService == null) {
            return miniMessage.deserialize(raw);
        }
        String localized = messageService.resolveInline(locale, namespace, raw);
        return messageService.deserializeForPlayer(playerId, namespace, localized);
    }
}
