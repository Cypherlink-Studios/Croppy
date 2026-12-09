package dev.darkblade.croppy.platform.paper.item;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import dev.darkblade.croppy.api.i18n.ItemLocaleMode;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.i18n.MessageKey;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ConsumableProperties;
import dev.darkblade.croppy.api.item.ConsumeCooldown;
import dev.darkblade.croppy.api.item.ConsumeEffectSpec;
import dev.darkblade.croppy.api.item.FoodProperties;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.item.ItemMetadataContributor;
import dev.darkblade.croppy.api.item.ItemMetadataRegistry;
import dev.darkblade.croppy.api.item.ItemRegistry;
import dev.darkblade.croppy.api.item.PdcTagType;
import dev.darkblade.croppy.api.item.PdcTagValue;
import dev.darkblade.croppy.api.item.UseAnimation;
import dev.darkblade.croppy.api.item.VanillaInteractionType;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.JulCroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.api.station.visual.StationModelOverride;
import dev.darkblade.croppy.core.i18n.I18nReferenceResolver;
import dev.darkblade.croppy.core.item.VanillaInteractionPolicy;
import dev.darkblade.croppy.platform.paper.i18n.MiniMessageTranslatableCompiler;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.UseCooldown;
import io.papermc.paper.datacomponent.item.UseRemainder;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Platform service responsible for constructing and inspecting Bukkit {@link ItemStack}s
 * backed by {@link ItemDefinition}s with standardized PersistentDataContainer tagging.
 */
public class ItemFactory {

    public static final String ITEM_ID_KEY_NAME = "item_id";
    public static final String CATEGORY_KEY_NAME = "category";
    public static final String QUALITY_KEY_NAME = "quality";
    public static final String PAINTING_VARIANT_KEY_NAME = "painting_variant";

    private final Plugin plugin;
    private final Server server;
    private final ItemRegistry itemRegistry;
    private final ItemMetadataRegistry metadataRegistry;
    private final NamespacedKey itemIdKey;
    private final NamespacedKey categoryKey;
    private final NamespacedKey qualityKey;
    private final NamespacedKey paintingVariantKey;
    private final MiniMessage miniMessage;
    private final CroppyLogger logger;
    private volatile boolean autoLoreEnabled = false;
    private volatile PaperMessageService messageService;
    private volatile ItemLocaleMode itemLocaleMode = ItemLocaleMode.SERVER_DEFAULT;
    private volatile VanillaInteractionPolicy vanillaInteractionPolicy = VanillaInteractionPolicy.defaults();

    public ItemFactory(Plugin plugin, ItemRegistry itemRegistry) {
        this(plugin, (plugin != null ? plugin.getServer() : null), itemRegistry);
    }

    public ItemFactory(Plugin plugin, ItemRegistry itemRegistry, CroppyLogger logger) {
        this(plugin, (plugin != null ? plugin.getServer() : null), itemRegistry, null, logger);
    }

    public ItemFactory(Plugin plugin, ItemRegistry itemRegistry, ItemMetadataRegistry metadataRegistry, CroppyLogger logger) {
        this(plugin, (plugin != null ? plugin.getServer() : null), itemRegistry, metadataRegistry, logger);
    }

    public ItemFactory(Plugin plugin, Server server, ItemRegistry itemRegistry) {
        this(plugin, server, itemRegistry, null,
                (plugin != null && plugin.getLogger() != null)
                        ? new JulCroppyLogger(plugin.getLogger())
                        : NoOpCroppyLogger.INSTANCE);
    }

    public ItemFactory(Plugin plugin, Server server, ItemRegistry itemRegistry, CroppyLogger logger) {
        this(plugin, server, itemRegistry, null, logger);
    }

    public ItemFactory(Plugin plugin, Server server, ItemRegistry itemRegistry,
                       ItemMetadataRegistry metadataRegistry, CroppyLogger logger) {
        this.plugin = plugin;
        this.server = server;
        this.itemRegistry = Objects.requireNonNull(itemRegistry, "itemRegistry cannot be null");
        this.metadataRegistry = metadataRegistry;
        this.itemIdKey = new NamespacedKey("croppy", ITEM_ID_KEY_NAME);
        this.categoryKey = new NamespacedKey("croppy", CATEGORY_KEY_NAME);
        this.qualityKey = new NamespacedKey("croppy", QUALITY_KEY_NAME);
        this.paintingVariantKey = new NamespacedKey("croppy", PAINTING_VARIANT_KEY_NAME);
        this.miniMessage = MiniMessage.miniMessage();
        this.logger = logger != null ? logger : NoOpCroppyLogger.INSTANCE;
    }

    public void setAutoLoreEnabled(boolean autoLoreEnabled) {
        this.autoLoreEnabled = autoLoreEnabled;
    }

    public boolean isAutoLoreEnabled() {
        return autoLoreEnabled;
    }

    public void setMessageService(PaperMessageService messageService) {
        this.messageService = messageService;
    }

    public PaperMessageService getMessageService() {
        return messageService;
    }

    public void setItemLocaleMode(ItemLocaleMode itemLocaleMode) {
        this.itemLocaleMode = itemLocaleMode != null ? itemLocaleMode : ItemLocaleMode.SERVER_DEFAULT;
    }

    public ItemLocaleMode getItemLocaleMode() {
        return itemLocaleMode;
    }

    public void setVanillaInteractionPolicy(VanillaInteractionPolicy vanillaInteractionPolicy) {
        this.vanillaInteractionPolicy = vanillaInteractionPolicy != null
                ? vanillaInteractionPolicy
                : VanillaInteractionPolicy.defaults();
    }

    public VanillaInteractionPolicy getVanillaInteractionPolicy() {
        return vanillaInteractionPolicy;
    }

    public NamespacedKey getPaintingVariantKey() {
        return paintingVariantKey;
    }

    /**
     * Extracts a bound custom painting variant key from the item stack's PDC, if present.
     */
    public Optional<Key> extractPaintingVariant(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return Optional.empty();
        }
        return extractPaintingVariant(stack.getItemMeta());
    }

    /**
     * Extracts a bound custom painting variant key from an {@link ItemMeta}'s PDC, if present.
     */
    public Optional<Key> extractPaintingVariant(ItemMeta meta) {
        if (meta == null) {
            return Optional.empty();
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (pdc == null) {
            return Optional.empty();
        }
        String raw = pdc.get(paintingVariantKey, PersistentDataType.STRING);
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Key.parse(raw.trim()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * Constructs a Bukkit ItemStack from the given ItemDefinition.
     *
     * @param definition the domain item definition
     * @param amount number of items in the stack
     * @return the constructed ItemStack
     */
    public ItemStack createItemStack(ItemDefinition definition, int amount) {
        return createItemStack(definition, amount, 0);
    }

    /**
     * Constructs a Bukkit ItemStack from the given ItemDefinition scaled for the given quality grade.
     */
    public ItemStack createItemStack(ItemDefinition definition, int amount, int quality) {
        Objects.requireNonNull(definition, "definition cannot be null");

        Material material = resolveMaterial(definition.materialKey());
        ItemStack item = new ItemStack(material, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        applyToMeta(meta, definition, quality);

        item.setItemMeta(meta);
        applyConsumableDataComponents(item, definition, quality);
        if (shouldStripUndeclaredConsumable(definition)) {
            stripUndeclaredConsumableDataComponents(item, definition.key());
        }
        return item;
    }

    /**
     * Applies metadata from an ItemDefinition to an existing ItemMeta instance.
     *
     * @param meta the item meta to configure
     * @param definition the domain item definition
     */
    public void applyToMeta(ItemMeta meta, ItemDefinition definition) {
        applyToMeta(meta, definition, 0);
    }

    /**
     * Applies metadata from an ItemDefinition to an existing ItemMeta instance for the specified quality grade.
     */
    public void applyToMeta(ItemMeta meta, ItemDefinition definition, int quality) {
        Objects.requireNonNull(meta, "meta cannot be null");
        Objects.requireNonNull(definition, "definition cannot be null");

        // 1. Display Name
        Component resolvedDisplayName = resolveDisplayNameComponent(definition);
        if (resolvedDisplayName != null) {
            meta.displayName(resolvedDisplayName.decoration(TextDecoration.ITALIC, false));
        }

        // 2. Lore
        List<Component> lore = new ArrayList<>(resolveLoreComponents(definition));
        if (autoLoreEnabled && definition.getConsumableProperties().isPresent()) {
            for (String autoLine : formatConsumableAutoLore(definition.getConsumableProperties().get(), quality)) {
                lore.add(miniMessage.deserialize(autoLine).decoration(TextDecoration.ITALIC, false));
            }
        }
        if (!lore.isEmpty()) {
            meta.lore(lore);
        }

        // 3. Custom Model Data & Native Item Model (Minecraft 1.21.4+)
        if (definition.customModelData() > 0) {
            meta.setCustomModelData(definition.customModelData());
        }
        if (definition.itemModel() != null) {
            meta.setItemModel(new NamespacedKey(definition.itemModel().namespace(), definition.itemModel().value()));
        }

        // 3b. Custom Skull Texture (PlayerProfile)
        if (meta instanceof SkullMeta skullMeta && definition.getSkullTexture().isPresent()) {
            PlayerProfile profile = createProfileFromTexture(definition.getSkullTexture().get());
            if (profile != null) {
                skullMeta.setPlayerProfile(profile);
            }
        }

        // 4. Standardized PersistentDataContainer
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (pdc != null) {
            pdc.set(itemIdKey, PersistentDataType.STRING, definition.key().asString());
            pdc.set(categoryKey, PersistentDataType.STRING, definition.category());
            definition.getPaintingVariant().ifPresent(variant ->
                    pdc.set(paintingVariantKey, PersistentDataType.STRING, variant.asString()));

            // 5. Arbitrary YAML PDC properties
            for (Map.Entry<String, String> entry : definition.pdcProperties().entrySet()) {
                NamespacedKey key = parseOrMakeKey(entry.getKey());
                pdc.set(key, PersistentDataType.STRING, entry.getValue());
            }
        }
    }

    public ItemStack createItemStack(ItemDefinition definition) {
        return createItemStack(definition, 1);
    }

    /**
     * Constructs a Bukkit ItemStack from a domain StoredItem.
     * If the item is registered in ItemRegistry, it builds the custom item.
     * If it is a vanilla item (unregistered), it returns an unmodified vanilla ItemStack
     * without custom display names or PDC tags to preserve item stacking compatibility.
     *
     * @param stored the domain stored item
     * @return the constructed Bukkit ItemStack
     */
    public ItemStack createBukkitItem(StoredItem stored) {
        Objects.requireNonNull(stored, "stored cannot be null");
        ItemStack item;
        Optional<ItemDefinition> defOpt = itemRegistry.get(stored.itemKey());
        if (defOpt.isPresent()) {
            item = createItemStack(defOpt.get(), stored.amount());
        } else {
            // Vanilla item fallback: untouched ItemStack unless quality or contributor metadata applies
            Material mat = resolveMaterial(stored.itemKey().value());
            if (mat == Material.BARRIER && !stored.itemKey().value().equalsIgnoreCase("BARRIER")) {
                mat = resolveMaterial(stored.itemKey().asString());
            }
            item = createRawVanillaItemStack(mat, Math.max(1, stored.amount()));
        }

        if (item == null) {
            return null;
        }
        applyStoredMetadata(item, stored);
        Optional<ConsumableProperties> dynamicConsumable = resolveContributorConsumableProperties(stored);
        if (dynamicConsumable.isPresent()) {
            applyConsumableDataComponents(item, dynamicConsumable.get(), stored.itemKey(), stored.quality());
        } else if (stored.quality() > 0 && defOpt.isPresent()) {
            applyConsumableDataComponents(item, defOpt.get(), stored.quality());
        }
        resolveContributorMaxStackSize(stored)
                .ifPresent(maxStack -> applyMaxStackSizeComponent(item, Math.max(1, Math.min(99, maxStack))));
        return item;
    }

    private Optional<Integer> resolveContributorMaxStackSize(StoredItem stored) {
        for (ItemMetadataContributor contributor : matchingContributors(stored)) {
            Optional<Integer> resolved = contributor.resolveMaxStackSize(stored);
            if (resolved != null && resolved.isPresent()) {
                return resolved;
            }
        }
        return Optional.empty();
    }

    /**
     * Resolves the effective max stack size in {@code [1, 99]} for a {@link StoredItem},
     * consulting registered {@link ItemMetadataContributor}s first, then the item's
     * {@link ItemDefinition} material or vanilla {@link Material}.
     */
    public int resolveMaxStackSize(StoredItem stored) {
        if (stored == null) {
            return 64;
        }
        Optional<Integer> contributorLimit = resolveContributorMaxStackSize(stored);
        if (contributorLimit.isPresent()) {
            return Math.max(1, Math.min(99, contributorLimit.get()));
        }

        Optional<ItemDefinition> defOpt = itemRegistry.get(stored.itemKey());
        if (defOpt.isPresent()) {
            Material mat = resolveMaterial(defOpt.get().materialKey());
            if (mat != null && mat.getMaxStackSize() > 0) {
                return Math.max(1, Math.min(99, mat.getMaxStackSize()));
            }
        } else {
            Material mat = resolveMaterial(stored.itemKey().value());
            if (mat == Material.BARRIER && !stored.itemKey().value().equalsIgnoreCase("BARRIER")) {
                mat = resolveMaterial(stored.itemKey().asString());
            }
            if (mat != null && mat != Material.BARRIER && mat.getMaxStackSize() > 0) {
                return Math.max(1, Math.min(99, mat.getMaxStackSize()));
            }
        }
        return 64;
    }

    public Optional<ConsumableProperties> resolveContributorConsumableProperties(StoredItem stored) {
        if (stored == null) {
            return Optional.empty();
        }
        for (ItemMetadataContributor contributor : matchingContributors(stored)) {
            Optional<ConsumableProperties> resolved = contributor.resolveConsumableProperties(stored);
            if (resolved != null && resolved.isPresent()) {
                return resolved;
            }
        }
        return Optional.empty();
    }

    private void applyStoredMetadata(ItemStack item, StoredItem stored) {
        List<ItemMetadataContributor> contributors = matchingContributors(stored);
        if (stored.quality() <= 0 && contributors.isEmpty()) {
            return;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }

        applyStoredMetadataToMeta(meta, stored, contributors);
        item.setItemMeta(meta);
    }

    void applyStoredMetadataToMeta(ItemMeta meta, StoredItem stored) {
        applyStoredMetadataToMeta(meta, stored, matchingContributors(stored));
    }

    private List<ItemMetadataContributor> matchingContributors(StoredItem stored) {
        if (metadataRegistry == null || metadataRegistry.isEmpty()) {
            return List.of();
        }
        List<ItemMetadataContributor> matched = new ArrayList<>();
        for (ItemMetadataContributor contributor : metadataRegistry.values()) {
            if (contributor.supports(stored)) {
                matched.add(contributor);
            }
        }
        return matched;
    }

    private void applyStoredMetadataToMeta(ItemMeta meta, StoredItem stored, List<ItemMetadataContributor> contributors) {
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (stored.quality() > 0 && pdc != null) {
            pdc.set(qualityKey, PersistentDataType.INTEGER, stored.quality());
        }

        LocaleRef targetLocale = (messageService != null) ? messageService.getCatalog().getDefaultLocale() : LocaleRef.EN_US;

        if (autoLoreEnabled && stored.quality() > 0) {
            Optional<ItemDefinition> defOpt = itemRegistry.get(stored.itemKey());
            if (defOpt.isPresent() && defOpt.get().getConsumableProperties().isPresent()) {
                List<Component> rebuilt = new ArrayList<>(resolveLoreComponents(defOpt.get()));
                for (String autoLine : formatConsumableAutoLore(defOpt.get().getConsumableProperties().get(), stored.quality())) {
                    rebuilt.add(miniMessage.deserialize(autoLine).decoration(TextDecoration.ITALIC, false));
                }
                meta.lore(rebuilt);
            }
        }

        List<Component> extraLore = new ArrayList<>();
        for (ItemMetadataContributor contributor : contributors) {
            contributor.resolveDisplayName(stored, targetLocale).ifPresent(name -> {
                String resolvedName = (messageService != null)
                        ? messageService.resolveInline(targetLocale, stored.itemKey().namespace(), name)
                        : name;
                meta.displayName(miniMessage.deserialize(resolvedName).decoration(TextDecoration.ITALIC, false));
            });
            contributor.resolveItemModel(stored).ifPresent(modelKey ->
                    meta.setItemModel(new NamespacedKey(modelKey.namespace(), modelKey.value())));

            Map<String, PdcTagValue> typedTags = contributor.serializeTypedMetadata(stored);
            if (typedTags != null && pdc != null) {
                for (Map.Entry<String, PdcTagValue> entry : typedTags.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null) {
                        writeTypedPdcTag(pdc, parseOrMakeKey(entry.getKey()), entry.getValue());
                    }
                }
            }
            List<String> loreLines = contributor.formatLore(stored, targetLocale);
            if (loreLines != null) {
                for (String line : loreLines) {
                    String resolvedLine = (messageService != null)
                            ? messageService.resolveInline(targetLocale, stored.itemKey().namespace(), line)
                            : line;
                    extraLore.add(miniMessage.deserialize(resolvedLine).decoration(TextDecoration.ITALIC, false));
                }
            }
        }

        if (!extraLore.isEmpty()) {
            List<Component> currentLore = meta.lore();
            List<Component> combined = currentLore != null ? new ArrayList<>(currentLore) : new ArrayList<>();
            combined.addAll(extraLore);
            meta.lore(combined);
        }
    }

    private Component resolveDisplayNameComponent(ItemDefinition definition) {
        String raw = definition.displayName();
        if (messageService == null) {
            if (raw == null || raw.isBlank()) {
                return null;
            }
            return miniMessage.deserialize(raw).decoration(TextDecoration.ITALIC, false);
        }

        LocaleRef defaultLocale = messageService.getCatalog().getDefaultLocale();
        if (itemLocaleMode == ItemLocaleMode.HYBRID_RESOURCE_PACK) {
            Optional<MessageKey> keyOpt = I18nReferenceResolver.resolveContentKey(
                    messageService.getCatalog(), defaultLocale, "item", definition.key(), "name", raw);
            if (keyOpt.isPresent()) {
                MessageKey msgKey = keyOpt.get();
                String template = I18nReferenceResolver.resolveInline(
                        messageService.getCatalog(), defaultLocale, msgKey.namespace(),
                        messageService.getCatalog().getTemplate(defaultLocale, msgKey).orElse(""));
                return MiniMessageTranslatableCompiler.buildTranslatable(
                        MiniMessageTranslatableCompiler.toResourcePackKey(msgKey), template);
            }
        }

        if ((raw == null || raw.isBlank())
                && I18nReferenceResolver.lookupImplicitOverride(messageService.getCatalog(), defaultLocale, "item", definition.key(), "name").isEmpty()) {
            return null;
        }
        return messageService.resolveItemDisplayNameForLocale(defaultLocale, definition).decoration(TextDecoration.ITALIC, false);
    }

    private List<Component> resolveLoreComponents(ItemDefinition definition) {
        List<String> rawLore = definition.lore() != null ? definition.lore() : List.of();
        if (messageService == null) {
            List<Component> result = new ArrayList<>(rawLore.size());
            for (String line : rawLore) {
                result.add(miniMessage.deserialize(line).decoration(TextDecoration.ITALIC, false));
            }
            return result;
        }

        LocaleRef defaultLocale = messageService.getCatalog().getDefaultLocale();
        if (itemLocaleMode == ItemLocaleMode.HYBRID_RESOURCE_PACK) {
            Optional<MessageKey> blockKeyOpt = Optional.empty();
            if (rawLore.size() == 1) {
                blockKeyOpt = I18nReferenceResolver.parseStandaloneReference(rawLore.get(0), definition.key().namespace());
            } else if (rawLore.isEmpty() || rawLore.stream().noneMatch(I18nReferenceResolver::containsReference)) {
                blockKeyOpt = I18nReferenceResolver.resolveContentKey(
                        messageService.getCatalog(), defaultLocale, "item", definition.key(), "lore", null);
            }

            if (blockKeyOpt.isPresent()) {
                MessageKey blockKey = blockKeyOpt.get();
                List<String> lines = I18nReferenceResolver.resolveLines(
                        messageService.getCatalog(), defaultLocale, blockKey.namespace(),
                        List.of("<i18n:" + blockKey.asString() + ">"));
                String baseRpKey = MiniMessageTranslatableCompiler.toResourcePackKey(blockKey);
                List<Component> result = new ArrayList<>(lines.size());
                for (int i = 0; i < lines.size(); i++) {
                    String rpKey = lines.size() == 1 ? baseRpKey : (baseRpKey + "." + i);
                    result.add(MiniMessageTranslatableCompiler.buildTranslatable(rpKey, lines.get(i)));
                }
                return result;
            }
        }

        List<Component> resolved = messageService.resolveItemLoreForLocale(defaultLocale, definition);
        List<Component> nonItalic = new ArrayList<>(resolved.size());
        for (Component line : resolved) {
            nonItalic.add(line.decoration(TextDecoration.ITALIC, false));
        }
        return nonItalic;
    }

    /**
     * Reconstructs a domain {@link StoredItem} from a Bukkit {@link ItemStack}, preserving
     * quality and any metadata extracted by registered {@link ItemMetadataContributor}s.
     *
     * @param item the Bukkit ItemStack
     * @return optional containing the reconstructed StoredItem, or empty if null/air
     */
    public Optional<StoredItem> toStoredItem(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return Optional.empty();
        }
        Key itemKey = getItemId(item)
                .orElseGet(() -> Key.of("minecraft", item.getType().name().toLowerCase(Locale.ROOT)));

        int quality = 0;
        Map<String, Object> properties = new java.util.LinkedHashMap<>();

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            Integer storedQuality = pdc.get(qualityKey, PersistentDataType.INTEGER);
            if (storedQuality != null) {
                quality = storedQuality;
            }
            if (metadataRegistry != null && !metadataRegistry.isEmpty()) {
                Map<String, PdcTagValue> typedTags = readTypedPdcTags(pdc);
                if (!typedTags.isEmpty()) {
                    for (ItemMetadataContributor contributor : metadataRegistry.values()) {
                        Map<String, Object> extracted = contributor.deserializeTypedMetadata(itemKey, typedTags);
                        if (extracted != null && !extracted.isEmpty()) {
                            properties.putAll(extracted);
                        }
                    }
                }
            }
        }

        return Optional.of(new StoredItem(itemKey, item.getAmount(), quality, properties));
    }

    public ItemStack createRawVanillaItemStack(Material material, int amount) {
        return new ItemStack(material, amount);
    }

    /**
     * Creates or updates an ItemStack applying the specified station model override
     * (item_model and/or custom_model_data).
     *
     * @param baseItem      the base ItemStack to copy or adapt
     * @param modelOverride the model override specification
     * @return a new or modified ItemStack with the model override applied
     */
    public ItemStack applyModelOverride(ItemStack baseItem, StationModelOverride modelOverride) {
        if (modelOverride == null) {
            return baseItem;
        }

        ItemStack item = baseItem;
        if (baseItem != null) {
            try {
                item = baseItem.clone();
            } catch (Throwable ignored) {
                item = baseItem;
            }
        } else {
            item = new ItemStack(Material.PAPER, 1);
        }

        ItemMeta meta = null;
        try {
            meta = item.getItemMeta();
        } catch (Throwable ignored) {}

        if (meta == null) {
            return item;
        }

        if (modelOverride.getItemModel().isPresent()) {
            Key imKey = modelOverride.getItemModel().get();
            meta.setItemModel(new NamespacedKey(imKey.namespace(), imKey.value()));
        }

        if (modelOverride.hasCustomModelData()) {
            meta.setCustomModelData(modelOverride.customModelData());
        }

        try {
            item.setItemMeta(meta);
        } catch (Throwable ignored) {}

        return item;
    }

    /**
     * Creates an ItemStack for a station base model, applying an optional state model override.
     *
     * @param baseItemKey   optional base item key
     * @param modelOverride optional state model override
     * @return constructed ItemStack for ItemDisplay
     */
    public ItemStack createStationModelItem(Key baseItemKey, StationModelOverride modelOverride) {
        ItemStack baseItem = null;
        if (baseItemKey != null) {
            Optional<ItemDefinition> defOpt = itemRegistry.get(baseItemKey);
            baseItem = defOpt.map(this::createItemStack).orElseGet(() -> {
                Material mat = resolveMaterial(baseItemKey.asString());
                return new ItemStack(mat != Material.AIR ? mat : Material.PAPER, 1);
            });
        }
        if (baseItem == null) {
            baseItem = new ItemStack(Material.PAPER, 1);
        }
        return applyModelOverride(baseItem, modelOverride);
    }

    /**
     * Resolves an arbitrary item identifier (such as "croppy:grapes", "minecraft:wheat", or "wheat")
     * into a Bukkit ItemStack with amount 1.
     *
     * @param identifier the item identifier string
     * @return an Optional containing the constructed ItemStack, or empty if unresolvable
     */
    public Optional<ItemStack> resolveItemStack(String identifier) {
        return resolveItemStack(identifier, 1);
    }

    /**
     * Resolves an arbitrary item identifier (such as "croppy:grapes", "minecraft:wheat", or "wheat")
     * into a Bukkit ItemStack with the specified amount.
     *
     * <p>If the identifier corresponds to a registered {@link ItemDefinition} in {@link ItemRegistry},
     * the custom item is constructed with complete PDC metadata, display names, lore, and models.
     * If the identifier corresponds to a vanilla Minecraft material, a raw vanilla {@link ItemStack}
     * is created. If unresolvable or invalid, {@link Optional#empty()} is returned.</p>
     *
     * @param identifier the item identifier string
     * @param amount number of items in the stack (must be > 0)
     * @return an Optional containing the constructed ItemStack, or empty if unresolvable
     */
    public Optional<ItemStack> resolveItemStack(String identifier, int amount) {
        if (identifier == null || identifier.isBlank() || amount <= 0) {
            return Optional.empty();
        }

        String trimmed = identifier.trim();

        // 1. Check ItemRegistry by Key
        try {
            Key key = Key.parse(trimmed);
            Optional<ItemDefinition> defOpt = itemRegistry.get(key);
            if (defOpt.isPresent()) {
                return Optional.ofNullable(createItemStack(defOpt.get(), amount));
            }
        } catch (Exception ignored) {
        }

        // 2. Check vanilla Material
        String normalized = trimmed.toUpperCase(Locale.ROOT);
        if (normalized.startsWith("MINECRAFT:")) {
            normalized = normalized.substring("MINECRAFT:".length());
        }
        Material mat = Material.matchMaterial(normalized);
        if (mat != null && !isAir(mat)) {
            return Optional.ofNullable(createRawVanillaItemStack(mat, amount));
        }

        logger.warn(LogChannel.CORE, "Unable to resolve item identifier '" + identifier + "' to an ItemRegistry entry or valid Material.");
        return Optional.empty();
    }

    private boolean isAir(Material material) {
        return material == Material.AIR || material == Material.CAVE_AIR || material == Material.VOID_AIR;
    }

    /**
     * Resolves a raw texture string into a base64 encoded texture payload.
     * If a Mojang URL or 64-char hash is passed, it encapsulates it in a skin JSON payload.
     */
    public String resolveBase64Texture(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + trimmed + "\"}}}";
            return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        }
        if (trimmed.length() == 64 && trimmed.matches("[0-9a-fA-F]+")) {
            String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + trimmed + "\"}}}";
            return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        }
        return trimmed;
    }

    /**
     * Creates a PlayerProfile with a deterministic UUID for skin caching.
     */
    public PlayerProfile createProfileFromTexture(String rawTexture) {
        String base64 = resolveBase64Texture(rawTexture);
        if (base64 == null) {
            return null;
        }
        UUID uuid = UUID.nameUUIDFromBytes(base64.getBytes(StandardCharsets.UTF_8));
        Server s = (server != null) ? server : Bukkit.getServer();
        if (s == null) {
            return null;
        }
        PlayerProfile profile = s.createProfile(uuid, "");
        profile.setProperty(new ProfileProperty("textures", base64));
        return profile;
    }

    /**
     * Resolves the item ID key from the item's PDC.
     */
    public Optional<Key> getItemId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return Optional.empty();
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return Optional.empty();
        }
        String idStr = meta.getPersistentDataContainer().get(itemIdKey, PersistentDataType.STRING);
        if (idStr == null || idStr.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Key.parse(idStr));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /**
     * Resolves the category from the item's PDC.
     */
    public Optional<String> getCategory(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return Optional.empty();
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(meta.getPersistentDataContainer().get(categoryKey, PersistentDataType.STRING));
    }

    /**
     * Checks if the ItemStack matches a specific Key.
     */
    public boolean isItem(ItemStack item, Key key) {
        return getItemId(item).map(k -> k.equals(key)).orElse(false);
    }

    /**
     * Checks if the ItemStack belongs to a specific category.
     */
    public boolean isCategory(ItemStack item, String category) {
        return getCategory(item).map(c -> c.equalsIgnoreCase(category)).orElse(false);
    }

    public NamespacedKey getItemIdKey() {
        return itemIdKey;
    }

    public NamespacedKey getCategoryKey() {
        return categoryKey;
    }

    public NamespacedKey getQualityKey() {
        return qualityKey;
    }

    public ItemRegistry getItemRegistry() {
        return itemRegistry;
    }

    public ItemMetadataRegistry getMetadataRegistry() {
        return metadataRegistry;
    }

    /**
     * Reads all supported primitive PDC entries from {@code pdc} into a typed map keyed by {@code namespace:key}.
     */
    public static Map<String, PdcTagValue> readTypedPdcTags(PersistentDataContainer pdc) {
        if (pdc == null) {
            return Map.of();
        }
        Map<String, PdcTagValue> result = new java.util.LinkedHashMap<>();
        for (NamespacedKey key : pdc.getKeys()) {
            PdcTagValue val = readTypedPdcTag(pdc, key);
            if (val != null) {
                result.put(key.namespace() + ":" + key.getKey(), val);
            }
        }
        return result;
    }

    /**
     * Reads a single typed PDC entry from {@code pdc}, returning {@code null} if not a supported primitive type.
     */
    public static PdcTagValue readTypedPdcTag(PersistentDataContainer pdc, NamespacedKey key) {
        if (pdc == null || key == null) {
            return null;
        }
        String strVal = safeGetPdc(pdc, key, PersistentDataType.STRING);
        if (strVal != null) {
            return PdcTagValue.ofString(strVal);
        }
        Integer intVal = safeGetPdc(pdc, key, PersistentDataType.INTEGER);
        if (intVal != null) {
            return PdcTagValue.ofInt(intVal);
        }
        Long longVal = safeGetPdc(pdc, key, PersistentDataType.LONG);
        if (longVal != null) {
            return PdcTagValue.ofLong(longVal);
        }
        Double dblVal = safeGetPdc(pdc, key, PersistentDataType.DOUBLE);
        if (dblVal != null) {
            return PdcTagValue.ofDouble(dblVal);
        }
        Float fltVal = safeGetPdc(pdc, key, PersistentDataType.FLOAT);
        if (fltVal != null) {
            return PdcTagValue.ofFloat(fltVal);
        }
        Byte byteVal = safeGetPdc(pdc, key, PersistentDataType.BYTE);
        if (byteVal != null) {
            return PdcTagValue.ofByte(byteVal);
        }
        Boolean boolVal = safeGetPdc(pdc, key, PersistentDataType.BOOLEAN);
        if (boolVal != null) {
            return PdcTagValue.ofBoolean(boolVal);
        }
        return null;
    }

    private static <P, C> C safeGetPdc(PersistentDataContainer pdc, NamespacedKey key, PersistentDataType<P, C> type) {
        try {
            return pdc.get(key, type);
        } catch (IllegalArgumentException | ClassCastException ignored) {
            return null;
        }
    }

    /**
     * Writes a typed {@link PdcTagValue} onto {@code pdc} using its matching Bukkit {@link PersistentDataType}.
     */
    public static void writeTypedPdcTag(PersistentDataContainer pdc, NamespacedKey key, PdcTagValue tagValue) {
        if (pdc == null || key == null || tagValue == null) {
            return;
        }
        switch (tagValue.type()) {
            case STRING -> pdc.set(key, PersistentDataType.STRING, tagValue.asString());
            case INTEGER -> pdc.set(key, PersistentDataType.INTEGER, tagValue.asInt());
            case LONG -> pdc.set(key, PersistentDataType.LONG, tagValue.asLong());
            case DOUBLE -> pdc.set(key, PersistentDataType.DOUBLE, tagValue.asDouble());
            case FLOAT -> pdc.set(key, PersistentDataType.FLOAT, ((Number) tagValue.value()).floatValue());
            case BYTE -> pdc.set(key, PersistentDataType.BYTE, ((Number) tagValue.value()).byteValue());
            case BOOLEAN -> pdc.set(key, PersistentDataType.BOOLEAN, tagValue.asBoolean());
        }
    }

    private Material resolveMaterial(String rawMaterial) {
        if (rawMaterial == null || rawMaterial.isBlank()) {
            return Material.BARRIER;
        }
        String normalized = rawMaterial.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("MINECRAFT:")) {
            normalized = normalized.substring("MINECRAFT:".length());
        }
        Material mat = Material.matchMaterial(normalized);
        if (mat == null) {
            logger.warn(LogChannel.CORE, "Unknown material '" + rawMaterial + "' in ItemDefinition, falling back to BARRIER.");
            return Material.BARRIER;
        }
        return mat;
    }

    public NamespacedKey parseOrMakeKey(String keyStr) {
        if (keyStr.contains(":")) {
            String[] parts = keyStr.split(":", 2);
            return new NamespacedKey(parts[0], parts[1]);
        }
        return new NamespacedKey("croppy", keyStr);
    }

    /**
     * Applies Paper's native {@code MAX_STACK_SIZE} Data Component (clamped to {@code [1, 99]}) to the stack.
     */
    public void applyMaxStackSizeComponent(ItemStack item, int maxStackSize) {
        if (item == null) {
            return;
        }
        int clamped = Math.max(1, Math.min(99, maxStackSize));
        try {
            item.setData(DataComponentTypes.MAX_STACK_SIZE, clamped);
        } catch (Throwable t) {
            logger.debug(LogChannel.CORE, () ->
                    "Skipped MAX_STACK_SIZE DataComponent application: " + t.getMessage());
        }
    }

    /**
     * Returns whether native vanilla FOOD/CONSUMABLE Data Components should be stripped for
     * {@code definition} under the active {@link VanillaInteractionPolicy}.
     */
    public boolean shouldStripUndeclaredConsumable(ItemDefinition definition) {
        return definition != null
                && definition.getConsumableProperties().isEmpty()
                && vanillaInteractionPolicy.isBlocked(definition, VanillaInteractionType.UNDECLARED_CONSUME);
    }

    /**
     * Strips native vanilla FOOD and CONSUMABLE Data Components from a non-consumable custom item
     * so clients do not initiate vanilla eating/drinking animations.
     */
    public void stripUndeclaredConsumableDataComponents(ItemStack item, Key itemKey) {
        if (item == null) {
            return;
        }
        try {
            item.unsetData(DataComponentTypes.FOOD);
            item.unsetData(DataComponentTypes.CONSUMABLE);
        } catch (Throwable t) {
            logger.debug(LogChannel.CORE, () ->
                    "Skipped stripping FOOD/CONSUMABLE DataComponents for " + itemKey + ": " + t.getMessage());
        }
    }

    /**
     * Applies native Paper 1.21.8 FOOD, CONSUMABLE (with empty vanilla consume-effects),
     * USE_REMAINDER, and USE_COOLDOWN Data Components when {@link ConsumableProperties} is present.
     */
    public void applyConsumableDataComponents(ItemStack item, ItemDefinition definition, int quality) {
        if (item == null || definition == null || definition.getConsumableProperties().isEmpty()) {
            return;
        }
        applyConsumableDataComponents(item, definition.getConsumableProperties().get(), definition.key(), quality);
    }

    /**
     * Applies native Paper 1.21.8 FOOD, CONSUMABLE (with empty vanilla consume-effects),
     * USE_REMAINDER, and USE_COOLDOWN Data Components from explicit {@link ConsumableProperties}.
     */
    public void applyConsumableDataComponents(
            ItemStack item,
            ConsumableProperties props,
            Key fallbackCooldownGroup,
            int quality
    ) {
        if (item == null || props == null) {
            return;
        }
        int normalizedQuality = Math.max(0, Math.min(3, quality));
        try {
            if (props.getFood().isPresent()) {
                FoodProperties fp = props.getFood().get();
                int scaledHunger = Math.max(0, Math.min(20, fp.qualityScaling().scaleHunger(fp.hunger(), normalizedQuality)));
                float scaledSat = Math.max(0.0f, fp.qualityScaling().scaleSaturation(fp.saturation(), normalizedQuality));
                item.setData(DataComponentTypes.FOOD, io.papermc.paper.datacomponent.item.FoodProperties.food()
                        .nutrition(scaledHunger)
                        .saturation(scaledSat)
                        .canAlwaysEat(fp.canAlwaysEat())
                        .build());
            }

            Consumable.Builder consumableBuilder = Consumable.consumable()
                    .consumeSeconds(props.consumeSeconds())
                    .animation(mapAnimation(props.animation()))
                    .hasConsumeParticles(props.hasConsumeParticles()); // Keep vanilla consume-effects empty; Croppy handles effects server-side

            if (props.getSound().isPresent()) {
                Key soundKey = props.getSound().get();
                consumableBuilder.sound(net.kyori.adventure.key.Key.key(soundKey.namespace(), soundKey.value()));
            }
            item.setData(DataComponentTypes.CONSUMABLE, consumableBuilder.build());

            if (props.getRemainderItemKey().isPresent()) {
                resolveItemStack(props.getRemainderItemKey().get().asString(), 1).ifPresent(rem ->
                        item.setData(DataComponentTypes.USE_REMAINDER, UseRemainder.useRemainder(rem)));
            }

            if (props.getCooldown().isPresent()) {
                ConsumeCooldown cd = props.getCooldown().get();
                Key groupKey = cd.getGroup().orElse(fallbackCooldownGroup);
                if (groupKey != null) {
                    item.setData(DataComponentTypes.USE_COOLDOWN,
                            UseCooldown.useCooldown(cd.seconds())
                                    .cooldownGroup(net.kyori.adventure.key.Key.key(groupKey.namespace(), groupKey.value()))
                                    .build());
                }
            }
        } catch (Throwable t) {
            logger.debug(LogChannel.CORE, () ->
                    "Skipped DataComponent application for " + fallbackCooldownGroup + ": " + t.getMessage());
        }
    }

    /**
     * Formats optional MiniMessage auto-lore summary lines for consumable items.
     */
    public List<String> formatConsumableAutoLore(ConsumableProperties props, int quality) {
        if (props == null) {
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        if (props.getFood().isPresent()) {
            FoodProperties fp = props.getFood().get();
            int hunger = fp.qualityScaling().scaleHunger(fp.hunger(), quality);
            float sat = fp.qualityScaling().scaleSaturation(fp.saturation(), quality);
            String formatted = null;
            if (messageService != null) {
                LocaleRef defaultLocale = messageService.getCatalog().getDefaultLocale();
                Optional<String> tpl = messageService.getCatalog().getTemplate(
                        defaultLocale, MessageKey.of("item.auto-lore.nutrition"));
                if (tpl.isPresent()) {
                    formatted = tpl.get()
                            .replace("<hunger>", Integer.toString(hunger))
                            .replace("<saturation>", String.format(Locale.ROOT, "%.1f", sat));
                }
            }
            if (formatted == null) {
                formatted = String.format(Locale.ROOT,
                        "<gray>Nutrition:</gray> <gold>%d</gold> <gray>| Saturation:</gray> <yellow>%.1f</yellow>",
                        hunger, sat);
            }
            lines.add(formatted);
        }
        for (ConsumeEffectSpec eff : props.effects()) {
            if (quality >= eff.minQuality()) {
                String effName = eff.type().value().replace('_', ' ');
                if (messageService != null) {
                    LocaleRef defaultLocale = messageService.getCatalog().getDefaultLocale();
                    Optional<String> effOverride = messageService.getCatalog().getTemplate(
                            defaultLocale, MessageKey.of(eff.type().namespace(), "content.effect." + eff.type().value() + ".name"));
                    if (effOverride.isPresent()) {
                        effName = effOverride.get();
                    }
                }
                lines.add("<dark_gray>• " + effName + "</dark_gray>");
            }
        }
        return lines;
    }

    static ItemUseAnimation mapAnimation(UseAnimation animation) {
        if (animation == null) {
            return ItemUseAnimation.EAT;
        }
        return switch (animation) {
            case NONE -> ItemUseAnimation.NONE;
            case EAT -> ItemUseAnimation.EAT;
            case DRINK -> ItemUseAnimation.DRINK;
            case BLOCK -> ItemUseAnimation.BLOCK;
            case BOW -> ItemUseAnimation.BOW;
            case SPEAR -> ItemUseAnimation.SPEAR;
            case CROSSBOW -> ItemUseAnimation.CROSSBOW;
            case SPYGLASS -> ItemUseAnimation.SPYGLASS;
            case TOOT_HORN -> ItemUseAnimation.TOOT_HORN;
            case BRUSH -> ItemUseAnimation.BRUSH;
            case BUNDLE -> ItemUseAnimation.BUNDLE;
        };
    }
}
