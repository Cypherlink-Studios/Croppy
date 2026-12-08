package dev.darkblade.croppy.platform.paper.menu;

import dev.darkblade.croppy.api.crafting.CraftingRecipe;
import dev.darkblade.croppy.api.crafting.CraftingRecipeRegistry;
import dev.darkblade.croppy.api.crafting.CraftingType;
import dev.darkblade.croppy.api.crafting.IngredientChoice;
import dev.darkblade.croppy.api.expression.EvaluationContext;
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
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Controller managing the always-visible 3x3 Crafting Recipe browser ({@code croppy:crafting_menu}),
 * supporting dynamic category tabs, horizontal category pagination, recipe pagination, and text search.
 */
public class CraftingMenuController {

    public static final Key CRAFTING_MENU_KEY = Key.of("croppy", "crafting_menu");
    public static final String ALL_CATEGORY = "all";
    public static final NamespacedKey CRAFTING_RECIPE_KEY = new NamespacedKey("croppy", "crafting_recipe_key");
    public static final NamespacedKey CRAFTING_CATEGORY_KEY = new NamespacedKey("croppy", "crafting_category");

    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private final MenuRegistry menuRegistry;
    private final CraftingRecipeRegistry craftingRecipeRegistry;
    private final ItemFactory itemFactory;
    private final PaperMenuRenderer renderer;
    private final PaperMessageService messageService;
    private final Map<UUID, CraftingSession> sessions = new ConcurrentHashMap<>();

    public CraftingMenuController(
            MenuRegistry menuRegistry,
            CraftingRecipeRegistry craftingRecipeRegistry,
            ItemFactory itemFactory,
            PaperMenuRenderer renderer,
            PaperMessageService messageService
    ) {
        this.menuRegistry = Objects.requireNonNull(menuRegistry, "menuRegistry cannot be null");
        this.craftingRecipeRegistry = Objects.requireNonNull(craftingRecipeRegistry, "craftingRecipeRegistry cannot be null");
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory cannot be null");
        this.renderer = Objects.requireNonNull(renderer, "renderer cannot be null");
        this.messageService = messageService;
    }

    public void openBrowser(Player player) {
        openBrowser(player, ALL_CATEGORY, 1, 1, null);
    }

    public void openBrowser(Player player, String category, int page, int categoryPage, String searchQuery) {
        Objects.requireNonNull(player, "player cannot be null");
        Optional<MenuDefinition> menuOpt = menuRegistry.get(CRAFTING_MENU_KEY);
        if (menuOpt.isEmpty()) {
            if (messageService != null) {
                messageService.sendPrefixedMessage(player, "compendium.missing-config");
            } else {
                player.sendMessage(miniMessage.deserialize("<red>Crafting compendium menu configuration is missing.</red>"));
            }
            return;
        }

        MenuDefinition menuDef = menuOpt.get();
        String activeCategory = normalizeCategory(category);
        List<String> availableCategories = resolveAvailableCategories();
        if (!availableCategories.contains(activeCategory)) {
            activeCategory = ALL_CATEGORY;
        }

        List<CraftingRecipe> filtered = filterRecipes(activeCategory, searchQuery, player);

        List<Integer> recipeSlots = menuDef.getSlotIndicesForSymbol('R');
        int pageSize = Math.max(1, recipeSlots.size());
        int maxPage = Math.max(1, (int) Math.ceil((double) filtered.size() / pageSize));
        int currentPage = Math.max(1, Math.min(page, maxPage));

        List<Integer> catSlots = menuDef.getSlotIndicesForSymbol('C');
        int catPageSize = Math.max(1, catSlots.size());
        int maxCatPage = Math.max(1, (int) Math.ceil((double) availableCategories.size() / catPageSize));
        int currentCatPage = Math.max(1, Math.min(categoryPage, maxCatPage));

        CraftingSession session = new CraftingSession(activeCategory, currentPage, currentCatPage, searchQuery);
        sessions.put(player.getUniqueId(), session);

        String categoryLabel = resolveCategoryLabel(player, activeCategory);
        EvaluationContext context = EvaluationContext.empty()
                .with("player", player)
                .with("category", categoryLabel)
                .with("page", currentPage)
                .with("max_page", maxPage)
                .with("total", filtered.size());

        PaperMenuHolder holder = new PaperMenuHolder(menuDef, null, context);
        Inventory inv = renderer.createInventory(holder);

        // 1. Populate dynamic category tabs
        int catStart = (currentCatPage - 1) * catPageSize;
        for (int i = 0; i < catSlots.size(); i++) {
            int idx = catStart + i;
            if (idx < availableCategories.size()) {
                String cat = availableCategories.get(idx);
                inv.setItem(catSlots.get(i), renderCategoryTab(player, cat, cat.equals(activeCategory)));
            }
        }

        // Hide category scroll arrows when all categories fit on one row
        if (maxCatPage <= 1) {
            ItemStack filler = createBorderPane();
            for (int slot : menuDef.getSlotIndicesForSymbol('[')) {
                inv.setItem(slot, filler);
            }
            for (int slot : menuDef.getSlotIndicesForSymbol(']')) {
                inv.setItem(slot, filler);
            }
        }

        // 2. Populate recipe cards
        int start = (currentPage - 1) * pageSize;
        for (int i = 0; i < recipeSlots.size(); i++) {
            int idx = start + i;
            if (idx < filtered.size()) {
                inv.setItem(recipeSlots.get(i), renderRecipeCard(player, filtered.get(idx)));
            } else {
                inv.setItem(recipeSlots.get(i), null);
            }
        }

        player.openInventory(inv);
    }

    public void reopenCurrent(Player player) {
        CraftingSession session = sessions.getOrDefault(
                player.getUniqueId(),
                new CraftingSession(ALL_CATEGORY, 1, 1, null));
        openBrowser(player, session.category(), session.page(), session.categoryPage(), session.searchQuery());
    }

    public void nextPage(Player player) {
        CraftingSession s = sessions.getOrDefault(player.getUniqueId(), new CraftingSession(ALL_CATEGORY, 1, 1, null));
        openBrowser(player, s.category(), s.page() + 1, s.categoryPage(), s.searchQuery());
    }

    public void prevPage(Player player) {
        CraftingSession s = sessions.getOrDefault(player.getUniqueId(), new CraftingSession(ALL_CATEGORY, 1, 1, null));
        openBrowser(player, s.category(), Math.max(1, s.page() - 1), s.categoryPage(), s.searchQuery());
    }

    public void nextCategoryPage(Player player) {
        CraftingSession s = sessions.getOrDefault(player.getUniqueId(), new CraftingSession(ALL_CATEGORY, 1, 1, null));
        openBrowser(player, s.category(), s.page(), s.categoryPage() + 1, s.searchQuery());
    }

    public void prevCategoryPage(Player player) {
        CraftingSession s = sessions.getOrDefault(player.getUniqueId(), new CraftingSession(ALL_CATEGORY, 1, 1, null));
        openBrowser(player, s.category(), s.page(), Math.max(1, s.categoryPage() - 1), s.searchQuery());
    }

    public void setCategory(Player player, String category) {
        CraftingSession s = sessions.getOrDefault(player.getUniqueId(), new CraftingSession(ALL_CATEGORY, 1, 1, null));
        openBrowser(player, category, 1, s.categoryPage(), s.searchQuery());
    }

    public void setSearchQuery(Player player, String query) {
        CraftingSession s = sessions.getOrDefault(player.getUniqueId(), new CraftingSession(ALL_CATEGORY, 1, 1, null));
        openBrowser(player, s.category(), 1, s.categoryPage(), (query == null || query.isBlank()) ? null : query.trim());
    }

    public void clearFilters(Player player) {
        openBrowser(player, ALL_CATEGORY, 1, 1, null);
    }

    public Optional<CraftingSession> getSession(UUID playerId) {
        return Optional.ofNullable(sessions.get(playerId));
    }

    public void clearSession(UUID playerId) {
        if (playerId != null) {
            sessions.remove(playerId);
        }
    }

    public List<String> resolveAvailableCategories() {
        Set<String> cats = new LinkedHashSet<>();
        cats.add(ALL_CATEGORY);
        craftingRecipeRegistry.values().stream()
                .map(r -> normalizeCategory(r.category()))
                .filter(c -> !c.equals(ALL_CATEGORY))
                .sorted()
                .forEach(cats::add);
        return List.copyOf(cats);
    }

    List<CraftingRecipe> filterRecipes(String category, String searchQuery, Player player) {
        String normCat = normalizeCategory(category);
        String needle = (searchQuery == null || searchQuery.isBlank()) ? null : searchQuery.trim().toLowerCase(Locale.ROOT);

        return craftingRecipeRegistry.values().stream()
                .filter(r -> ALL_CATEGORY.equals(normCat) || normalizeCategory(r.category()).equals(normCat))
                .filter(r -> needle == null || matchesSearch(r, needle, player))
                .sorted(Comparator.comparing(CraftingRecipe::getKey))
                .toList();
    }

    private boolean matchesSearch(CraftingRecipe recipe, String needle, Player player) {
        if (recipe.key().asString().toLowerCase(Locale.ROOT).contains(needle)
                || recipe.resultItemKey().asString().toLowerCase(Locale.ROOT).contains(needle)
                || recipe.group().toLowerCase(Locale.ROOT).contains(needle)) {
            return true;
        }
        if (messageService != null && player != null && itemFactory.getItemRegistry() != null) {
            Optional<dev.darkblade.croppy.api.item.ItemDefinition> def = itemFactory.getItemRegistry().get(recipe.resultItemKey());
            if (def.isPresent()) {
                String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                        .serialize(messageService.resolveItemDisplayName(player, def.get())).toLowerCase(Locale.ROOT);
                if (plain.contains(needle)) {
                    return true;
                }
            }
        }
        for (IngredientChoice choice : recipe.shapedIngredients().values()) {
            if (choice.identifier().toLowerCase(Locale.ROOT).contains(needle)) {
                return true;
            }
        }
        for (IngredientChoice choice : recipe.shapelessIngredients()) {
            if (choice.identifier().toLowerCase(Locale.ROOT).contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private ItemStack renderCategoryTab(Player player, String category, boolean active) {
        Material iconMat = switch (category) {
            case ALL_CATEGORY -> Material.CRAFTING_TABLE;
            case "equipment" -> Material.IRON_HOE;
            case "building" -> Material.BRICKS;
            case "redstone" -> Material.REDSTONE;
            default -> Material.CHEST;
        };
        ItemStack stack = new ItemStack(iconMat);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        String label = resolveCategoryLabel(player, category);
        Component title = Component.text(label, active ? NamedTextColor.GOLD : NamedTextColor.YELLOW)
                .decoration(TextDecoration.BOLD, active)
                .decoration(TextDecoration.ITALIC, false);
        meta.displayName(title);

        List<Component> lore = new ArrayList<>();
        if (active) {
            lore.addAll(renderLinesOrFallback(player, "compendium.gui.category-active", "<green>✔ Active filter</green>"));
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        } else {
            lore.addAll(renderLinesOrFallback(player, "compendium.gui.category-click", "<gray>Click to filter by this category.</gray>"));
        }
        meta.lore(lore);
        meta.getPersistentDataContainer().set(CRAFTING_CATEGORY_KEY, PersistentDataType.STRING, category);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack renderRecipeCard(Player player, CraftingRecipe recipe) {
        ItemStack stack = createOutputItemStack(recipe);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }

        List<Component> lore = new ArrayList<>();
        String typeKey = recipe.type() == CraftingType.SHAPED
                ? "compendium.crafting.type-shaped"
                : "compendium.crafting.type-shapeless";
        String typeFallback = recipe.type() == CraftingType.SHAPED
                ? "<gray>Type: <aqua>Shaped (3x3)</aqua></gray>"
                : "<gray>Type: <light_purple>Shapeless</light_purple></gray>";
        lore.addAll(renderLinesOrFallback(player, typeKey, typeFallback));

        String catLabel = resolveCategoryLabel(player, normalizeCategory(recipe.category()));
        lore.addAll(renderLinesWithArg(player, "compendium.crafting.category-line",
                "<gray>Category: <yellow>" + catLabel + "</yellow></gray>", "category", catLabel));

        if (recipe.resultAmount() > 1) {
            lore.addAll(renderLinesWithArg(player, "compendium.crafting.yield-line",
                    "<gray>Yields: <green>x" + recipe.resultAmount() + "</green></gray>", "amount", recipe.resultAmount()));
        }

        lore.add(Component.empty());
        lore.addAll(renderLinesOrFallback(player, "compendium.crafting.click-view", "<yellow>▶ Click to view 3x3 pattern</yellow>"));

        meta.lore(lore);
        meta.getPersistentDataContainer().set(CRAFTING_RECIPE_KEY, PersistentDataType.STRING, recipe.key().asString());
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack createOutputItemStack(CraftingRecipe recipe) {
        ItemRegistry itemRegistry = itemFactory.getItemRegistry();
        int amt = Math.max(1, Math.min(64, recipe.resultAmount()));
        if (itemRegistry != null && itemRegistry.contains(recipe.resultItemKey())) {
            return itemFactory.createBukkitItem(StoredItem.of(recipe.resultItemKey(), amt));
        }
        Material mat = Material.matchMaterial(recipe.resultItemKey().value().toUpperCase(Locale.ROOT));
        return new ItemStack(mat != null ? mat : Material.PAPER, amt);
    }

    String resolveCategoryLabel(Player player, String normalizedCategory) {
        if (messageService != null) {
            Optional<Component> localized = messageService.renderIfPresent(player, "compendium.crafting.category." + normalizedCategory);
            if (localized.isPresent()) {
                return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(localized.get());
            }
        }
        return PaperMessageService.humanizeKey(normalizedCategory);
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

    public static String normalizeCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            return ALL_CATEGORY;
        }
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    public record CraftingSession(String category, int page, int categoryPage, String searchQuery) {
    }
}
