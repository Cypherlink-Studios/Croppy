package dev.darkblade.croppy.platform.paper.i18n;

import dev.darkblade.croppy.api.i18n.AddonTranslations;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.i18n.MessageKey;
import dev.darkblade.croppy.api.i18n.MessageRecipient;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Paper adapter implementation of {@link AddonTranslations} scoped strictly to a single addon namespace.
 */
public class PaperAddonTranslations implements AddonTranslations {

    private final String namespace;
    private final DefaultMessageCatalog catalog;
    private final Function<MessageRecipient, LocaleRef> localeResolver;
    private final Runnable reloadAction;

    public PaperAddonTranslations(String namespace,
                                  DefaultMessageCatalog catalog,
                                  Runnable reloadAction) {
        this(namespace, catalog, recipient -> defaultResolveLocale(recipient, catalog), reloadAction);
    }

    public PaperAddonTranslations(String namespace,
                                  DefaultMessageCatalog catalog,
                                  Function<MessageRecipient, LocaleRef> localeResolver,
                                  Runnable reloadAction) {
        if (namespace == null || namespace.isBlank()) {
            throw new IllegalArgumentException("namespace cannot be null or blank");
        }
        this.namespace = namespace.trim().toLowerCase(Locale.ROOT);
        this.catalog = Objects.requireNonNull(catalog, "catalog cannot be null");
        this.localeResolver = Objects.requireNonNull(localeResolver, "localeResolver cannot be null");
        this.reloadAction = reloadAction != null ? reloadAction : () -> {};
    }

    @Override
    public String getNamespace() {
        return namespace;
    }

    @Override
    public Optional<String> getTemplate(LocaleRef locale, MessageKey key) {
        Objects.requireNonNull(key, "key cannot be null");
        if (!namespace.equals(key.namespace())) {
            return Optional.empty();
        }
        return catalog.getTemplate(locale, key);
    }

    @Override
    public boolean hasTranslation(LocaleRef locale, MessageKey key) {
        return getTemplate(locale, key).isPresent();
    }

    @Override
    public Set<LocaleRef> getSupportedLocales() {
        return catalog.getSupportedLocales(namespace);
    }

    @Override
    public LocaleRef getDefaultLocale() {
        return catalog.getDefaultLocale();
    }

    @Override
    public LocaleRef resolveLocale(MessageRecipient recipient) {
        if (recipient == null) {
            return catalog.getDefaultLocale();
        }
        LocaleRef resolved = localeResolver.apply(recipient);
        return resolved != null ? resolved : catalog.getDefaultLocale();
    }

    @Override
    public void reload() {
        reloadAction.run();
    }

    private static LocaleRef defaultResolveLocale(MessageRecipient recipient, DefaultMessageCatalog catalog) {
        if (recipient instanceof MessageRecipient.PlayerRecipient(var playerId)) {
            try {
                if (Bukkit.getServer() != null) {
                    Player player = Bukkit.getPlayer(playerId);
                    if (player != null) {
                        return LocaleRef.from(player.locale());
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return catalog.getDefaultLocale();
    }
}
