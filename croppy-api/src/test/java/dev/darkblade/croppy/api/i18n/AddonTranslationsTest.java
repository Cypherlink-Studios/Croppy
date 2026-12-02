package dev.darkblade.croppy.api.i18n;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AddonTranslationsTest {

    @Test
    void formatSupportsSingleAndMultiplePositionalPlaceholdersAsWellAsNamedPairs() {
        Map<String, String> templates = Map.of(
                "lore.volume", "<gray>Volume: <aqua>{0} mL</aqua></gray>",
                "provenance.meta_line", "<gray>ID:</gray> {0} <gray>|</gray> {1}/{2} mL (<3>)",
                "command.named", "Batch <name> count={amount}"
        );

        AddonTranslations translations = new AddonTranslations() {
            @Override public String getNamespace() { return "brewery"; }
            @Override public LocaleRef resolveLocale(MessageRecipient recipient) { return LocaleRef.EN_US; }
            @Override public void reload() {}
            @Override public Optional<String> getTemplate(LocaleRef locale, MessageKey key) {
                return Optional.ofNullable(templates.get(key.key()));
            }
            @Override public boolean hasTranslation(LocaleRef locale, MessageKey key) {
                return templates.containsKey(key.key());
            }
            @Override public Set<LocaleRef> getSupportedLocales() { return Set.of(LocaleRef.EN_US); }
            @Override public LocaleRef getDefaultLocale() { return LocaleRef.EN_US; }
        };

        assertEquals("<gray>Volume: <aqua>250 mL</aqua></gray>",
                translations.format(LocaleRef.EN_US, "lore.volume", 250));
        assertEquals("<gray>ID:</gray> abcd1234 <gray>|</gray> 100/250 mL (AGING)",
                translations.format(LocaleRef.EN_US, "provenance.meta_line", "abcd1234", 100, 250, "AGING"));
        assertEquals("Batch Apple Cider count=3",
                translations.format(LocaleRef.EN_US, "command.named", "name", "Apple Cider", "amount", 3));
    }
}
