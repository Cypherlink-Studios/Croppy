package dev.darkblade.croppy.platform.paper.station.listener;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RuleSendMessageLocalizationTest {

    @Test
    void testSendMessageRuleResolvesI18nAndPreservesLiteralFallback() {
        DefaultMessageCatalog catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        catalog.setCatalogs(Map.of(
                LocaleRef.EN_US, Map.of("rule.thermal_burn.message", "<red>Too hot!</red>"),
                LocaleRef.ES_ES, Map.of("rule.thermal_burn.message", "<red>¡Demasiado caliente!</red>")
        ));
        PaperMessageService msgService = new PaperMessageService(catalog, NoOpCroppyLogger.INSTANCE);
        MiniMessage mm = MiniMessage.miniMessage();

        UUID playerId = UUID.randomUUID();
        Player spanishPlayer = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "locale" -> Locale.forLanguageTag("es-ES");
                    case "getUniqueId" -> playerId;
                    default -> null;
                }
        );

        Component i18nComp = StationInteractListener.resolveRuleMessageComponent(
                msgService, mm, spanishPlayer, "croppy", "<i18n:rule.thermal_burn.message>");
        Component literalComp = StationInteractListener.resolveRuleMessageComponent(
                msgService, mm, spanishPlayer, "croppy", "<gray>Plain literal</gray>");

        assertEquals("¡Demasiado caliente!", PlainTextComponentSerializer.plainText().serialize(i18nComp));
        assertEquals("Plain literal", PlainTextComponentSerializer.plainText().serialize(literalComp));
    }
}
