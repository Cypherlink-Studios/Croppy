package dev.darkblade.croppy.platform.paper.effect;

import dev.darkblade.croppy.api.effect.ActiveStatusEffect;
import dev.darkblade.croppy.api.effect.CustomStatusEffect;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.core.effect.DefaultPlayerEffectService;
import dev.darkblade.croppy.core.effect.DefaultStatusEffectRegistry;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PaperEffectTickerTest {

    @Test
    void testFormatEntryResolvesLocaleOverrideAndSpiFallback() {
        DefaultStatusEffectRegistry registry = new DefaultStatusEffectRegistry();
        Key sobremesaKey = Key.of("croppy_cuisine", "sobremesa");
        Key customKey = Key.of("croppy_brewery", "tipsy_focus");

        registry.register(new CustomStatusEffect() {
            @Override
            public Key getKey() {
                return sobremesaKey;
            }

            @Override
            public String getDisplayName() {
                return "Sobremesa";
            }
        });
        registry.register(new CustomStatusEffect() {
            @Override
            public Key getKey() {
                return customKey;
            }

            @Override
            public String getDisplayName(LocaleRef locale) {
                return "es".equals(locale.language()) ? "Enfoque" : "Focus";
            }
        });

        DefaultMessageCatalog catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        catalog.setNamespaceCatalogs("croppy_cuisine", Map.of(
                LocaleRef.ES_ES, Map.of("content.effect.sobremesa.name", "Sobremesa Criolla")
        ));
        PaperMessageService msgService = new PaperMessageService(catalog, NoOpCroppyLogger.INSTANCE);

        DefaultPlayerEffectService effectService = new DefaultPlayerEffectService(registry, NoOpCroppyLogger.INSTANCE);
        PaperEffectTicker ticker = new PaperEffectTicker(
                (org.bukkit.plugin.Plugin) java.lang.reflect.Proxy.newProxyInstance(
                        org.bukkit.plugin.Plugin.class.getClassLoader(),
                        new Class<?>[]{org.bukkit.plugin.Plugin.class},
                        (p, m, a) -> null),
                effectService,
                registry,
                20L,
                true,
                NoOpCroppyLogger.INSTANCE
        );
        ticker.setMessageService(msgService);

        long now = System.currentTimeMillis();
        ActiveStatusEffect eff1 = new ActiveStatusEffect(sobremesaKey, 0, 0.0, 100L, 100L, now, now, Map.of());
        ActiveStatusEffect eff2 = new ActiveStatusEffect(customKey, 0, 0.0, 100L, 100L, now, now, Map.of());

        assertTrue(ticker.formatEntry(LocaleRef.ES_ES, eff1).contains("Sobremesa Criolla"));
        assertTrue(ticker.formatEntry(LocaleRef.ES_ES, eff2).contains("Enfoque"));
        assertTrue(ticker.formatEntry(LocaleRef.EN_US, eff2).contains("Focus"));
    }
}
