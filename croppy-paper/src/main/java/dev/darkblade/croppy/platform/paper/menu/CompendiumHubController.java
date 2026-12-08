package dev.darkblade.croppy.platform.paper.menu;

import dev.darkblade.croppy.api.crafting.CraftingRecipeRegistry;
import dev.darkblade.croppy.api.discovery.RecipeDiscoveryEngine;
import dev.darkblade.croppy.api.recipe.KnowledgeState;
import dev.darkblade.croppy.api.expression.EvaluationContext;
import dev.darkblade.croppy.api.guide.GuideRegistry;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemRegistry;
import dev.darkblade.croppy.api.menu.MenuDefinition;
import dev.darkblade.croppy.api.menu.MenuRegistry;
import dev.darkblade.croppy.api.recipe.RecipeDefinition;
import dev.darkblade.croppy.api.recipe.RecipeRegistry;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Controller managing the 3-card Compendium Hub menu ({@code croppy:compendium_hub_menu}),
 * connecting players to Culinary Recipes, 3x3 Crafting Recipes, and Extensible Guides & Tutorials.
 */
public class CompendiumHubController {

    public static final Key HUB_MENU_KEY = Key.of("croppy", "compendium_hub_menu");
    private static final Key COOKING_POT_ICON_KEY = Key.of("croppy", "cooking_pot");
    private static final Key RECIPE_BOOK_ICON_KEY = Key.of("croppy", "recipe_book");

    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private final MenuRegistry menuRegistry;
    private final RecipeRegistry recipeRegistry;
    private final RecipeDiscoveryEngine discoveryEngine;
    private final CraftingRecipeRegistry craftingRecipeRegistry;
    private final GuideRegistry guideRegistry;
    private final ItemFactory itemFactory;
    private final PaperMenuRenderer renderer;
    private final PaperMessageService messageService;

    public CompendiumHubController(
            MenuRegistry menuRegistry,
            RecipeRegistry recipeRegistry,
            RecipeDiscoveryEngine discoveryEngine,
            CraftingRecipeRegistry craftingRecipeRegistry,
            GuideRegistry guideRegistry,
            ItemFactory itemFactory,
            PaperMenuRenderer renderer,
            PaperMessageService messageService
    ) {
        this.menuRegistry = Objects.requireNonNull(menuRegistry, "menuRegistry cannot be null");
        this.recipeRegistry = recipeRegistry;
        this.discoveryEngine = discoveryEngine;
        this.craftingRecipeRegistry = craftingRecipeRegistry;
        this.guideRegistry = guideRegistry;
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory cannot be null");
        this.renderer = Objects.requireNonNull(renderer, "renderer cannot be null");
        this.messageService = messageService;
    }

    /**
     * Opens the 3-card Compendium Hub for the given player.
     */
    public void openHub(Player player) {
        Objects.requireNonNull(player, "player cannot be null");
        Optional<MenuDefinition> menuOpt = menuRegistry.get(HUB_MENU_KEY);
        if (menuOpt.isEmpty()) {
            if (messageService != null) {
                messageService.sendPrefixedMessage(player, "compendium.missing-config");
            } else {
                player.sendMessage(miniMessage.deserialize("<red>Compendium Hub menu configuration is missing.</red>"));
            }
            return;
        }

        MenuDefinition menuDef = menuOpt.get();
        HubCounts counts = computeCounts(player);

        EvaluationContext context = EvaluationContext.empty()
                .with("player", player)
                .with("recipes_discovered", counts.discoveredRecipes())
                .with("recipes_total", counts.totalRecipes())
                .with("crafting_total", counts.totalCraftingRecipes())
                .with("guides_total", counts.totalGuides());

        PaperMenuHolder holder = new PaperMenuHolder(menuDef, null, context);
        Inventory inv = renderer.createInventory(holder);

        List<Integer> recipeSlots = menuDef.getSlotIndicesForSymbol('R');
        if (!recipeSlots.isEmpty()) {
            inv.setItem(recipeSlots.get(0), renderRecipesCard(player, counts));
        }

        List<Integer> craftingSlots = menuDef.getSlotIndicesForSymbol('C');
        if (!craftingSlots.isEmpty()) {
            inv.setItem(craftingSlots.get(0), renderCraftingCard(player, counts));
        }

        List<Integer> guideSlots = menuDef.getSlotIndicesForSymbol('G');
        if (!guideSlots.isEmpty()) {
            inv.setItem(guideSlots.get(0), renderGuidesCard(player, counts));
        }

        player.openInventory(inv);
    }

    HubCounts computeCounts(Player player) {
        int totalRecipes = recipeRegistry != null ? recipeRegistry.size() : 0;
        int discovered = 0;
        if (recipeRegistry != null && discoveryEngine != null && player != null) {
            for (RecipeDefinition recipe : recipeRegistry.values()) {
                if (discoveryEngine.getKnowledgeState(player.getUniqueId(), recipe.key()) == KnowledgeState.DISCOVERED) {
                    discovered++;
                }
            }
        }
        int totalCrafting = craftingRecipeRegistry != null ? craftingRecipeRegistry.size() : 0;
        int totalGuides = guideRegistry != null ? guideRegistry.size() : 0;
        return new HubCounts(discovered, totalRecipes, totalCrafting, totalGuides);
    }

    private ItemStack renderRecipesCard(Player player, HubCounts counts) {
        ItemStack stack = createIconOrFallback(COOKING_POT_ICON_KEY, Material.CAULDRON);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(renderOrFallback(player, "compendium.hub.recipes.name", "<gold><bold>Culinary Recipes</bold></gold>"));
        List<Component> lore = new ArrayList<>();
        lore.addAll(renderLinesOrFallback(player, "compendium.hub.recipes.desc", "<gray>Browse workstation recipes, steps, and temperatures.</gray>"));
        lore.add(Component.empty());
        lore.addAll(renderLinesCount(player, "compendium.hub.recipes.count",
                "<gray>Discovered: <green>" + counts.discoveredRecipes() + "</green><dark_gray>/</dark_gray><yellow>" + counts.totalRecipes() + "</yellow></gray>",
                "discovered", counts.discoveredRecipes(), "total", counts.totalRecipes()));
        lore.addAll(renderLinesOrFallback(player, "compendium.hub.click-open", "<yellow>▶ Click to open</yellow>"));
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack renderCraftingCard(Player player, HubCounts counts) {
        ItemStack stack = new ItemStack(Material.CRAFTING_TABLE);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(renderOrFallback(player, "compendium.hub.crafting.name", "<aqua><bold>3x3 Crafting Recipes</bold></aqua>"));
        List<Component> lore = new ArrayList<>();
        lore.addAll(renderLinesOrFallback(player, "compendium.hub.crafting.desc", "<gray>Learn how to craft tools, watering cans, fertilizers, and stations.</gray>"));
        lore.add(Component.empty());
        lore.addAll(renderLinesCount(player, "compendium.hub.crafting.count",
                "<gray>Available: <aqua>" + counts.totalCraftingRecipes() + "</aqua></gray>",
                "total", counts.totalCraftingRecipes()));
        lore.addAll(renderLinesOrFallback(player, "compendium.hub.click-open", "<yellow>▶ Click to open</yellow>"));
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack renderGuidesCard(Player player, HubCounts counts) {
        ItemStack stack = createIconOrFallback(RECIPE_BOOK_ICON_KEY, Material.WRITABLE_BOOK);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(renderOrFallback(player, "compendium.hub.guides.name", "<green><bold>Guides & Tutorials</bold></green>"));
        List<Component> lore = new ArrayList<>();
        lore.addAll(renderLinesOrFallback(player, "compendium.hub.guides.desc", "<gray>Read illustrated chapters on farming, stations, and addon mechanics.</gray>"));
        lore.add(Component.empty());
        lore.addAll(renderLinesCount(player, "compendium.hub.guides.count",
                "<gray>Chapters: <green>" + counts.totalGuides() + "</green></gray>",
                "total", counts.totalGuides()));
        lore.addAll(renderLinesOrFallback(player, "compendium.hub.click-open", "<yellow>▶ Click to open</yellow>"));
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack createIconOrFallback(Key itemKey, Material fallback) {
        ItemRegistry itemRegistry = itemFactory.getItemRegistry();
        if (itemRegistry != null && itemKey != null && itemRegistry.contains(itemKey)) {
            return itemFactory.createBukkitItem(StoredItem.of(itemKey, 1));
        }
        return new ItemStack(fallback);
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
                return nonItalic(present.get());
            }
        }
        return List.of(miniMessage.deserialize(fallbackMiniMessage).decoration(TextDecoration.ITALIC, false));
    }

    private List<Component> renderLinesCount(Player player, String key, String fallbackMiniMessage, Object... args) {
        if (messageService != null) {
            Optional<List<Component>> present = messageService.renderLinesIfPresent(player, key, args);
            if (present.isPresent()) {
                return nonItalic(present.get());
            }
        }
        return List.of(miniMessage.deserialize(fallbackMiniMessage).decoration(TextDecoration.ITALIC, false));
    }

    private static List<Component> nonItalic(List<Component> lines) {
        List<Component> result = new ArrayList<>(lines.size());
        for (Component line : lines) {
            result.add(line.decoration(TextDecoration.ITALIC, false));
        }
        return result;
    }

    public record HubCounts(int discoveredRecipes, int totalRecipes, int totalCraftingRecipes, int totalGuides) {
    }
}
