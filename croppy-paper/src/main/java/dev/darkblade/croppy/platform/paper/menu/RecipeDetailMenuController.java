package dev.darkblade.croppy.platform.paper.menu;

import dev.darkblade.croppy.api.crafting.CraftingRecipe;
import dev.darkblade.croppy.api.expression.EvaluationContext;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.menu.MenuDefinition;
import dev.darkblade.croppy.api.menu.MenuRegistry;
import dev.darkblade.croppy.api.process.FailurePolicy;
import dev.darkblade.croppy.api.process.PhaseDefinition;
import dev.darkblade.croppy.api.process.PhaseType;
import dev.darkblade.croppy.api.process.ProcessDefinition;
import dev.darkblade.croppy.api.process.ProcessRegistry;
import dev.darkblade.croppy.api.process.ThermalRange;
import dev.darkblade.croppy.api.recipe.RecipeCategoryRegistry;
import dev.darkblade.croppy.api.recipe.RecipeDefinition;
import dev.darkblade.croppy.api.station.StationDefinition;
import dev.darkblade.croppy.api.station.StationRegistry;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.core.process.ThermalRangeExtractor;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/**
 * Controller managing the recipe inspection detail sub-menu, rendering
 * step-by-step sequential cooking phases, required temperatures, timeouts,
 * manual interactions, custom item models, and failure consequences.
 */
public class RecipeDetailMenuController {

    public static final Key DETAIL_MENU_KEY = Key.of("croppy", "recipe_detail_menu");
    private static final NamespacedKey ACTION_KEY = new NamespacedKey("croppy", "action");
    private static final List<String> THERMAL_PROPERTY_KEYS = List.of(
            "simmer_temperature",
            "target_temperature",
            "extraction_temperature",
            "steaming_temperature",
            "drying_temperature",
            "germination_temp"
    );

    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private final MenuRegistry menuRegistry;
    private final ProcessRegistry processRegistry;
    private final StationRegistry stationRegistry;
    private final ItemFactory itemFactory;
    private final PaperMenuRenderer renderer;
    private final PaperMessageService messageService;
    private final CompendiumMenuController compendiumController;
    private final int stationProximityDistance;
    private final RecipeCategoryRegistry categoryRegistry;
    private CraftingDetailMenuController craftingDetailController;
    private final Map<UUID, RecipeDefinition> activeRecipes = new java.util.concurrent.ConcurrentHashMap<>();

    public RecipeDetailMenuController(
            MenuRegistry menuRegistry,
            ProcessRegistry processRegistry,
            StationRegistry stationRegistry,
            ItemFactory itemFactory,
            PaperMenuRenderer renderer,
            PaperMessageService messageService,
            CompendiumMenuController compendiumController,
            int stationProximityDistance
    ) {
        this(menuRegistry, processRegistry, stationRegistry, itemFactory, renderer, messageService, compendiumController, stationProximityDistance, null);
    }

    public RecipeDetailMenuController(
            MenuRegistry menuRegistry,
            ProcessRegistry processRegistry,
            StationRegistry stationRegistry,
            ItemFactory itemFactory,
            PaperMenuRenderer renderer,
            PaperMessageService messageService,
            CompendiumMenuController compendiumController,
            int stationProximityDistance,
            RecipeCategoryRegistry categoryRegistry
    ) {
        this.menuRegistry = Objects.requireNonNull(menuRegistry, "menuRegistry cannot be null");
        this.processRegistry = processRegistry;
        this.stationRegistry = stationRegistry;
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory cannot be null");
        this.renderer = Objects.requireNonNull(renderer, "renderer cannot be null");
        this.messageService = messageService;
        this.compendiumController = compendiumController;
        this.stationProximityDistance = Math.max(1, stationProximityDistance);
        this.categoryRegistry = categoryRegistry;
    }

    public void setCraftingDetailController(CraftingDetailMenuController craftingDetailController) {
        this.craftingDetailController = craftingDetailController;
    }

    public Optional<RecipeDefinition> getActiveRecipe(UUID playerId) {
        return playerId != null ? Optional.ofNullable(activeRecipes.get(playerId)) : Optional.empty();
    }

    public void clearActiveRecipe(UUID playerId) {
        if (playerId != null) {
            activeRecipes.remove(playerId);
        }
    }

    /**
     * Opens the detailed preparation inspection sub-menu for a discovered recipe.
     *
     * @param player player viewing the recipe
     * @param recipe recipe definition to inspect
     */
    public void openDetail(Player player, RecipeDefinition recipe) {
        Objects.requireNonNull(player, "player cannot be null");
        Objects.requireNonNull(recipe, "recipe cannot be null");

        Optional<MenuDefinition> menuOpt = menuRegistry.get(DETAIL_MENU_KEY);
        if (menuOpt.isEmpty()) {
            if (messageService != null) {
                messageService.sendPrefixedMessage(player, "compendium.missing-detail-config");
            } else {
                player.sendMessage(miniMessage.deserialize("<red>Recipe detail menu configuration is missing.</red>"));
            }
            return;
        }

        activeRecipes.put(player.getUniqueId(), recipe);
        MenuDefinition menu = menuOpt.get();

        Optional<ProcessDefinition> procOpt = (processRegistry != null)
                ? processRegistry.get(recipe.processKey())
                : Optional.empty();
        ProcessDefinition process = procOpt.orElse(null);

        Component stationNameComp = resolveStationDisplayNameComponent(player, recipe.stationKey());
        String stationNameSerialized = miniMessage.serialize(stationNameComp);
        Component recipeNameComp = (messageService != null)
                ? messageService.resolveRecipeDisplayName(player, recipe)
                : miniMessage.deserialize(recipe.displayName());

        EvaluationContext context = EvaluationContext.empty()
                .with("recipe.name", miniMessage.serialize(recipeNameComp))
                .with("station.name", stationNameSerialized)
                .with("player", player);

        PaperMenuHolder holder = new PaperMenuHolder(menu, null, context);
        Inventory inv = renderer.createInventory(holder);

        // 1. Populate Result Item slot ('R')
        int resultSlot = findFirstSlotBySymbol(menu, 'R');
        if (resultSlot != -1) {
            inv.setItem(resultSlot, renderResultCard(player, recipe));
        }

        // 2. Populate Station slot ('S')
        int stationSlot = findFirstSlotBySymbol(menu, 'S');
        if (stationSlot != -1) {
            inv.setItem(stationSlot, renderStationCard(player, recipe, process));
        }

        // 3. Populate Ingredients slots ('I')
        List<Integer> ingredientSlots = findAllSlotsBySymbol(menu, 'I');
        List<StoredItem> inputs = recipe.inputRequirements();
        for (int i = 0; i < ingredientSlots.size(); i++) {
            int slot = ingredientSlots.get(i);
            if (i < inputs.size()) {
                inv.setItem(slot, renderIngredientCard(player, inputs.get(i)));
            } else {
                inv.setItem(slot, null);
            }
        }

        // 4. Populate Phase Timeline slots ('1' through '7')
        List<PhaseDefinition> phases = (process != null) ? process.phases() : List.of();
        Key processKey = (process != null) ? process.key() : recipe.processKey();
        for (int i = 1; i <= 7; i++) {
            char symbol = Character.forDigit(i, 10);
            int phaseSlot = findFirstSlotBySymbol(menu, symbol);
            if (phaseSlot != -1) {
                int phaseIndex = i - 1;
                if (phaseIndex < phases.size()) {
                    inv.setItem(phaseSlot, renderPhaseCard(player, processKey, i, phases.get(phaseIndex)));
                } else {
                    inv.setItem(phaseSlot, null);
                }
            }
        }

        // 5. Back button ('<')
        int backSlot = findFirstSlotBySymbol(menu, '<');
        if (backSlot != -1) {
            ItemStack backItem = inv.getItem(backSlot);
            if (backItem != null && backItem.hasItemMeta()) {
                ItemMeta meta = backItem.getItemMeta();
                meta.getPersistentDataContainer().set(ACTION_KEY, PersistentDataType.STRING, "compendium_back");
                backItem.setItemMeta(meta);
            }
        }

        player.openInventory(inv);
    }

    protected ItemStack renderResultCard(Player player, RecipeDefinition recipe) {
        ItemStack stack = createIconItemStack(recipe.resultItemKey(), Material.COOKED_BEEF);
        stack.setAmount(Math.max(1, recipe.resultAmount()));

        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }

        Component recipeName = (messageService != null)
                ? messageService.resolveRecipeDisplayName(player, recipe)
                : miniMessage.deserialize(recipe.displayName());
        Component name = (messageService != null)
                ? messageService.render(player, "compendium.gui.discovered-title", "recipe", recipeName)
                        .decoration(TextDecoration.ITALIC, false)
                : recipeName.decoration(TextDecoration.BOLD, true).decoration(TextDecoration.ITALIC, false);
        meta.displayName(name);

        meta.lore(buildResultLore(player, recipe));
        stack.setItemMeta(meta);
        return stack;
    }

    List<Component> buildResultLore(Player player, RecipeDefinition recipe) {
        List<Component> lore = new ArrayList<>();
        lore.add((messageService != null)
                ? messageService.render(player, "compendium.gui.yields", "amount", recipe.resultAmount())
                : miniMessage.deserialize("<gray>Yields: <yellow>" + recipe.resultAmount() + "x</yellow></gray>"));
        lore.add(CompendiumMenuController.buildCategoryLoreLine(
                player, recipe.categoryKey(), messageService, categoryRegistry, miniMessage));

        if (!recipe.properties().isEmpty()) {
            lore.add(Component.empty());
            for (Map.Entry<String, String> prop : recipe.properties().entrySet()) {
                lore.add(formatRecipePropertyLine(player, prop.getKey(), prop.getValue()));
            }
        }

        return lore;
    }

    Component formatRecipePropertyLine(Player player, String key, String value) {
        String normalizedKey = key.toLowerCase(Locale.ROOT).trim();
        Component label = (messageService != null)
                ? messageService.renderIfPresent(player, "compendium.property." + normalizedKey)
                        .orElseGet(() -> Component.text(PaperMessageService.humanizeKey(key)))
                : Component.text(PaperMessageService.humanizeKey(key));

        Component formattedValue = formatRecipePropertyValue(player, normalizedKey, value);
        if (messageService != null) {
            return messageService.render(player, "compendium.detail.property-entry",
                    "label", label,
                    "value", formattedValue);
        }
        return Component.text("• ", NamedTextColor.DARK_GRAY)
                .append(label.colorIfAbsent(NamedTextColor.DARK_GRAY))
                .append(Component.text(": ", NamedTextColor.DARK_GRAY))
                .append(formattedValue.colorIfAbsent(NamedTextColor.GRAY));
    }

    private Component formatRecipePropertyValue(Player player, String normalizedKey, String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return Component.empty();
        }
        String trimmed = rawValue.trim();
        if (messageService != null) {
            Optional<Component> localizedVal = messageService.renderIfPresent(
                    player,
                    "compendium.property-value." + normalizedKey + "." + trimmed.toLowerCase(Locale.ROOT)
            );
            if (localizedVal.isPresent()) {
                return localizedVal.get();
            }
        }
        if (normalizedKey.endsWith("_temperature") || normalizedKey.endsWith("_temp")) {
            try {
                double numeric = Double.parseDouble(trimmed);
                if (Double.isFinite(numeric)) {
                    return Component.text(ThermalRange.formatTemperature(numeric));
                }
            } catch (NumberFormatException ignored) {
                // Keep raw value with units if already formatted
            }
        }
        if (trimmed.matches("^[a-zA-Z0-9_-]+$") && !trimmed.matches(".*\\d.*")) {
            return Component.text(PaperMessageService.humanizeKey(trimmed));
        }
        return Component.text(trimmed);
    }

    protected ItemStack renderStationCard(Player player, RecipeDefinition recipe, ProcessDefinition process) {
        Key stationKey = recipe.stationKey();
        Component stationNameComp = resolveStationDisplayNameComponent(player, stationKey);
        return renderStationCardInternal(player, stationKey, stationNameComp, recipe, process);
    }

    protected ItemStack renderStationCard(Player player, Key stationKey, String stationName) {
        Component stationNameComp = (stationName != null && !stationName.isBlank())
                ? miniMessage.deserialize(stationName)
                : resolveStationDisplayNameComponent(player, stationKey);
        return renderStationCardInternal(player, stationKey, stationNameComp, null, null);
    }

    private ItemStack renderStationCardInternal(
            Player player,
            Key stationKey,
            Component stationNameComp,
            RecipeDefinition recipe,
            ProcessDefinition process
    ) {
        ItemStack stack = createIconItemStack(stationKey, Material.CRAFTING_TABLE);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return stack;

        Component stationTitle = buildStationTitle(player, stationNameComp);
        meta.displayName(stationTitle);
        List<Component> lore = new ArrayList<>(buildStationLore(player, stationKey, stationNameComp, recipe, process));
        attachCraftingCrossLink(player, meta, lore, stationKey);
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    Component buildStationTitle(Player player, Component stationNameComp) {
        if (messageService != null) {
            return messageService.render(player, "compendium.detail.station-title", "station", stationNameComp)
                    .decoration(TextDecoration.ITALIC, false);
        }
        return miniMessage.deserialize("<aqua><bold>Station: </bold></aqua>")
                .append(stationNameComp)
                .decoration(TextDecoration.ITALIC, false);
    }

    List<Component> buildStationLore(
            Player player,
            Key stationKey,
            Component stationNameComp,
            RecipeDefinition recipe,
            ProcessDefinition process
    ) {
        boolean nearby = compendiumController != null && compendiumController.isNearStation(player, stationKey, stationProximityDistance);
        List<Component> lore = new ArrayList<>();
        if (nearby) {
            lore.add((messageService != null)
                    ? messageService.render(player, "compendium.detail.station-nearby")
                    : miniMessage.deserialize("<green>✔ Station detected nearby</green>"));
        } else {
            lore.add((messageService != null)
                    ? messageService.render(player, "compendium.detail.station-away", "distance", stationProximityDistance)
                    : miniMessage.deserialize("<gray>✖ No station detected nearby (< " + stationProximityDistance + "m)</gray>"));
        }

        Optional<ThermalRange> thermalRange = resolveRecipeThermalRange(recipe, process);
        if (thermalRange.isPresent()) {
            String formattedRange = thermalRange.get().format();
            lore.add((messageService != null)
                    ? messageService.render(player, "compendium.detail.station-temperature", "range", formattedRange)
                    : miniMessage.deserialize("<gray>Required Temp: <gold>" + formattedRange + "</gold></gray>"));
        }

        lore.add(Component.empty());
        lore.add((messageService != null)
                ? messageService.render(player, "compendium.detail.station-requirement", "station", stationNameComp)
                : miniMessage.deserialize("<gray>Must be performed at a </gray>")
                        .append(stationNameComp)
                        .append(miniMessage.deserialize("<gray>.</gray>")));
        return lore;
    }

    protected ItemStack renderIngredientCard(Player player, StoredItem input) {
        ItemStack stack = createIconItemStack(input.itemKey(), Material.COOKED_BEEF);
        stack.setAmount(Math.max(1, Math.min(64, input.amount())));

        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return stack;

        int available = (compendiumController != null) ? compendiumController.countPlayerItem(player, input.itemKey()) : 0;
        boolean satisfied = available >= input.amount();

        Component itemName = resolveItemDisplayName(player, input.itemKey());
        TextColor color = satisfied ? NamedTextColor.GREEN : NamedTextColor.RED;
        String statusPrefix = satisfied ? "✔ " : "✖ ";

        Component nameComp = Component.text(statusPrefix, color)
                .append(itemName)
                .append(Component.text(" x" + input.amount(), color))
                .decoration(TextDecoration.ITALIC, false);
        meta.displayName(nameComp);
        List<Component> lore = new ArrayList<>(buildIngredientLore(player, available, input.amount()));
        attachCraftingCrossLink(player, meta, lore, input.itemKey());
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private void attachCraftingCrossLink(Player player, ItemMeta meta, List<Component> lore, Key itemKey) {
        if (craftingDetailController == null || itemKey == null || meta == null) {
            return;
        }
        Optional<CraftingRecipe> craftable = craftingDetailController.findByResultItem(itemKey);
        if (craftable.isPresent()) {
            lore.add(Component.empty());
            Component hint = (messageService != null)
                    ? messageService.renderIfPresent(player, "compendium.crafting.detail.click-subrecipe")
                            .orElseGet(() -> miniMessage.deserialize("<yellow>▶ Click to view crafting recipe</yellow>"))
                    : miniMessage.deserialize("<yellow>▶ Click to view crafting recipe</yellow>");
            lore.add(hint.decoration(TextDecoration.ITALIC, false));
            meta.getPersistentDataContainer().set(
                    CraftingMenuController.CRAFTING_RECIPE_KEY,
                    PersistentDataType.STRING,
                    craftable.get().key().asString()
            );
        }
    }

    List<Component> buildIngredientLore(Player player, int available, int required) {
        boolean satisfied = available >= required;
        TextColor color = satisfied ? NamedTextColor.GREEN : NamedTextColor.RED;
        List<Component> lore = new ArrayList<>();
        if (messageService != null) {
            lore.add(messageService.render(player, "compendium.detail.ingredient-inventory",
                    "color", color,
                    "available", available,
                    "required", required));
            if (satisfied) {
                lore.add(messageService.render(player, "compendium.detail.ingredient-ready"));
            } else {
                lore.add(messageService.render(player, "compendium.detail.ingredient-missing",
                        "missing", required - available));
            }
        } else {
            lore.add(Component.text("In Inventory: ", NamedTextColor.GRAY)
                    .append(Component.text(String.valueOf(available), color))
                    .append(Component.text(" / ", NamedTextColor.GRAY))
                    .append(Component.text(String.valueOf(required), NamedTextColor.WHITE)));
            if (satisfied) {
                lore.add(miniMessage.deserialize("<green>Ready for cooking!</green>"));
            } else {
                lore.add(miniMessage.deserialize("<red>Missing " + (required - available) + " more.</red>"));
            }
        }
        return lore;
    }

    protected ItemStack renderPhaseCard(Player player, int stepNumber, PhaseDefinition phase) {
        return renderPhaseCard(player, null, stepNumber, phase);
    }

    protected ItemStack renderPhaseCard(Player player, Key processKey, int stepNumber, PhaseDefinition phase) {
        ItemStack stack = createPhaseIconItemStack(phase);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return stack;

        meta.displayName(buildPhaseTitle(player, processKey, stepNumber, phase));
        meta.lore(buildPhaseLore(player, processKey, phase));
        stack.setItemMeta(meta);
        return stack;
    }

    ItemStack createPhaseIconItemStack(PhaseDefinition phase) {
        return switch (phase.type()) {
            case TIMED -> new ItemStack(Material.CLOCK);
            case MANUAL_INTERACTION -> (phase.requiredItem() != null)
                    ? createIconItemStack(phase.requiredItem(), Material.WOODEN_SHOVEL)
                    : new ItemStack(Material.WOODEN_SHOVEL);
            case ENVIRONMENTAL -> new ItemStack(Material.CAMPFIRE);
        };
    }

    Component buildPhaseTitle(Player player, Key processKey, int stepNumber, PhaseDefinition phase) {
        Component phaseName = resolvePhaseDisplayNameComponent(player, processKey, phase);
        if (messageService != null) {
            return messageService.render(player, "compendium.detail.step-title",
                    "step", stepNumber,
                    "name", phaseName)
                    .decoration(TextDecoration.ITALIC, false);
        }
        return miniMessage.deserialize("<gold><bold>Step " + stepNumber + ": </bold></gold>")
                .append(phaseName.colorIfAbsent(NamedTextColor.YELLOW))
                .decoration(TextDecoration.ITALIC, false);
    }

    List<Component> buildPhaseLore(Player player, Key processKey, PhaseDefinition phase) {
        List<Component> lore = new ArrayList<>();
        Component typeComp = resolvePhaseTypeDisplayName(player, phase.type());
        lore.add((messageService != null)
                ? messageService.render(player, "compendium.detail.step-type", "type", typeComp)
                : Component.text("Type: ", NamedTextColor.GRAY).append(typeComp.colorIfAbsent(NamedTextColor.AQUA)));

        if (phase.type() == PhaseType.TIMED && phase.durationTicks() > 0) {
            String durationStr = String.format(Locale.ROOT, "%.1fs", phase.durationTicks() / 20.0);
            lore.add((messageService != null)
                    ? messageService.render(player, "compendium.detail.step-duration", "duration", durationStr)
                    : miniMessage.deserialize("<gray>Duration: <yellow>" + durationStr + "</yellow></gray>"));
        }

        Optional<ThermalRange> phaseThermal = ThermalRangeExtractor.extract(phase.condition());
        if (phaseThermal.isPresent()) {
            String rangeStr = phaseThermal.get().format();
            lore.add((messageService != null)
                    ? messageService.render(player, "compendium.detail.step-temperature", "range", rangeStr)
                    : miniMessage.deserialize("<gray>Temperature: <gold>" + rangeStr + "</gold></gray>"));
        }

        if (phase.type() == PhaseType.MANUAL_INTERACTION) {
            if (phase.timeoutTicks() > 0) {
                String timeoutStr = String.format(Locale.ROOT, "%.1fs", phase.timeoutTicks() / 20.0);
                lore.add((messageService != null)
                        ? messageService.render(player, "compendium.detail.step-time-window", "duration", timeoutStr)
                        : miniMessage.deserialize("<gray>Time Window: <yellow>" + timeoutStr + "</yellow></gray>"));
            }
            if (phase.promptMessage() != null && !phase.promptMessage().isBlank()) {
                String ns = (processKey != null) ? processKey.namespace() : "croppy";
                String resolvedPrompt = (messageService != null)
                        ? messageService.resolveInline(player, ns, phase.promptMessage())
                        : phase.promptMessage();
                Component promptComp = miniMessage.deserialize(resolvedPrompt);
                lore.add((messageService != null)
                        ? messageService.render(player, "compendium.detail.step-action", "prompt", promptComp)
                        : miniMessage.deserialize("<yellow>Action: </yellow>").append(promptComp.colorIfAbsent(NamedTextColor.WHITE)));
            }
            if (phase.requiredItem() != null) {
                Component toolName = resolveItemDisplayName(player, phase.requiredItem());
                lore.add((messageService != null)
                        ? messageService.render(player, "compendium.detail.step-requires-tool", "tool", toolName)
                        : miniMessage.deserialize("<gray>Requires Tool: </gray>").append(toolName));
            }
            Component policyComp = resolveFailurePolicyDisplayName(player, phase.failurePolicy());
            lore.add((messageService != null)
                    ? messageService.render(player, "compendium.detail.step-on-timeout", "policy", policyComp)
                    : Component.text("On Timeout: ", NamedTextColor.GRAY).append(policyComp.colorIfAbsent(NamedTextColor.RED)));
            if (phase.byproductItem() != null) {
                Component byproductName = resolveItemDisplayName(player, phase.byproductItem());
                lore.add((messageService != null)
                        ? messageService.render(player, "compendium.detail.step-spoils-into", "item", byproductName)
                        : miniMessage.deserialize("<dark_gray>• Spoils into: </dark_gray>").append(byproductName));
            }
        }

        if (phase.pauseOnConditionFailure()) {
            lore.add((messageService != null)
                    ? messageService.render(player, "compendium.detail.step-pauses-on-failure")
                    : miniMessage.deserialize("<dark_gray>• Pauses progress if conditions drop.</dark_gray>"));
        }

        return lore;
    }

    static Optional<ThermalRange> resolveRecipeThermalRange(RecipeDefinition recipe, ProcessDefinition process) {
        Optional<ThermalRange> fromProcess = ThermalRangeExtractor.extractProcessRange(process);
        if (fromProcess.isPresent()) {
            return fromProcess;
        }
        if (recipe == null || recipe.properties().isEmpty()) {
            return Optional.empty();
        }
        for (String key : THERMAL_PROPERTY_KEYS) {
            String raw = recipe.properties().get(key);
            if (raw != null && !raw.isBlank()) {
                try {
                    double value = Double.parseDouble(raw.trim());
                    if (Double.isFinite(value)) {
                        return Optional.of(ThermalRange.atLeast(value));
                    }
                } catch (NumberFormatException ignored) {
                    // Skip non-numeric fallback properties
                }
            }
        }
        return Optional.empty();
    }

    Component resolvePhaseDisplayNameComponent(Player player, Key processKey, PhaseDefinition phase) {
        if (messageService != null) {
            return messageService.resolvePhaseDisplayName(player, processKey, phase);
        }
        String propName = phase.properties().get("name");
        if (propName != null && !propName.isBlank()) {
            return miniMessage.deserialize(propName);
        }
        return Component.text(PaperMessageService.humanizeKey(phase.id()));
    }

    private Component resolvePhaseTypeDisplayName(Player player, PhaseType type) {
        String key = switch (type) {
            case TIMED -> "compendium.detail.phase-type.timed";
            case MANUAL_INTERACTION -> "compendium.detail.phase-type.manual-interaction";
            case ENVIRONMENTAL -> "compendium.detail.phase-type.environmental";
        };
        if (messageService != null) {
            return messageService.renderIfPresent(player, key)
                    .orElseGet(() -> Component.text(PaperMessageService.humanizeKey(type.name())));
        }
        return Component.text(PaperMessageService.humanizeKey(type.name()));
    }

    private Component resolveFailurePolicyDisplayName(Player player, FailurePolicy policy) {
        String key = switch (policy) {
            case CANCEL -> "compendium.detail.failure-policy.cancel";
            case SPOIL -> "compendium.detail.failure-policy.spoil";
            case BYPRODUCT -> "compendium.detail.failure-policy.byproduct";
        };
        String fallback = switch (policy) {
            case CANCEL -> "Cancels Process";
            case SPOIL -> "Spoils Contents";
            case BYPRODUCT -> "Produces Byproduct";
        };
        if (messageService != null) {
            return messageService.renderIfPresent(player, key)
                    .orElseGet(() -> Component.text(fallback));
        }
        return Component.text(fallback);
    }

    private Component resolveItemDisplayName(Player player, Key itemKey) {
        if (itemFactory != null && itemFactory.getItemRegistry().get(itemKey).isPresent()) {
            var itemDef = itemFactory.getItemRegistry().get(itemKey).get();
            return (messageService != null)
                    ? messageService.resolveItemDisplayName(player, itemDef)
                    : miniMessage.deserialize(itemDef.displayName());
        }
        return Component.text(PaperMessageService.humanizeKey(itemKey.value()));
    }

    Component resolveStationDisplayNameComponent(Player player, Key stationKey) {
        if (messageService != null) {
            return messageService.resolveStationDisplayName(player, stationKey, stationRegistry);
        }
        return miniMessage.deserialize(resolveStationDisplayName(stationKey));
    }

    String resolveStationDisplayName(Key stationKey) {
        if (stationRegistry != null) {
            Optional<StationDefinition> def = stationRegistry.get(stationKey);
            if (def.isPresent() && def.get().displayName() != null && !def.get().displayName().isBlank()) {
                return def.get().displayName();
            }
        }
        return PaperMessageService.humanizeKey(stationKey.value());
    }

    ItemStack createIconItemStack(Key key, Material fallbackMaterial) {
        if (itemFactory != null && key != null) {
            var defOpt = itemFactory.getItemRegistry().get(key);
            if (defOpt.isPresent()) {
                return itemFactory.createItemStack(defOpt.get(), 1);
            }
        }
        Material mat = resolveMaterialOrNull(key);
        if (mat == null || mat.isAir()) {
            mat = fallbackMaterial;
        }
        if (mat == null || mat.isAir()) {
            mat = Material.PAPER;
        }
        return new ItemStack(mat);
    }

    private Material resolveMaterialOrNull(Key key) {
        if (key == null) {
            return null;
        }
        if (itemFactory != null) {
            var defOpt = itemFactory.getItemRegistry().get(key);
            if (defOpt.isPresent()) {
                String matKey = defOpt.get().materialKey();
                if (matKey.toUpperCase(Locale.ROOT).startsWith("MINECRAFT:")) {
                    matKey = matKey.substring("MINECRAFT:".length());
                }
                Material mat = Material.matchMaterial(matKey);
                if (mat != null && !mat.isAir()) {
                    return mat;
                }
            }
        }
        Material mat = Material.matchMaterial(key.value());
        return (mat != null && !mat.isAir()) ? mat : null;
    }

    private int findFirstSlotBySymbol(MenuDefinition menu, char symbol) {
        char upper = Character.toUpperCase(symbol);
        for (int i = 0; i < menu.size(); i++) {
            if (Character.toUpperCase(menu.getSymbolAt(i)) == upper) {
                return i;
            }
        }
        return -1;
    }

    private List<Integer> findAllSlotsBySymbol(MenuDefinition menu, char symbol) {
        List<Integer> slots = new ArrayList<>();
        char upper = Character.toUpperCase(symbol);
        for (int i = 0; i < menu.size(); i++) {
            if (Character.toUpperCase(menu.getSymbolAt(i)) == upper) {
                slots.add(i);
            }
        }
        return slots;
    }
}
