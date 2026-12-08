package dev.darkblade.croppy.platform.paper.menu;

import dev.darkblade.croppy.api.expression.EvaluationContext;
import dev.darkblade.croppy.api.guide.GuideDefinition;
import dev.darkblade.croppy.api.guide.GuideRegistry;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemRegistry;
import dev.darkblade.croppy.api.menu.MenuDefinition;
import dev.darkblade.croppy.api.menu.MenuRegistry;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Controller managing the categorized Guides & Tutorials index GUI ({@code croppy:guide_menu})
 * that opens native Written Books via {@link GuideBookRenderer}.
 */
public class GuideMenuController {

    public static final Key GUIDE_MENU_KEY = Key.of("croppy", "guide_menu");
    public static final Key ALL_CATEGORY_KEY = Key.of("croppy", "all");
    public static final NamespacedKey GUIDE_KEY = new NamespacedKey("croppy", "guide_key");
    public static final NamespacedKey GUIDE_CATEGORY_KEY = new NamespacedKey("croppy", "guide_category");

    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private final MenuRegistry menuRegistry;
    private final GuideRegistry guideRegistry;
    private final ItemFactory itemFactory;
    private final PaperMenuRenderer renderer;
    private final PaperMessageService messageService;
    private final GuideBookRenderer bookRenderer;
    private final Map<UUID, GuideSession> sessions = new ConcurrentHashMap<>();

    public GuideMenuController(
            MenuRegistry menuRegistry,
            GuideRegistry guideRegistry,
            ItemFactory itemFactory,
            PaperMenuRenderer renderer,
            PaperMessageService messageService,
            GuideBookRenderer bookRenderer
    ) {
        this.menuRegistry = Objects.requireNonNull(menuRegistry, "menuRegistry cannot be null");
        this.guideRegistry = Objects.requireNonNull(guideRegistry, "guideRegistry cannot be null");
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory cannot be null");
        this.renderer = Objects.requireNonNull(renderer, "renderer cannot be null");
        this.messageService = messageService;
        this.bookRenderer = Objects.requireNonNull(bookRenderer, "bookRenderer cannot be null");
    }

    public void openIndex(Player player) {
        openIndex(player, ALL_CATEGORY_KEY, 1, 1);
    }

    public void openIndex(Player player, Key categoryKey, int page, int categoryPage) {
        Objects.requireNonNull(player, "player cannot be null");
        Optional<MenuDefinition> menuOpt = menuRegistry.get(GUIDE_MENU_KEY);
        if (menuOpt.isEmpty()) {
            if (messageService != null) {
                messageService.sendPrefixedMessage(player, "compendium.missing-config");
            } else {
                player.sendMessage(miniMessage.deserialize("<red>Guide menu configuration is missing.</red>"));
            }
            return;
        }

        MenuDefinition menuDef = menuOpt.get();
        List<Key> categories = resolveAvailableCategories();
        Key activeCategory = (categoryKey != null && categories.contains(categoryKey))
                ? categoryKey
                : ALL_CATEGORY_KEY;

        List<GuideDefinition> guides = ALL_CATEGORY_KEY.equals(activeCategory)
                ? guideRegistry.getOrdered()
                : guideRegistry.getByCategory(activeCategory);

        List<Integer> guideSlots = menuDef.getSlotIndicesForSymbol('G');
        int pageSize = Math.max(1, guideSlots.size());
        int maxPage = Math.max(1, (int) Math.ceil((double) guides.size() / pageSize));
        int currentPage = Math.max(1, Math.min(page, maxPage));

        List<Integer> catSlots = menuDef.getSlotIndicesForSymbol('C');
        int catPageSize = Math.max(1, catSlots.size());
        int maxCatPage = Math.max(1, (int) Math.ceil((double) categories.size() / catPageSize));
        int currentCatPage = Math.max(1, Math.min(categoryPage, maxCatPage));

        sessions.put(player.getUniqueId(), new GuideSession(activeCategory, currentPage, currentCatPage));

        String categoryLabel = resolveCategoryLabel(player, activeCategory);
        EvaluationContext context = EvaluationContext.empty()
                .with("player", player)
                .with("category", categoryLabel)
                .with("page", currentPage)
                .with("max_page", maxPage)
                .with("total", guides.size());

        PaperMenuHolder holder = new PaperMenuHolder(menuDef, null, context);
        Inventory inv = renderer.createInventory(holder);

        // 1. Populate category tabs
        Map<Key, Key> firstIconByCategory = collectCategoryIcons();
        int catStart = (currentCatPage - 1) * catPageSize;
        for (int i = 0; i < catSlots.size(); i++) {
            int idx = catStart + i;
            if (idx < categories.size()) {
                Key cat = categories.get(idx);
                inv.setItem(catSlots.get(i), renderCategoryTab(player, cat, cat.equals(activeCategory), firstIconByCategory.get(cat)));
            }
        }

        if (maxCatPage <= 1) {
            ItemStack filler = createBorderPane();
            for (int slot : menuDef.getSlotIndicesForSymbol('[')) {
                inv.setItem(slot, filler);
            }
            for (int slot : menuDef.getSlotIndicesForSymbol(']')) {
                inv.setItem(slot, filler);
            }
        }

        // 2. Populate chapter cards
        int start = (currentPage - 1) * pageSize;
        for (int i = 0; i < guideSlots.size(); i++) {
            int idx = start + i;
            if (idx < guides.size()) {
                inv.setItem(guideSlots.get(i), renderGuideCard(player, guides.get(idx)));
            } else {
                inv.setItem(guideSlots.get(i), null);
            }
        }

        player.openInventory(inv);
    }

    public void openGuideBook(Player player, GuideDefinition guide) {
        bookRenderer.openBook(player, guide);
    }

    public void nextPage(Player player) {
        GuideSession s = sessions.getOrDefault(player.getUniqueId(), new GuideSession(ALL_CATEGORY_KEY, 1, 1));
        openIndex(player, s.category(), s.page() + 1, s.categoryPage());
    }

    public void prevPage(Player player) {
        GuideSession s = sessions.getOrDefault(player.getUniqueId(), new GuideSession(ALL_CATEGORY_KEY, 1, 1));
        openIndex(player, s.category(), Math.max(1, s.page() - 1), s.categoryPage());
    }

    public void nextCategoryPage(Player player) {
        GuideSession s = sessions.getOrDefault(player.getUniqueId(), new GuideSession(ALL_CATEGORY_KEY, 1, 1));
        openIndex(player, s.category(), s.page(), s.categoryPage() + 1);
    }

    public void prevCategoryPage(Player player) {
        GuideSession s = sessions.getOrDefault(player.getUniqueId(), new GuideSession(ALL_CATEGORY_KEY, 1, 1));
        openIndex(player, s.category(), s.page(), Math.max(1, s.categoryPage() - 1));
    }

    public void setCategory(Player player, Key categoryKey) {
        GuideSession s = sessions.getOrDefault(player.getUniqueId(), new GuideSession(ALL_CATEGORY_KEY, 1, 1));
        openIndex(player, categoryKey, 1, s.categoryPage());
    }

    public void clearSession(UUID playerId) {
        if (playerId != null) {
            sessions.remove(playerId);
        }
    }

    public List<Key> resolveAvailableCategories() {
        List<Key> categories = new ArrayList<>();
        categories.add(ALL_CATEGORY_KEY);
        for (GuideDefinition guide : guideRegistry.getOrdered()) {
            if (!ALL_CATEGORY_KEY.equals(guide.category()) && !categories.contains(guide.category())) {
                categories.add(guide.category());
            }
        }
        return List.copyOf(categories);
    }

    /**
     * Resolves a guide by exact namespaced key or short value name.
     */
    public Optional<GuideDefinition> findGuide(String rawIdentifier) {
        if (rawIdentifier == null || rawIdentifier.isBlank()) {
            return Optional.empty();
        }
        String trimmed = rawIdentifier.trim();
        try {
            Key parsed = trimmed.contains(":") ? Key.parse(trimmed) : Key.of(Key.DEFAULT_NAMESPACE, trimmed);
            Optional<GuideDefinition> exact = guideRegistry.get(parsed);
            if (exact.isPresent()) {
                return exact;
            }
        } catch (IllegalArgumentException ignored) {
        }
        return guideRegistry.getOrdered().stream()
                .filter(g -> g.key().value().equalsIgnoreCase(trimmed) || g.key().asString().equalsIgnoreCase(trimmed))
                .findFirst();
    }

    private Map<Key, Key> collectCategoryIcons() {
        Map<Key, Key> icons = new LinkedHashMap<>();
        for (GuideDefinition guide : guideRegistry.getOrdered()) {
            icons.putIfAbsent(guide.category(), guide.icon());
        }
        return icons;
    }

    private ItemStack renderCategoryTab(Player player, Key category, boolean active, Key fallbackIconKey) {
        ItemStack stack = ALL_CATEGORY_KEY.equals(category)
                ? new ItemStack(Material.WRITABLE_BOOK)
                : createIconStack(fallbackIconKey, Material.BOOK);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }

        String label = resolveCategoryLabel(player, category);
        meta.displayName(Component.text(label, active ? NamedTextColor.GOLD : NamedTextColor.YELLOW)
                .decoration(TextDecoration.BOLD, active)
                .decoration(TextDecoration.ITALIC, false));

        List<Component> lore = new ArrayList<>();
        if (active) {
            lore.addAll(renderLinesOrFallback(player, "compendium.gui.category-active", "<green>✔ Active filter</green>"));
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        } else {
            lore.addAll(renderLinesOrFallback(player, "compendium.gui.category-click", "<gray>Click to filter by this category.</gray>"));
        }
        meta.lore(lore);
        meta.getPersistentDataContainer().set(GUIDE_CATEGORY_KEY, PersistentDataType.STRING, category.asString());
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack renderGuideCard(Player player, GuideDefinition guide) {
        ItemStack stack = createIconStack(guide.icon(), Material.WRITABLE_BOOK);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }

        LocaleRef locale = messageService != null ? messageService.resolveLocale(player) : LocaleRef.EN_US;
        String ns = guide.key().namespace();

        String resolvedTitle = messageService != null
                ? messageService.resolveInline(locale, ns, guide.title())
                : guide.title();
        Component titleComp = (messageService != null
                ? messageService.deserialize(player, ns, resolvedTitle)
                : miniMessage.deserialize(resolvedTitle))
                .decoration(TextDecoration.ITALIC, false);
        meta.displayName(titleComp);

        List<Component> lore = new ArrayList<>();
        if (!guide.subtitle().isBlank()) {
            List<String> resolvedSubLines = messageService != null
                    ? messageService.resolveInlineLines(locale, ns, List.of(guide.subtitle()))
                    : List.of(guide.subtitle().split("\n", -1));
            for (String subLine : resolvedSubLines) {
                for (String splitLine : subLine.split("\n", -1)) {
                    lore.add((messageService != null
                            ? messageService.deserialize(player, ns, splitLine)
                            : miniMessage.deserialize(splitLine))
                            .decoration(TextDecoration.ITALIC, false));
                }
            }
        }

        String catLabel = resolveCategoryLabel(player, guide.category());
        lore.addAll(renderLinesWithArg(player, "compendium.guide.category-line",
                "<gray>Category: <yellow>" + catLabel + "</yellow></gray>", "category", catLabel));
        lore.addAll(renderLinesWithArg(player, "compendium.guide.pages-line",
                "<gray>Pages: <aqua>" + guide.pages().size() + "</aqua></gray>", "pages", guide.pages().size()));
        lore.add(Component.empty());
        lore.addAll(renderLinesOrFallback(player, "compendium.guide.click-read", "<green>▶ Click to open book</green>"));

        meta.lore(lore);
        meta.getPersistentDataContainer().set(GUIDE_KEY, PersistentDataType.STRING, guide.key().asString());
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack createIconStack(Key iconKey, Material fallback) {
        if (iconKey == null) {
            return new ItemStack(fallback);
        }
        ItemRegistry itemRegistry = itemFactory.getItemRegistry();
        if (itemRegistry != null && itemRegistry.contains(iconKey)) {
            return itemFactory.createBukkitItem(StoredItem.of(iconKey, 1));
        }
        if ("minecraft".equalsIgnoreCase(iconKey.namespace())) {
            Material mat = Material.matchMaterial(iconKey.value().toUpperCase(Locale.ROOT));
            if (mat != null && mat != Material.AIR) {
                return new ItemStack(mat);
            }
        }
        return new ItemStack(fallback);
    }

    String resolveCategoryLabel(Player player, Key categoryKey) {
        if (ALL_CATEGORY_KEY.equals(categoryKey)) {
            return PlainTextComponentSerializer.plainText().serialize(
                    renderOrFallback(player, "compendium.guide.category.all", "All Guides"));
        }
        if (messageService != null) {
            LocaleRef locale = messageService.resolveLocale(player);
            dev.darkblade.croppy.api.i18n.MessageKey nsKey = dev.darkblade.croppy.api.i18n.MessageKey.of(
                    categoryKey.namespace(), "content.guide_category." + categoryKey.value() + ".name");
            if (messageService.getCatalog().getTemplate(locale, nsKey).isPresent()) {
                return PlainTextComponentSerializer.plainText().serialize(messageService.render(player, nsKey));
            }
            Optional<Component> coreOverride = messageService.renderIfPresent(
                    player, "compendium.guide.category." + categoryKey.value());
            if (coreOverride.isPresent()) {
                return PlainTextComponentSerializer.plainText().serialize(coreOverride.get());
            }
            Optional<Component> coreContent = messageService.renderIfPresent(
                    player, "content.guide_category." + categoryKey.value() + ".name");
            if (coreContent.isPresent()) {
                return PlainTextComponentSerializer.plainText().serialize(coreContent.get());
            }
        }
        return PaperMessageService.humanizeKey(categoryKey.value());
    }

    private ItemStack createBorderPane() {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(" "));
            pane.setItemMeta(meta);
        }
        return pane;
    }

    private Component renderOrFallback(Player player, String key, String fallbackMiniMessage) {
        if (messageService != null) {
            Optional<Component> present = messageService.renderIfPresent(player, key);
            if (present.isPresent()) {
                return present.get().decoration(TextDecoration.ITALIC, false);
            }
        }
        return miniMessage.deserialize(fallbackMiniMessage).decoration(TextDecoration.ITALIC, false);
    }

    private List<Component> renderLinesOrFallback(Player player, String key, String fallbackMiniMessage) {
        if (messageService != null) {
            Optional<List<Component>> present = messageService.renderLinesIfPresent(player, key);
            if (present.isPresent()) {
                return present.get().stream().map(c -> c.decoration(TextDecoration.ITALIC, false)).toList();
            }
        }
        return List.of(miniMessage.deserialize(fallbackMiniMessage).decoration(TextDecoration.ITALIC, false));
    }

    private List<Component> renderLinesWithArg(Player player, String key, String fallbackMiniMessage, String argName, Object argValue) {
        if (messageService != null) {
            Optional<List<Component>> present = messageService.renderLinesIfPresent(player, key, argName, argValue);
            if (present.isPresent()) {
                return present.get().stream().map(c -> c.decoration(TextDecoration.ITALIC, false)).toList();
            }
        }
        return List.of(miniMessage.deserialize(fallbackMiniMessage).decoration(TextDecoration.ITALIC, false));
    }

    public record GuideSession(Key category, int page, int categoryPage) {
    }
}
