package dev.darkblade.croppy.platform.paper.i18n;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.i18n.MessageRecipient;
import dev.darkblade.croppy.api.i18n.PrefixMode;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PaperAddonMessengerTest {

    private DefaultMessageCatalog catalog;
    private PaperMessageService messageService;
    private List<String> chatMessages;
    private List<String> actionBars;
    private List<String> titles;

    @BeforeEach
    void setUp() {
        catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        catalog.setCatalogs(Map.of(
                LocaleRef.EN_US, Map.of("general.prefix", "[Croppy] ")
        ));
        catalog.setNamespaceCatalogs("croppy_brewery", Map.of(
                LocaleRef.EN_US, Map.of(
                        "general.prefix", "[Brewery] ",
                        "command.inspected", "Batch <name> ready!"
                ),
                LocaleRef.ES_ES, Map.of(
                        "general.prefix", "[Cervecería] ",
                        "command.inspected", "¡Lote <name> listo!"
                )
        ));
        catalog.setNamespaceCatalogs("croppy_coffee", Map.of(
                LocaleRef.EN_US, Map.of(
                        "actionbar.grind", "Grinding <beans>..."
                )
        ));
        catalog.setNamespaceCatalogs("croppy_cuisine", Map.of(
                LocaleRef.ES_ES, Map.of(
                        "actionbar.decorate.ate_portion", "<gold>¡Disfrutaste una porción! ({0}/4 restantes)</gold>",
                        "actionbar.parrilla.harvested_cut", "<green>¡Corte {0} retirado en ranura #{1}!</green>"
                )
        ));
        messageService = new PaperMessageService(catalog, NoOpCroppyLogger.INSTANCE);
        chatMessages = new ArrayList<>();
        actionBars = new ArrayList<>();
        titles = new ArrayList<>();
    }

    private Audience spyAudience() {
        PlainTextComponentSerializer plain = PlainTextComponentSerializer.plainText();
        return new Audience() {
            @Override
            public void sendMessage(Component message) {
                chatMessages.add(plain.serialize(message));
            }

            @Override
            public void sendActionBar(Component message) {
                actionBars.add(plain.serialize(message));
            }

            @Override
            public void showTitle(Title title) {
                titles.add(plain.serialize(title.title()) + "|" + plain.serialize(title.subtitle()));
            }
        };
    }

    @Test
    void testAddonPrefixPolicyPreventsStackedPrefixes() {
        UUID playerId = UUID.randomUUID();
        PaperAddonTranslations translations = new PaperAddonTranslations(
                "croppy_brewery", catalog, r -> LocaleRef.ES_ES, () -> {});
        PaperAddonMessenger messenger = new PaperAddonMessenger(
                "croppy_brewery", messageService, translations, r -> spyAudience());

        messenger.sendPrefixed(MessageRecipient.player(playerId), "command.inspected", "name", "<red>IPA");
        assertEquals(1, chatMessages.size());
        // Uses addon's own prefix, NOT [Croppy] [Cervecería], and sanitizes <red> injection
        assertEquals("[Cervecería] ¡Lote <red>IPA listo!", chatMessages.get(0));

        // Explicit CORE mode forces Croppy's prefix
        messenger.sendPrefixed(MessageRecipient.console(), PrefixMode.CORE, "command.inspected", "name", "Stout");
        assertEquals("[Croppy] ¡Lote Stout listo!", chatMessages.get(1));

        // Explicit NONE mode omits prefix
        messenger.sendMessage(MessageRecipient.console(), "command.inspected", "name", "Ale");
        assertEquals("¡Lote Ale listo!", chatMessages.get(2));
    }

    @Test
    void testAddonWithoutOwnPrefixFallsBackToCorePrefixAndActionBarTitle() {
        UUID playerId = UUID.randomUUID();
        PaperAddonTranslations translations = new PaperAddonTranslations(
                "croppy_coffee", catalog, r -> LocaleRef.EN_US, () -> {});
        PaperAddonMessenger messenger = new PaperAddonMessenger(
                "croppy_coffee", messageService, translations, r -> spyAudience());

        messenger.sendPrefixed(MessageRecipient.player(playerId), "actionbar.grind", "beans", "Arabica");
        assertEquals("[Croppy] Grinding Arabica...", chatMessages.get(0));

        messenger.sendActionBar(playerId, "actionbar.grind", "beans", "Robusta");
        assertEquals("Grinding Robusta...", actionBars.get(0));

        messenger.sendTitle(playerId, "actionbar.grind", null, 5, 20, 5, "beans", "Geisha");
        assertEquals("Grinding Geisha...|", titles.get(0));
    }

    @Test
    void testPositionalPlaceholdersResolveInActionBar() {
        UUID playerId = UUID.randomUUID();
        PaperAddonTranslations translations = new PaperAddonTranslations(
                "croppy_cuisine", catalog, r -> LocaleRef.ES_ES, () -> {});
        PaperAddonMessenger messenger = new PaperAddonMessenger(
                "croppy_cuisine", messageService, translations, r -> spyAudience());

        messenger.sendActionBar(playerId, "actionbar.decorate.ate_portion", 3);
        messenger.sendActionBar(playerId, "actionbar.parrilla.harvested_cut", "A PUNTO", 2);

        assertEquals(List.of(
                "¡Disfrutaste una porción! (3/4 restantes)",
                "¡Corte A PUNTO retirado en ranura #2!"
        ), actionBars);
    }
}
