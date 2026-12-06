package dev.darkblade.croppy.platform.paper.i18n;

import dev.darkblade.croppy.api.i18n.AddonMessenger;
import dev.darkblade.croppy.api.i18n.AddonTranslations;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.i18n.MessageKey;
import dev.darkblade.croppy.api.i18n.MessageRecipient;
import dev.darkblade.croppy.api.i18n.PrefixMode;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Paper adapter implementation of {@link AddonMessenger} delivering MiniMessage chat, action bar,
 * and title messages scoped to an addon namespace with non-stacking prefix policy resolution.
 */
public class PaperAddonMessenger implements AddonMessenger {

    private static final MessageKey CORE_PREFIX_KEY = MessageKey.of(MessageKey.DEFAULT_NAMESPACE, "general.prefix");
    private static final Pattern VALID_TAG_NAME = Pattern.compile("^[a-z_][a-z0-9_-]*$");

    private final String namespace;
    private final MessageKey addonPrefixKey;
    private final PaperMessageService messageService;
    private final AddonTranslations translations;
    private final Function<MessageRecipient, Audience> audienceResolver;

    public PaperAddonMessenger(String namespace,
                               PaperMessageService messageService,
                               AddonTranslations translations) {
        this(namespace, messageService, translations, PaperAddonMessenger::defaultResolveAudience);
    }

    public PaperAddonMessenger(String namespace,
                               PaperMessageService messageService,
                               AddonTranslations translations,
                               Function<MessageRecipient, Audience> audienceResolver) {
        if (namespace == null || namespace.isBlank()) {
            throw new IllegalArgumentException("namespace cannot be null or blank");
        }
        this.namespace = namespace.trim().toLowerCase(Locale.ROOT);
        this.addonPrefixKey = MessageKey.of(this.namespace, "general.prefix");
        this.messageService = Objects.requireNonNull(messageService, "messageService cannot be null");
        this.translations = Objects.requireNonNull(translations, "translations cannot be null");
        this.audienceResolver = Objects.requireNonNull(audienceResolver, "audienceResolver cannot be null");
    }

    @Override
    public void sendPrefixed(MessageRecipient recipient, PrefixMode prefixMode, String localKey, Object... args) {
        if (recipient == null || localKey == null || localKey.isBlank()) {
            return;
        }
        Audience audience = audienceResolver.apply(recipient);
        if (audience == null) {
            return;
        }
        LocaleRef locale = translations.resolveLocale(recipient);
        MessageKey key = translations.toScopedKey(localKey);
        UUID playerId = (recipient instanceof MessageRecipient.PlayerRecipient pr) ? pr.playerId() : null;
        Component body = messageService.renderWithReplacements(
                playerId, locale, key, buildRawReplacements(args), buildTagResolvers(args));

        PrefixMode mode = prefixMode != null ? prefixMode : PrefixMode.ADDON_OR_CORE;
        Optional<Component> prefix = resolvePrefix(locale, mode);
        if (prefix.isPresent()) {
            audience.sendMessage(prefix.get().append(body));
        } else {
            audience.sendMessage(body);
        }
    }

    @Override
    public void sendMessage(MessageRecipient recipient, String localKey, Object... args) {
        sendPrefixed(recipient, PrefixMode.NONE, localKey, args);
    }

    @Override
    public void sendActionBar(UUID playerId, String localKey, Object... args) {
        if (playerId == null || localKey == null || localKey.isBlank()) {
            return;
        }
        MessageRecipient recipient = MessageRecipient.player(playerId);
        Audience audience = audienceResolver.apply(recipient);
        if (audience == null) {
            return;
        }
        LocaleRef locale = translations.resolveLocale(recipient);
        MessageKey key = translations.toScopedKey(localKey);
        Component body = messageService.renderWithReplacements(
                playerId, locale, key, buildRawReplacements(args), buildTagResolvers(args));
        audience.sendActionBar(body);
    }

    @Override
    public void sendTitle(UUID playerId, String titleKey, String subtitleKey,
                          int fadeInTicks, int stayTicks, int fadeOutTicks, Object... args) {
        if (playerId == null) {
            return;
        }
        MessageRecipient recipient = MessageRecipient.player(playerId);
        Audience audience = audienceResolver.apply(recipient);
        if (audience == null) {
            return;
        }
        LocaleRef locale = translations.resolveLocale(recipient);
        var rawArgs = buildRawReplacements(args);
        var tagArgs = buildTagResolvers(args);

        Component title = (titleKey != null && !titleKey.isBlank())
                ? messageService.renderWithReplacements(playerId, locale, translations.toScopedKey(titleKey), rawArgs, tagArgs)
                : Component.empty();
        Component subtitle = (subtitleKey != null && !subtitleKey.isBlank())
                ? messageService.renderWithReplacements(playerId, locale, translations.toScopedKey(subtitleKey), rawArgs, tagArgs)
                : Component.empty();

        Title.Times times = Title.Times.times(
                Duration.ofMillis(Math.max(0, fadeInTicks) * 50L),
                Duration.ofMillis(Math.max(0, stayTicks) * 50L),
                Duration.ofMillis(Math.max(0, fadeOutTicks) * 50L)
        );
        audience.showTitle(Title.title(title, subtitle, times));
    }

    private Optional<Component> resolvePrefix(LocaleRef locale, PrefixMode mode) {
        if (mode == PrefixMode.NONE) {
            return Optional.empty();
        }
        if (mode == PrefixMode.ADDON_OR_CORE) {
            Optional<String> addonPrefix = messageService.getCatalog().getTemplate(locale, addonPrefixKey);
            if (addonPrefix.isPresent() && !addonPrefix.get().isBlank()) {
                return Optional.of(messageService.getMiniMessage().deserialize(addonPrefix.get()));
            }
        }
        Optional<String> corePrefix = messageService.getCatalog().getTemplate(locale, CORE_PREFIX_KEY);
        if (corePrefix.isPresent() && !corePrefix.get().isBlank()) {
            return Optional.of(messageService.getMiniMessage().deserialize(corePrefix.get()));
        }
        return Optional.empty();
    }

    private static Map<String, String> buildRawReplacements(Object... args) {
        if (args == null || args.length == 0) {
            return Map.of();
        }
        Map<String, String> replacements = new HashMap<>();
        if (args.length >= 2 && args.length % 2 == 0) {
            for (int i = 0; i < args.length / 2; i++) {
                if (args[i * 2] instanceof String k && VALID_TAG_NAME.matcher(k).matches()) {
                    Object v = args[i * 2 + 1];
                    if (v != null) {
                        replacements.put("{" + k + "}", String.valueOf(v));
                    }
                }
            }
        }
        for (int i = 0; i < args.length; i++) {
            Object val = args[i];
            if (val != null) {
                replacements.put("{" + i + "}", String.valueOf(val));
            }
        }
        return replacements;
    }

    private static TagResolver[] buildTagResolvers(Object... args) {
        if (args == null || args.length < 2 || args.length % 2 != 0) {
            return new TagResolver[0];
        }
        List<TagResolver> resolvers = new ArrayList<>();
        for (int i = 0; i < args.length / 2; i++) {
            if (args[i * 2] instanceof String k && VALID_TAG_NAME.matcher(k).matches()) {
                resolvers.add(PaperMessageService.arg(k, args[i * 2 + 1]));
            }
        }
        return resolvers.toArray(TagResolver[]::new);
    }

    private static Audience defaultResolveAudience(MessageRecipient recipient) {
        try {
            if (Bukkit.getServer() == null) {
                return null;
            }
            if (recipient instanceof MessageRecipient.PlayerRecipient(UUID playerId)) {
                return Bukkit.getPlayer(playerId);
            }
            if (recipient instanceof MessageRecipient.ConsoleRecipient) {
                return Bukkit.getConsoleSender();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
