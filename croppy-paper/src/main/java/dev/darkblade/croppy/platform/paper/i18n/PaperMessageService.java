package dev.darkblade.croppy.platform.paper.i18n;

import dev.darkblade.croppy.api.glyph.GlyphDisplayMode;
import dev.darkblade.croppy.api.glyph.GlyphRegistry;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.i18n.MessageKey;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.JulCroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.process.PhaseDefinition;
import dev.darkblade.croppy.api.recipe.RecipeCategory;
import dev.darkblade.croppy.api.recipe.RecipeCategoryRegistry;
import dev.darkblade.croppy.api.recipe.RecipeDefinition;
import dev.darkblade.croppy.api.resourcepack.ResourcePackService;
import dev.darkblade.croppy.api.species.Species;
import dev.darkblade.croppy.api.station.StationDefinition;
import dev.darkblade.croppy.api.station.StationRegistry;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import dev.darkblade.croppy.core.i18n.I18nReferenceResolver;
import dev.darkblade.croppy.platform.paper.glyph.GlyphTagResolver;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Paper adapter service responsible for resolving localized message templates,
 * sanitizing arguments, and delivering Adventure Components to players and audiences.
 */
public class PaperMessageService {

    private static final MessageKey PREFIX_KEY = MessageKey.of("general.prefix");

    private final DefaultMessageCatalog catalog;
    private final MiniMessage miniMessage;
    private final CroppyLogger logger;
    private volatile GlyphRegistry glyphRegistry;
    private volatile Supplier<ResourcePackService> resourcePackServiceSupplier;
    private volatile Supplier<GlyphDisplayMode> glyphDisplayModeSupplier = () -> GlyphDisplayMode.AUTO;

    public PaperMessageService(DefaultMessageCatalog catalog, Logger logger) {
        this(catalog, logger != null ? new JulCroppyLogger(logger) : null);
    }

    public PaperMessageService(DefaultMessageCatalog catalog, CroppyLogger logger) {
        this.catalog = Objects.requireNonNull(catalog, "catalog cannot be null");
        this.miniMessage = MiniMessage.miniMessage();
        this.logger = logger;
    }

    public DefaultMessageCatalog getCatalog() {
        return catalog;
    }

    public MiniMessage getMiniMessage() {
        return miniMessage;
    }

    /**
     * Configures declarative bitmap glyph and pixel-shift resolution for MiniMessage templates.
     */
    public void configureGlyphs(
            GlyphRegistry glyphRegistry,
            Supplier<ResourcePackService> resourcePackServiceSupplier,
            Supplier<GlyphDisplayMode> glyphDisplayModeSupplier
    ) {
        this.glyphRegistry = glyphRegistry;
        this.resourcePackServiceSupplier = resourcePackServiceSupplier;
        this.glyphDisplayModeSupplier = glyphDisplayModeSupplier != null
                ? glyphDisplayModeSupplier
                : () -> GlyphDisplayMode.AUTO;
    }

    /**
     * Evaluates whether custom bitmap glyphs and shifts should be rendered for the given audience.
     */
    public boolean shouldUseGlyphs(Audience audience) {
        UUID playerId = (audience instanceof Player player) ? player.getUniqueId() : null;
        return shouldUseGlyphs(playerId);
    }

    /**
     * Evaluates whether custom bitmap glyphs and shifts should be rendered for the given player UUID.
     */
    public boolean shouldUseGlyphs(UUID playerId) {
        GlyphDisplayMode mode = glyphDisplayModeSupplier != null ? glyphDisplayModeSupplier.get() : GlyphDisplayMode.AUTO;
        if (mode == null) {
            mode = GlyphDisplayMode.AUTO;
        }
        return switch (mode) {
            case ALWAYS_GLYPH -> true;
            case ALWAYS_FALLBACK -> false;
            case AUTO -> {
                if (playerId == null) {
                    yield false;
                }
                ResourcePackService rpService = resourcePackServiceSupplier != null ? resourcePackServiceSupplier.get() : null;
                yield rpService != null && rpService.hasLoadedPack(playerId);
            }
        };
    }

    /**
     * Builds a {@link TagResolver} for {@code <glyph:...>} and {@code <shift:N>} scoped to the given audience.
     */
    public TagResolver glyphTagResolver(Audience audience, String defaultNamespace) {
        UUID playerId = (audience instanceof Player player) ? player.getUniqueId() : null;
        return glyphTagResolver(playerId, defaultNamespace);
    }

    /**
     * Builds a {@link TagResolver} for {@code <glyph:...>} and {@code <shift:N>} scoped to the given player UUID.
     */
    public TagResolver glyphTagResolver(UUID playerId, String defaultNamespace) {
        return GlyphTagResolver.create(glyphRegistry, shouldUseGlyphs(playerId), defaultNamespace, miniMessage);
    }

    /**
     * Deserializes a MiniMessage string for the specified audience with automatic {@code <glyph:...>}
     * and {@code <shift:N>} tag resolution.
     */
    public Component deserialize(Audience audience, String defaultNamespace, String template, TagResolver... extraResolvers) {
        UUID playerId = (audience instanceof Player player) ? player.getUniqueId() : null;
        return deserializeForPlayer(playerId, defaultNamespace, template, extraResolvers);
    }

    /**
     * Deserializes a MiniMessage string for the specified player UUID with automatic {@code <glyph:...>}
     * and {@code <shift:N>} tag resolution.
     */
    public Component deserializeForPlayer(UUID playerId, String defaultNamespace, String template, TagResolver... extraResolvers) {
        if (template == null || template.isEmpty()) {
            return Component.empty();
        }
        TagResolver glyphResolver = glyphTagResolver(playerId, defaultNamespace);
        if (extraResolvers == null || extraResolvers.length == 0) {
            return miniMessage.deserialize(template, glyphResolver);
        }
        TagResolver.Builder builder = TagResolver.builder().resolver(glyphResolver);
        for (TagResolver resolver : extraResolvers) {
            if (resolver != null) {
                builder.resolver(resolver);
            }
        }
        return miniMessage.deserialize(template, builder.build());
    }

    /**
     * Resolves the LocaleRef appropriate for the given audience.
     */
    public LocaleRef resolveLocale(Audience audience) {
        if (audience instanceof Player player) {
            return LocaleRef.from(player.locale());
        }
        return catalog.getDefaultLocale();
    }

    /**
     * Renders a message key to an Adventure Component for the specified audience.
     */
    public Component render(Audience audience, MessageKey key, TagResolver... resolvers) {
        return renderWithReplacements(audience, key, java.util.Map.of(), resolvers);
    }

    /**
     * Renders a message key to an Adventure Component for the specified audience with raw text replacements.
     */
    public Component renderWithReplacements(Audience audience, MessageKey key, java.util.Map<String, String> rawReplacements, TagResolver... resolvers) {
        LocaleRef locale = resolveLocale(audience);
        UUID playerId = (audience instanceof Player player) ? player.getUniqueId() : null;
        return renderWithReplacements(playerId, locale, key, rawReplacements, resolvers);
    }

    /**
     * Renders a message key to an Adventure Component for an explicit target locale.
     */
    public Component render(LocaleRef targetLocale, MessageKey key, TagResolver... resolvers) {
        return renderWithReplacements((UUID) null, targetLocale, key, java.util.Map.of(), resolvers);
    }

    /**
     * Renders a message key to an Adventure Component for an explicit target locale with raw string replacements.
     */
    public Component renderWithReplacements(LocaleRef targetLocale, MessageKey key, java.util.Map<String, String> rawReplacements, TagResolver... resolvers) {
        return renderWithReplacements((UUID) null, targetLocale, key, rawReplacements, resolvers);
    }

    /**
     * Renders a message key to an Adventure Component for an explicit player UUID and target locale.
     */
    public Component renderWithReplacements(UUID playerId, LocaleRef targetLocale, MessageKey key, java.util.Map<String, String> rawReplacements, TagResolver... resolvers) {
        Objects.requireNonNull(key, "key cannot be null");
        LocaleRef locale = (targetLocale != null) ? targetLocale : catalog.getDefaultLocale();

        Optional<String> templateOpt = catalog.getTemplate(locale, key);
        if (templateOpt.isEmpty()) {
            if (logger != null && catalog.markMissingKeyReported(key.asString())) {
                logger.warn(LogChannel.I18N, "Missing translation key '" + key.asString() + "' for locale [" + locale + "].");
            }
            return miniMessage.deserialize("<red><missing:" + key.asString() + "></red>");
        }

        String template = templateOpt.get();
        if (rawReplacements != null && !rawReplacements.isEmpty()) {
            for (java.util.Map.Entry<String, String> entry : rawReplacements.entrySet()) {
                template = template.replace(entry.getKey(), entry.getValue());
            }
        }

        return deserializeForPlayer(playerId, key.namespace(), template, resolvers);
    }

    /**
     * Sends a localized message without any prefix.
     */
    public void sendMessage(Audience audience, MessageKey key, TagResolver... resolvers) {
        if (audience == null) return;
        audience.sendMessage(render(audience, key, resolvers));
    }

    /**
     * Sends a localized message without any prefix with raw text replacements.
     */
    public void sendMessage(Audience audience, MessageKey key, Map<String, String> rawReplacements, TagResolver... resolvers) {
        if (audience == null) return;
        audience.sendMessage(renderWithReplacements(audience, key, rawReplacements, resolvers));
    }

    /**
     * Sends a localized message prepended with the localized prefix.
     */
    public void sendPrefixedMessage(Audience audience, MessageKey key, TagResolver... resolvers) {
        if (audience == null) return;
        Component message = render(audience, key, resolvers);
        Optional<String> prefixTemplate = catalog.getTemplate(resolveLocale(audience), PREFIX_KEY);
        if (prefixTemplate.isPresent() && !prefixTemplate.get().isBlank()) {
            Component prefix = deserialize(audience, MessageKey.DEFAULT_NAMESPACE, prefixTemplate.get());
            audience.sendMessage(prefix.append(message));
        } else {
            audience.sendMessage(message);
        }
    }

    /**
     * Sends a localized message prepended with the localized prefix with raw text replacements.
     */
    public void sendPrefixedMessage(Audience audience, MessageKey key, Map<String, String> rawReplacements, TagResolver... resolvers) {
        if (audience == null) return;
        Component message = renderWithReplacements(audience, key, rawReplacements, resolvers);
        Optional<String> prefixTemplate = catalog.getTemplate(resolveLocale(audience), PREFIX_KEY);
        if (prefixTemplate.isPresent() && !prefixTemplate.get().isBlank()) {
            Component prefix = deserialize(audience, MessageKey.DEFAULT_NAMESPACE, prefixTemplate.get());
            audience.sendMessage(prefix.append(message));
        } else {
            audience.sendMessage(message);
        }
    }

    /**
     * Sends a localized message to a player's action bar.
     */
    public void sendActionBar(Player player, MessageKey key, TagResolver... resolvers) {
        if (player == null) return;
        player.sendActionBar(render(player, key, resolvers));
    }

    /**
     * Sends a localized message to a player's action bar with raw text replacements.
     */
    public void sendActionBarWithReplacements(Player player, MessageKey key, Map<String, String> rawReplacements, TagResolver... resolvers) {
        if (player == null) return;
        player.sendActionBar(renderWithReplacements(player, key, rawReplacements, resolvers));
    }

    /**
     * Convenience method to render a message key by string name with alternating key-value arguments.
     */
    public Component render(Audience audience, String key, Object... args) {
        return renderWithReplacements(resolveLocale(audience), MessageKey.of(key), rawArgs(args), args(args));
    }

    /**
     * Renders a message key only if a translation template exists for the resolved locale or fallback chain,
     * avoiding missing-key tokens and warnings for optional keys.
     */
    public Optional<Component> renderIfPresent(Audience audience, String key, Object... args) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        LocaleRef locale = resolveLocale(audience);
        MessageKey messageKey = MessageKey.of(key);
        if (catalog.getTemplate(locale, messageKey).isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(renderWithReplacements(locale, messageKey, rawArgs(args), args(args)));
    }

    /**
     * Renders a message key as an ordered list of Adventure Components, splitting multi-line YAML lists
     * or newline-delimited templates into individual components (e.g. for item lore).
     */
    public List<Component> renderLines(Audience audience, String key, Object... args) {
        return renderLinesWithReplacements(audience, MessageKey.of(key), rawArgs(args), args(args));
    }

    /**
     * Renders a message key as a list of Adventure Components for the specified audience with raw text replacements.
     */
    public List<Component> renderLinesWithReplacements(Audience audience, MessageKey key, Map<String, String> rawReplacements, TagResolver... resolvers) {
        LocaleRef locale = resolveLocale(audience);
        UUID playerId = (audience instanceof Player player) ? player.getUniqueId() : null;
        return renderLinesWithReplacements(playerId, locale, key, rawReplacements, resolvers);
    }

    /**
     * Renders a message key as a list of Adventure Components for an explicit player UUID and target locale.
     */
    public List<Component> renderLinesWithReplacements(UUID playerId, LocaleRef targetLocale, MessageKey key, Map<String, String> rawReplacements, TagResolver... resolvers) {
        Objects.requireNonNull(key, "key cannot be null");
        LocaleRef locale = (targetLocale != null) ? targetLocale : catalog.getDefaultLocale();

        Optional<List<String>> linesOpt = catalog.getTemplateList(locale, key);
        if (linesOpt.isEmpty()) {
            if (logger != null && catalog.markMissingKeyReported(key.asString())) {
                logger.warn(LogChannel.I18N, "Missing translation key '" + key.asString() + "' for locale [" + locale + "].");
            }
            return List.of(miniMessage.deserialize("<red><missing:" + key.asString() + "></red>"));
        }

        List<String> templates = linesOpt.get();
        List<Component> result = new ArrayList<>(templates.size());
        for (String line : templates) {
            String resolved = line;
            if (rawReplacements != null && !rawReplacements.isEmpty()) {
                for (Map.Entry<String, String> entry : rawReplacements.entrySet()) {
                    resolved = resolved.replace(entry.getKey(), entry.getValue());
                }
            }
            result.add(deserializeForPlayer(playerId, key.namespace(), resolved, resolvers));
        }
        return List.copyOf(result);
    }

    /**
     * Renders a message key as a list of Adventure Components only if a translation template exists
     * for the resolved locale or fallback chain, avoiding missing-key tokens and warnings for optional keys.
     */
    public Optional<List<Component>> renderLinesIfPresent(Audience audience, String key, Object... args) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        LocaleRef locale = resolveLocale(audience);
        MessageKey messageKey = MessageKey.of(key);
        if (catalog.getTemplate(locale, messageKey).isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(renderLinesWithReplacements(audience, messageKey, rawArgs(args), args(args)));
    }

    /**
     * Convenience method to send a prefixed message by string name with alternating key-value arguments.
     */
    public void sendPrefixedMessage(Audience audience, String key, Object... args) {
        sendPrefixedMessage(audience, MessageKey.of(key), rawArgs(args), args(args));
    }

    /**
     * Convenience method to send an unprefixed message by string name with alternating key-value arguments.
     */
    public void sendMessage(Audience audience, String key, Object... args) {
        sendMessage(audience, MessageKey.of(key), rawArgs(args), args(args));
    }

    /**
     * Convenience method to send an action bar message by string name with alternating key-value arguments.
     */
    public void sendActionBar(Player player, String key, Object... args) {
        sendActionBarWithReplacements(player, MessageKey.of(key), rawArgs(args), args(args));
    }

    // ---------------------------------------------------------------------------------------------
    // Content Localization Overrides & <i18n:...> Tag Resolution
    // ---------------------------------------------------------------------------------------------

    /**
     * Resolves explicit {@code <i18n:...>} references (full-value or inline) inside an arbitrary string.
     */
    public String resolveInline(Audience audience, String defaultNamespace, String raw) {
        return resolveInline(resolveLocale(audience), defaultNamespace, raw);
    }

    /**
     * Resolves explicit {@code <i18n:...>} references (full-value or inline) for an explicit locale.
     */
    public String resolveInline(LocaleRef locale, String defaultNamespace, String raw) {
        LocaleRef target = (locale != null) ? locale : catalog.getDefaultLocale();
        return I18nReferenceResolver.resolveInline(catalog, target, defaultNamespace, raw);
    }

    /**
     * Resolves {@code <i18n:...>} references and multi-line list expansions in a list of YAML lines.
     */
    public List<String> resolveInlineLines(LocaleRef locale, String defaultNamespace, List<String> rawLines) {
        LocaleRef target = (locale != null) ? locale : catalog.getDefaultLocale();
        return I18nReferenceResolver.resolveLines(catalog, target, defaultNamespace, rawLines);
    }

    /**
     * Resolves a declarative content text field using explicit {@code <i18n:...>} tags,
     * implicit {@code content.<type>.<val>.<field>} overrides, or the raw literal fallback.
     */
    public String resolveContentText(LocaleRef locale, String contentType, Key contentKey, String field, String rawLiteral) {
        LocaleRef target = (locale != null) ? locale : catalog.getDefaultLocale();
        return I18nReferenceResolver.resolveContentField(catalog, target, contentType, contentKey, field, rawLiteral);
    }

    /**
     * Resolves a localized display label for a raw {@code ThermalZone} enum name (e.g. {@code BOIL} -> {@code Ebullición}),
     * falling back to {@code rawZone} if no translation exists.
     */
    public String resolveThermalZoneLabel(LocaleRef locale, String rawZone) {
        if (rawZone == null || rawZone.isBlank()) {
            return rawZone == null ? "" : rawZone;
        }
        LocaleRef target = (locale != null) ? locale : catalog.getDefaultLocale();
        String keyPath = "thermal.zone." + rawZone.trim().toLowerCase(Locale.ROOT);
        return catalog.getTemplate(target, MessageKey.of(keyPath)).orElse(rawZone);
    }

    /**
     * Resolves the localized display name for an item definition, falling back to definition name.
     */
    public Component resolveItemDisplayName(Audience audience, ItemDefinition def) {
        return resolveItemDisplayNameForLocale(resolveLocale(audience), def);
    }

    /**
     * Resolves the localized display name for an item definition for an explicit {@link LocaleRef}.
     */
    public Component resolveItemDisplayNameForLocale(LocaleRef locale, ItemDefinition def) {
        if (def == null) {
            return Component.empty();
        }
        String resolved = resolveContentText(locale, "item", def.key(), "name", def.displayName());
        return miniMessage.deserialize(resolved != null ? resolved : "");
    }

    /**
     * Resolves localized lore lines for an item definition, falling back to definition lore.
     */
    public List<Component> resolveItemLore(Audience audience, ItemDefinition def) {
        return resolveItemLoreForLocale(resolveLocale(audience), def);
    }

    /**
     * Resolves localized lore lines for an item definition for an explicit {@link LocaleRef}.
     */
    public List<Component> resolveItemLoreForLocale(LocaleRef locale, ItemDefinition def) {
        if (def == null) {
            return List.of();
        }
        LocaleRef target = (locale != null) ? locale : catalog.getDefaultLocale();
        List<String> lines = I18nReferenceResolver.resolveContentLines(catalog, target, "item", def.key(), "lore", def.lore());
        List<Component> result = new ArrayList<>(lines.size());
        for (String line : lines) {
            result.add(miniMessage.deserialize(line));
        }
        return result;
    }

    /**
     * Resolves the localized display name for a crop species, falling back to species definition name.
     */
    public Component resolveSpeciesDisplayName(Audience audience, Species species) {
        if (species == null) {
            return Component.empty();
        }
        String fallback = (species.getName() != null) ? species.getName() : species.getKey().asString();
        String resolved = resolveContentText(resolveLocale(audience), "species", species.getKey(), "name", fallback);
        return miniMessage.deserialize(resolved);
    }

    /**
     * Resolves the localized display name for a recipe definition, falling back to definition name.
     */
    public Component resolveRecipeDisplayName(Audience audience, RecipeDefinition recipe) {
        if (recipe == null) {
            return Component.empty();
        }
        String resolved = resolveContentText(resolveLocale(audience), "recipe", recipe.key(), "name", recipe.displayName());
        return miniMessage.deserialize(resolved != null ? resolved : "");
    }

    /**
     * Resolves the localized display name for a recipe category, falling back to its MiniMessage display name.
     */
    public Component resolveCategoryDisplayName(Audience audience, RecipeCategory category) {
        if (category == null) {
            return Component.empty();
        }
        Optional<Component> override = resolveCategoryOverride(audience, category.key());
        if (override.isPresent()) {
            return override.get();
        }
        String displayName = category.displayName();
        return displayName != null && !displayName.isBlank()
                ? miniMessage.deserialize(resolveInline(audience, category.key().namespace(), displayName))
                : Component.text(humanizeKey(category.key().value()));
    }

    /**
     * Resolves the localized display name for a recipe category key via registry lookup and locale overrides,
     * falling back to a humanized display label derived from the category key value when unregistered.
     */
    public Component resolveCategoryDisplayName(Audience audience, Key categoryKey, RecipeCategoryRegistry categoryRegistry) {
        if (categoryKey == null) {
            return Component.empty();
        }
        if (categoryRegistry != null) {
            Optional<RecipeCategory> category = categoryRegistry.get(categoryKey);
            if (category.isPresent()) {
                return resolveCategoryDisplayName(audience, category.get());
            }
        }
        return resolveCategoryOverride(audience, categoryKey)
                .orElseGet(() -> Component.text(humanizeKey(categoryKey.value())));
    }

    private Optional<Component> resolveCategoryOverride(Audience audience, Key categoryKey) {
        LocaleRef locale = resolveLocale(audience);
        return I18nReferenceResolver.lookupImplicitOverride(catalog, locale, "category", categoryKey, "name")
                .map(raw -> resolveInline(locale, categoryKey.namespace(), raw))
                .map(miniMessage::deserialize);
    }

    /**
     * Resolves the localized display name for a station definition, checking explicit {@code <i18n:...>}
     * references and implicit {@code content.station.<val>.name} overrides before falling back to
     * {@link StationDefinition#displayName()}.
     */
    public Component resolveStationDisplayName(Audience audience, StationDefinition station) {
        if (station == null) {
            return Component.empty();
        }
        String fallback = (station.displayName() != null && !station.displayName().isBlank())
                ? station.displayName()
                : humanizeKey(station.key().value());
        String resolved = resolveContentText(resolveLocale(audience), "station", station.key(), "name", fallback);
        return miniMessage.deserialize(resolved != null ? resolved : "");
    }

    /**
     * Resolves the localized display name for a station key via registry lookup and locale overrides,
     * falling back to a humanized Title Case label when unregistered.
     */
    public Component resolveStationDisplayName(Audience audience, Key stationKey, StationRegistry stationRegistry) {
        if (stationKey == null) {
            return Component.empty();
        }
        if (stationRegistry != null) {
            Optional<StationDefinition> station = stationRegistry.get(stationKey);
            if (station.isPresent()) {
                return resolveStationDisplayName(audience, station.get());
            }
        }
        LocaleRef locale = resolveLocale(audience);
        return I18nReferenceResolver.lookupImplicitOverride(catalog, locale, "station", stationKey, "name")
                .map(raw -> resolveInline(locale, stationKey.namespace(), raw))
                .map(miniMessage::deserialize)
                .orElseGet(() -> Component.text(humanizeKey(stationKey.value())));
    }

    /**
     * Resolves the localized display name for a process phase:
     * 1. Implicit override {@code content.process.<process_val>.phase.<phase_id>.name} in the process namespace
     *    (or legacy {@code croppy:content.process.<ns>.<process_val>.phase.<phase_id>.name}).
     * 2. Phase property {@code name} (resolving any inline {@code <i18n:...>} tags and MiniMessage styling).
     * 3. Humanized Title Case label derived from {@link PhaseDefinition#id()}.
     */
    public Component resolvePhaseDisplayName(Audience audience, Key processKey, PhaseDefinition phase) {
        if (phase == null) {
            return Component.empty();
        }
        LocaleRef locale = resolveLocale(audience);
        String defaultNs = (processKey != null) ? processKey.namespace() : MessageKey.DEFAULT_NAMESPACE;

        if (processKey != null) {
            MessageKey namespacedKey = MessageKey.of(
                    processKey.namespace(),
                    "content.process." + processKey.value() + ".phase." + phase.id() + ".name"
            );
            Optional<String> direct = catalog.getTemplate(locale, namespacedKey);
            if (direct.isPresent()) {
                return miniMessage.deserialize(resolveInline(locale, defaultNs, direct.get()));
            }
            MessageKey legacyKey = MessageKey.of(
                    MessageKey.DEFAULT_NAMESPACE,
                    "content.process." + processKey.namespace() + "." + processKey.value() + ".phase." + phase.id() + ".name"
            );
            Optional<String> legacy = catalog.getTemplate(locale, legacyKey);
            if (legacy.isPresent()) {
                return miniMessage.deserialize(resolveInline(locale, defaultNs, legacy.get()));
            }
        }

        String propName = phase.properties().get("name");
        if (propName != null && !propName.isBlank()) {
            return miniMessage.deserialize(resolveInline(locale, defaultNs, propName));
        }
        return Component.text(humanizeKey(phase.id()));
    }

    /**
     * Resolves a localized display name for a vanilla Minecraft item/block key using Adventure's
     * native {@link Component#translatable(String, String)} so Minecraft clients translate vanilla
     * names automatically into the player's own language without duplicating vanilla lang tables.
     * Falls back to {@link #humanizeKey(String)} if the key does not match a known {@link org.bukkit.Material}.
     */
    public static Component resolveVanillaItemName(Key itemKey) {
        if (itemKey == null) {
            return Component.empty();
        }
        String fallback = humanizeKey(itemKey.value());
        org.bukkit.Material mat = org.bukkit.Material.matchMaterial(itemKey.value());
        if (mat != null && !mat.isAir()) {
            String translationKey = null;
            try {
                translationKey = mat.translationKey();
            } catch (Throwable ignored) {
                // Headless test environment without live Bukkit server
            }
            if (translationKey == null || translationKey.isBlank()) {
                boolean isBlock = false;
                try {
                    isBlock = mat.isBlock() && mat.isSolid();
                } catch (Throwable ignored) {
                    isBlock = false;
                }
                translationKey = (isBlock ? "block.minecraft." : "item.minecraft.")
                        + mat.name().toLowerCase(Locale.ROOT);
            }
            return Component.translatable(translationKey, fallback);
        }
        return Component.text(fallback);
    }

    /**
     * Converts an internal snake_case or kebab-case identifier into a user-friendly Title Case label.
     */
    public static String humanizeKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String normalized = raw.replace('_', ' ').replace('-', ' ').trim();
        if (normalized.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String word : normalized.split("\\s+")) {
            if (!word.isEmpty()) {
                if (!sb.isEmpty()) {
                    sb.append(' ');
                }
                sb.append(Character.toUpperCase(word.charAt(0)));
                if (word.length() > 1) {
                    sb.append(word.substring(1).toLowerCase(Locale.ROOT));
                }
            }
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------------------------------------
    // Argument Sanitization & Helpers
    // ---------------------------------------------------------------------------------------------

    /**
     * Extracts raw `{key}` placeholders for string substitutions inside MiniMessage tag attributes.
     */
    public static Map<String, String> rawArgs(Object... keyValues) {
        if (keyValues == null || keyValues.length < 2) {
            return Map.of();
        }
        Map<String, String> map = new HashMap<>();
        int count = keyValues.length / 2;
        for (int i = 0; i < count; i++) {
            String k = String.valueOf(keyValues[i * 2]);
            Object v = keyValues[i * 2 + 1];
            if (v instanceof String || v instanceof Number || v instanceof Boolean || v instanceof Key) {
                map.put("{" + k + "}", String.valueOf(v));
            }
        }
        return map;
    }

    /**
     * Creates a TagResolver that safely injects an unparsed, sanitized value, or preserves rich components, colors, and tags.
     */
    public static TagResolver arg(String key, Object value) {
        if (value instanceof TagResolver resolver) {
            return resolver;
        }
        if (value instanceof Tag tag) {
            return TagResolver.resolver(key, tag);
        }
        if (value instanceof TextColor color) {
            return TagResolver.resolver(key, Tag.styling(color));
        }
        if (value instanceof Component component) {
            return Placeholder.component(key, component);
        }
        return Placeholder.unparsed(key, (value != null) ? value.toString() : "null");
    }

    /**
     * Creates a TagResolver that parses a MiniMessage string argument.
     * Use with caution and only for trusted content.
     */
    public static TagResolver parsed(String key, String miniMessageString) {
        return Placeholder.parsed(key, miniMessageString != null ? miniMessageString : "");
    }

    /**
     * Creates TagResolvers from alternating key-value pairs with automatic argument sanitization.
     * Example: args("player", "Steve", "amount", 5)
     */
    public static TagResolver[] args(Object... keyValues) {
        if (keyValues == null || keyValues.length < 2) {
            return new TagResolver[0];
        }
        int count = keyValues.length / 2;
        TagResolver[] resolvers = new TagResolver[count];
        for (int i = 0; i < count; i++) {
            String k = String.valueOf(keyValues[i * 2]);
            Object v = keyValues[i * 2 + 1];
            resolvers[i] = arg(k, v);
        }
        return resolvers;
    }
}
