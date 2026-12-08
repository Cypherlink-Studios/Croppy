package dev.darkblade.croppy.platform.paper.menu;

import dev.darkblade.croppy.api.crafting.CraftingRecipe;
import dev.darkblade.croppy.api.crafting.CraftingRecipeRegistry;
import dev.darkblade.croppy.api.crafting.CraftingType;
import dev.darkblade.croppy.api.crafting.IngredientChoice;
import dev.darkblade.croppy.api.expression.EvaluationContext;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.item.ItemRegistry;
import dev.darkblade.croppy.api.menu.MenuDefinition;
import dev.darkblade.croppy.api.menu.MenuRegistry;
import dev.darkblade.croppy.api.recipe.RecipeDefinition;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Controller managing the 5-row 3x3 Crafting Recipe detail inspection menu
 * ({@code croppy:crafting_detail_menu}), supporting Shaped/Shapeless visualization,
 * vanilla tag icon resolution, inventory availability checks, sub-ingredient drill-down,
 * and a per-player Back navigation stack.
 */
public class CraftingDetailMenuController {

    public static final Key DETAIL_MENU_KEY = Key.of("croppy", "crafting_detail_menu");
    private static final char[] GRID_SYMBOLS = {'1', '2', '3', '4', '5', '6', '7', '8', '9'};

    private static final Map<String, Material> FALLBACK_TAG_MATERIALS = Map.ofEntries(
            Map.entry("planks", Material.OAK_PLANKS),
            Map.entry("logs", Material.OAK_LOG),
            Map.entry("logs_that_burn", Material.OAK_LOG),
            Map.entry("wooden_slabs", Material.OAK_SLAB),
            Map.entry("wooden_stairs", Material.OAK_STAIRS),
            Map.entry("wooden_buttons", Material.OAK_BUTTON),
            Map.entry("wooden_fences", Material.OAK_FENCE),
            Map.entry("coals", Material.COAL),
            Map.entry("stone_crafting_materials", Material.COBBLESTONE),
            Map.entry("stone_tool_materials", Material.COBBLESTONE),
            Map.entry("wool", Material.WHITE_WOOL),
            Map.entry("sand", Material.SAND),
            Map.entry("flowers", Material.POPPY),
            Map.entry("leaves", Material.OAK_LEAVES),
            Map.entry("saplings", Material.OAK_SAPLING)
    );

    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private final MenuRegistry menuRegistry;
    private final CraftingRecipeRegistry craftingRecipeRegistry;
    private final ItemFactory itemFactory;
    private final PaperMenuRenderer renderer;
    private final PaperMessageService messageService;
    private final CraftingMenuController craftingMenuController;
    private RecipeDetailMenuController recipeDetailController;
    private CompendiumMenuController compendiumController;

    private final Map<UUID, Deque<ReturnTarget>> returnStacks = new ConcurrentHashMap<>();
    private final Map<UUID, Key> activeCraftingRecipes = new ConcurrentHashMap<>();

    public CraftingDetailMenuController(
            MenuRegistry menuRegistry,
            CraftingRecipeRegistry craftingRecipeRegistry,
            ItemFactory itemFactory,
            PaperMenuRenderer renderer,
            PaperMessageService messageService,
            CraftingMenuController craftingMenuController
    ) {
        this.menuRegistry = Objects.requireNonNull(menuRegistry, "menuRegistry cannot be null");
        this.craftingRecipeRegistry = Objects.requireNonNull(craftingRecipeRegistry, "craftingRecipeRegistry cannot be null");
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory cannot be null");
        this.renderer = Objects.requireNonNull(renderer, "renderer cannot be null");
        this.messageService = messageService;
        this.craftingMenuController = craftingMenuController;
    }

    public void setRecipeDetailController(RecipeDetailMenuController recipeDetailController) {
        this.recipeDetailController = recipeDetailController;
    }

    public void setCompendiumController(CompendiumMenuController compendiumController) {
        this.compendiumController = compendiumController;
    }

    /**
     * Opens a crafting detail view directly from the Crafting browser (resets return stack).
     */
    public void openFromBrowser(Player player, CraftingRecipe recipe) {
        Objects.requireNonNull(player, "player cannot be null");
        Deque<ReturnTarget> stack = new ArrayDeque<>();
        stack.push(new ReturnTarget.CraftingListReturn());
        returnStacks.put(player.getUniqueId(), stack);
        openDetailInternal(player, recipe);
    }

    /**
     * Opens a crafting detail view cross-linked from a Culinary Recipe Detail view.
     */
    public void openFromRecipeDetail(Player player, CraftingRecipe craftingRecipe, RecipeDefinition sourceRecipe) {
        Objects.requireNonNull(player, "player cannot be null");
        Deque<ReturnTarget> stack = new ArrayDeque<>();
        if (sourceRecipe != null) {
            stack.push(new ReturnTarget.RecipeDetailReturn(sourceRecipe));
        } else {
            stack.push(new ReturnTarget.CraftingListReturn());
        }
        returnStacks.put(player.getUniqueId(), stack);
        openDetailInternal(player, craftingRecipe);
    }

    /**
     * Drills down into a craftable sub-ingredient from the currently displayed crafting recipe.
     */
    public void openSubRecipe(Player player, CraftingRecipe subRecipe) {
        Objects.requireNonNull(player, "player cannot be null");
        Key currentKey = activeCraftingRecipes.get(player.getUniqueId());
        if (currentKey != null && !currentKey.equals(subRecipe.key())) {
            returnStacks.computeIfAbsent(player.getUniqueId(), id -> new ArrayDeque<>())
                    .push(new ReturnTarget.CraftingDetailReturn(currentKey));
        }
        openDetailInternal(player, subRecipe);
    }

    /**
     * Opens a crafting recipe directly from a command or clickable Written Book link.
     */
    public void openDirect(Player player, CraftingRecipe recipe) {
        openFromBrowser(player, recipe);
    }

    /**
     * Pops the player's return stack and navigates back to the prior menu screen.
     */
    public void goBack(Player player) {
        Objects.requireNonNull(player, "player cannot be null");
        Deque<ReturnTarget> stack = returnStacks.get(player.getUniqueId());
        ReturnTarget target = (stack != null && !stack.isEmpty()) ? stack.pop() : new ReturnTarget.CraftingListReturn();

        if (target instanceof ReturnTarget.CraftingDetailReturn prev) {
            Optional<CraftingRecipe> prevRecipe = craftingRecipeRegistry.get(prev.craftingRecipeKey());
            if (prevRecipe.isPresent()) {
                openDetailInternal(player, prevRecipe.get());
                return;
            }
            goBack(player);
            return;
        }

        activeCraftingRecipes.remove(player.getUniqueId());
        if (target instanceof ReturnTarget.RecipeDetailReturn recipeReturn && recipeDetailController != null) {
            recipeDetailController.openDetail(player, recipeReturn.recipe());
            return;
        }
        if (craftingMenuController != null) {
            craftingMenuController.reopenCurrent(player);
        }
    }

    public void clearState(UUID playerId) {
        if (playerId != null) {
            returnStacks.remove(playerId);
            activeCraftingRecipes.remove(playerId);
        }
    }

    /**
     * Finds the first registered {@link CraftingRecipe} producing the specified item key,
     * preferring an exact namespace match before sorting lexicographically by recipe key.
     */
    public Optional<CraftingRecipe> findByResultItem(Key resultItemKey) {
        if (resultItemKey == null) {
            return Optional.empty();
        }
        return craftingRecipeRegistry.values().stream()
                .filter(r -> resultItemKey.equals(r.resultItemKey()))
                .sorted(Comparator
                        .<CraftingRecipe>comparingInt(r -> r.key().namespace().equals(resultItemKey.namespace()) ? 0 : 1)
                        .thenComparing(CraftingRecipe::getKey))
                .findFirst();
    }

    /**
     * Maps a {@link CraftingRecipe} to grid indices {@code 0..8} (corresponding to slots {@code '1'..'9'}).
     */
    public static Map<Integer, IngredientChoice> buildGridSlots(CraftingRecipe recipe) {
        Objects.requireNonNull(recipe, "recipe cannot be null");
        Map<Integer, IngredientChoice> grid = new LinkedHashMap<>();
        if (recipe.type() == CraftingType.SHAPED) {
            List<String> shape = recipe.shape();
            for (int r = 0; r < shape.size() && r < 3; r++) {
                String row = shape.get(r);
                for (int c = 0; c < row.length() && c < 3; c++) {
                    char symbol = row.charAt(c);
                    if (symbol == ' ') {
                        continue;
                    }
                    IngredientChoice choice = recipe.shapedIngredients().get(symbol);
                    if (choice != null) {
                        grid.put(r * 3 + c, choice);
                    }
                }
            }
        } else {
            int slotIndex = 0;
            for (IngredientChoice choice : recipe.shapelessIngredients()) {
                for (int count = 0; count < choice.amount() && slotIndex < 9; count++) {
                    grid.put(slotIndex++, new IngredientChoice(choice.identifier(), 1));
                }
            }
        }
        return grid;
    }

    /**
     * Resolves a representative vanilla {@link Material} for a {@code #namespace:tag} reference,
     * falling back safely when Bukkit's live tag registry is unavailable (e.g., headless unit tests).
     */
    public static Material resolveTagRepresentativeMaterial(String rawIdentifier) {
        String normalized = rawIdentifier.startsWith("#") ? rawIdentifier.substring(1) : rawIdentifier;
        String tagNamespace = "minecraft";
        String tagValue = normalized;
        int colon = normalized.indexOf(':');
        if (colon >= 0) {
            tagNamespace = normalized.substring(0, colon).toLowerCase(Locale.ROOT);
            tagValue = normalized.substring(colon + 1).toLowerCase(Locale.ROOT);
        } else {
            tagValue = tagValue.toLowerCase(Locale.ROOT);
        }

        if (Bukkit.getServer() != null) {
            NamespacedKey nsKey = new NamespacedKey(tagNamespace, tagValue);
            Tag<Material> tag = Bukkit.getTag(Tag.REGISTRY_ITEMS, nsKey, Material.class);
            if (tag != null && !tag.getValues().isEmpty()) {
                return tag.getValues().stream()
                        .sorted(Comparator.comparing(Enum::name))
                        .findFirst()
                        .orElse(Material.OAK_PLANKS);
            }
        }
        return FALLBACK_TAG_MATERIALS.getOrDefault(tagValue, Material.OAK_PLANKS);
    }

    private void openDetailInternal(Player player, CraftingRecipe recipe) {
        Optional<MenuDefinition> menuOpt = menuRegistry.get(DETAIL_MENU_KEY);
        if (menuOpt.isEmpty()) {
            if (messageService != null) {
                messageService.sendPrefixedMessage(player, "compendium.missing-detail-config");
            } else {
                player.sendMessage(miniMessage.deserialize("<red>Crafting detail menu configuration is missing.</red>"));
            }
            return;
        }

        activeCraftingRecipes.put(player.getUniqueId(), recipe.key());

        MenuDefinition menuDef = menuOpt.get();
        EvaluationContext context = EvaluationContext.empty()
                .with("player", player)
                .with("recipe_key", recipe.key().asString());

        PaperMenuHolder holder = new PaperMenuHolder(menuDef, null, context);
        Inventory inv = renderer.createInventory(holder);

        // 1. Render 3x3 grid slots '1'..'9'
        Map<Integer, IngredientChoice> grid = buildGridSlots(recipe);
        for (int i = 0; i < 9; i++) {
            List<Integer> slots = menuDef.getSlotIndicesForSymbol(GRID_SYMBOLS[i]);
            if (slots.isEmpty()) {
                continue;
            }
            IngredientChoice choice = grid.get(i);
            inv.setItem(slots.get(0), choice != null ? renderIngredientSlot(player, choice, recipe.key()) : null);
        }

        // 2. Render Shaped / Shapeless type badge on 'T'
        List<Integer> typeSlots = menuDef.getSlotIndicesForSymbol('T');
        if (!typeSlots.isEmpty()) {
            inv.setItem(typeSlots.get(0), renderTypeIndicator(player, recipe));
        }

        // 3. Render output item on 'R'
        List<Integer> resultSlots = menuDef.getSlotIndicesForSymbol('R');
        if (!resultSlots.isEmpty()) {
            inv.setItem(resultSlots.get(0), renderResultSlot(player, recipe));
        }

        player.openInventory(inv);
    }

    private ItemStack renderIngredientSlot(Player player, IngredientChoice choice, Key currentRecipeKey) {
        String id = choice.identifier();
        if (choice.isTag()) {
            Material iconMat = resolveTagRepresentativeMaterial(id);
            ItemStack stack = new ItemStack(iconMat);
            ItemMeta meta = stack.getItemMeta();
            if (meta != null) {
                String tagValue = choice.normalizedIdentifier();
                int colon = tagValue.indexOf(':');
                String shortTag = colon >= 0 ? tagValue.substring(colon + 1) : tagValue;
                String humanTag = PaperMessageService.humanizeKey(shortTag);
                meta.displayName(renderWithArg(player, "compendium.crafting.detail.any-tag",
                        "<yellow>Any " + humanTag + "</yellow>", "tag", humanTag));
                List<Component> lore = new ArrayList<>();
                lore.add(Component.text(id, NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false));
                meta.lore(lore);
                stack.setItemMeta(meta);
            }
            return stack;
        }

        Key itemKey = parseIngredientKey(id);
        ItemRegistry itemRegistry = itemFactory.getItemRegistry();
        ItemStack stack;
        Component displayName;
        if (itemKey != null && itemRegistry != null && itemRegistry.contains(itemKey)) {
            stack = itemFactory.createBukkitItem(StoredItem.of(itemKey, 1));
            ItemDefinition def = itemRegistry.get(itemKey).orElse(null);
            displayName = (messageService != null && def != null)
                    ? messageService.resolveItemDisplayName(player, def)
                    : Component.text(PaperMessageService.humanizeKey(itemKey.value()), NamedTextColor.WHITE);
        } else {
            String matName = (itemKey != null ? itemKey.value() : id).toUpperCase(Locale.ROOT);
            Material mat = Material.matchMaterial(matName);
            stack = new ItemStack(mat != null ? mat : Material.BARRIER);
            displayName = (itemKey != null
                    ? PaperMessageService.resolveVanillaItemName(itemKey)
                    : Component.text(PaperMessageService.humanizeKey(id)))
                    .color(NamedTextColor.WHITE);
        }

        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }

        boolean hasItem = hasIngredientInInventory(player, itemKey, stack.getType());
        Component status = Component.text(hasItem ? "✔ " : "✖ ", hasItem ? NamedTextColor.GREEN : NamedTextColor.RED);
        meta.displayName(status.append(displayName).decoration(TextDecoration.ITALIC, false));

        List<Component> lore = new ArrayList<>();
        lore.addAll(renderLinesOrFallback(player,
                hasItem ? "compendium.crafting.detail.in-inventory" : "compendium.crafting.detail.missing-inventory",
                hasItem ? "<green>Available in inventory</green>" : "<red>Missing from inventory</red>"));

        // Sub-ingredient cross-link if craftable and not self-referential
        if (itemKey != null) {
            Optional<CraftingRecipe> subRecipe = findByResultItem(itemKey);
            if (subRecipe.isPresent() && !subRecipe.get().key().equals(currentRecipeKey)) {
                lore.add(Component.empty());
                lore.addAll(renderLinesOrFallback(player, "compendium.crafting.detail.click-subrecipe",
                        "<yellow>▶ Click to view crafting recipe</yellow>"));
                meta.getPersistentDataContainer().set(
                        CraftingMenuController.CRAFTING_RECIPE_KEY,
                        PersistentDataType.STRING,
                        subRecipe.get().key().asString()
                );
            }
        }

        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack renderTypeIndicator(Player player, CraftingRecipe recipe) {
        boolean shaped = recipe.type() == CraftingType.SHAPED;
        ItemStack stack = new ItemStack(shaped ? Material.CRAFTING_TABLE : Material.CAULDRON);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(renderOrFallback(player,
                    shaped ? "compendium.crafting.detail.type-shaped" : "compendium.crafting.detail.type-shapeless",
                    shaped ? "<aqua><bold>Shaped Crafting (3x3)</bold></aqua>" : "<light_purple><bold>Shapeless Crafting</bold></light_purple>"));
            List<Component> lore = new ArrayList<>();
            lore.addAll(renderLinesOrFallback(player,
                    shaped ? "compendium.crafting.detail.type-shaped-desc" : "compendium.crafting.detail.type-shapeless-desc",
                    shaped ? "<gray>Arrange ingredients in the exact pattern shown.</gray>"
                            : "<gray>Place these ingredients in any arrangement.</gray>"));
            meta.lore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack renderResultSlot(Player player, CraftingRecipe recipe) {
        ItemRegistry itemRegistry = itemFactory.getItemRegistry();
        int amt = Math.max(1, Math.min(64, recipe.resultAmount()));
        ItemStack stack;
        if (itemRegistry != null && itemRegistry.contains(recipe.resultItemKey())) {
            stack = itemFactory.createBukkitItem(StoredItem.of(recipe.resultItemKey(), amt));
        } else {
            Material mat = Material.matchMaterial(recipe.resultItemKey().value().toUpperCase(Locale.ROOT));
            stack = new ItemStack(mat != null ? mat : Material.PAPER, amt);
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            List<Component> lore = meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();
            if (!lore.isEmpty()) {
                lore.add(Component.empty());
            }
            lore.addAll(renderLinesWithArg(player, "compendium.crafting.yield-line",
                    "<gray>Yields: <green>x" + recipe.resultAmount() + "</green></gray>", "amount", recipe.resultAmount()));
            meta.lore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private boolean hasIngredientInInventory(Player player, Key itemKey, Material vanillaMat) {
        if (player == null) {
            return false;
        }
        if (itemKey != null && compendiumController != null) {
            return compendiumController.countPlayerItem(player, itemKey) > 0;
        }
        if (vanillaMat != null && vanillaMat != Material.BARRIER && player.getInventory() != null) {
            return player.getInventory().contains(vanillaMat);
        }
        return false;
    }

    private static Key parseIngredientKey(String raw) {
        try {
            return raw.contains(":") ? Key.parse(raw) : Key.of("minecraft", raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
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

    private Component renderWithArg(Player player, String key, String fallbackMiniMessage, String argName, Object argValue) {
        if (messageService != null && messageService.getCatalog()
                .getTemplate(messageService.resolveLocale(player), dev.darkblade.croppy.api.i18n.MessageKey.of(key)).isPresent()) {
            return messageService.render(player, key, argName, argValue).decoration(TextDecoration.ITALIC, false);
        }
        return miniMessage.deserialize(fallbackMiniMessage).decoration(TextDecoration.ITALIC, false);
    }

    public sealed interface ReturnTarget permits
            ReturnTarget.CraftingListReturn,
            ReturnTarget.CraftingDetailReturn,
            ReturnTarget.RecipeDetailReturn {

        record CraftingListReturn() implements ReturnTarget {}

        record CraftingDetailReturn(Key craftingRecipeKey) implements ReturnTarget {}

        record RecipeDetailReturn(RecipeDefinition recipe) implements ReturnTarget {}
    }
}
