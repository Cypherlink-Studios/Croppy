package dev.darkblade.croppy.platform.paper.menu;

import dev.darkblade.croppy.api.crafting.CraftingRecipeRegistry;
import dev.darkblade.croppy.api.discovery.RecipeDiscoveryEngine;
import dev.darkblade.croppy.api.guide.GuideRegistry;
import dev.darkblade.croppy.api.recipe.KnowledgeState;
import dev.darkblade.croppy.api.recipe.RecipeRegistry;

import dev.darkblade.croppy.api.expression.EvaluationContext;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.menu.ClickTypeFilter;
import dev.darkblade.croppy.api.menu.MenuAction;
import dev.darkblade.croppy.api.menu.MenuActionType;
import dev.darkblade.croppy.api.menu.MenuDefinition;
import dev.darkblade.croppy.api.menu.SlotDefinition;
import dev.darkblade.croppy.api.menu.SlotType;
import dev.darkblade.croppy.api.station.StationActionContributor;
import dev.darkblade.croppy.api.station.StationActionRegistry;
import dev.darkblade.croppy.api.station.StationInstance;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.api.station.component.DisplayComponent;
import dev.darkblade.croppy.api.station.component.HeatSourceComponent;
import dev.darkblade.croppy.api.station.component.ProcessComponent;
import dev.darkblade.croppy.api.station.component.StorageComponent;
import dev.darkblade.croppy.api.station.component.ThermalComponent;
import dev.darkblade.croppy.core.menu.MenuExpressionEvaluator;
import dev.darkblade.croppy.core.process.ProcessEngine;
import dev.darkblade.croppy.core.station.component.DefaultStorageComponent;
import dev.darkblade.croppy.platform.paper.CroppyPlugin;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import dev.darkblade.croppy.platform.paper.prompt.ChatPromptService;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Handles Bukkit inventory events for {@link PaperMenuHolder} instances with strict anti-duplication security.
 */
public final class PaperMenuListener implements Listener {

    private final Plugin plugin;
    private final ProcessEngine processEngine;
    private final ItemFactory itemFactory;
    private final PaperMenuRenderer renderer;
    private final MiniMessage miniMessage;
    private ChatPromptService chatPromptService;
    private PaperMenuService menuService;
    private PaperMessageService messageService;
    private dev.darkblade.croppy.platform.paper.discovery.StationExperimentationHandler experimentationHandler;
    private StationActionRegistry stationActionRegistry;
    private RecipeRegistry recipeRegistry;
    private RecipeDiscoveryEngine discoveryEngine;
    private RecipeDetailMenuController recipeDetailController;
    private CompendiumMenuController compendiumController;
    private ItemCatalogController itemCatalogController;
    private dev.darkblade.croppy.platform.paper.menu.editor.ItemEditorMenuController itemEditorController;
    private CraftingMenuController craftingMenuController;
    private CraftingDetailMenuController craftingDetailController;
    private CraftingRecipeRegistry craftingRecipeRegistry;
    private GuideMenuController guideMenuController;
    private GuideRegistry guideRegistry;
    private dev.darkblade.croppy.platform.paper.sound.PaperSoundService soundService;

    public void setSoundService(dev.darkblade.croppy.platform.paper.sound.PaperSoundService soundService) {
        this.soundService = soundService;
    }

    public PaperMenuListener(
            Plugin plugin,
            ProcessEngine processEngine,
            ItemFactory itemFactory,
            PaperMenuRenderer renderer,
            ChatPromptService chatPromptService,
            PaperMenuService menuService
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin cannot be null");
        this.processEngine = Objects.requireNonNull(processEngine, "processEngine cannot be null");
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory cannot be null");
        this.renderer = Objects.requireNonNull(renderer, "renderer cannot be null");
        this.chatPromptService = chatPromptService;
        this.menuService = menuService;
        this.miniMessage = MiniMessage.miniMessage();
        this.messageService = (plugin instanceof CroppyPlugin cp) ? cp.getMessageService() : null;
    }

    public PaperMenuListener(Plugin plugin, ProcessEngine processEngine, ItemFactory itemFactory, PaperMenuRenderer renderer) {
        this(plugin, processEngine, itemFactory, renderer, null, null);
    }

    public void setChatPromptService(ChatPromptService chatPromptService) {
        this.chatPromptService = chatPromptService;
    }

    public void setMenuService(PaperMenuService menuService) {
        this.menuService = menuService;
    }

    public void setRecipeRegistry(RecipeRegistry recipeRegistry) {
        this.recipeRegistry = recipeRegistry;
    }

    public void setDiscoveryEngine(RecipeDiscoveryEngine discoveryEngine) {
        this.discoveryEngine = discoveryEngine;
    }

    public void setRecipeDetailController(RecipeDetailMenuController recipeDetailController) {
        this.recipeDetailController = recipeDetailController;
    }

    public void setCompendiumController(CompendiumMenuController compendiumController) {
        this.compendiumController = compendiumController;
    }

    public void setItemCatalogController(ItemCatalogController itemCatalogController) {
        this.itemCatalogController = itemCatalogController;
    }

    public void setItemEditorController(dev.darkblade.croppy.platform.paper.menu.editor.ItemEditorMenuController itemEditorController) {
        this.itemEditorController = itemEditorController;
    }

    public void setCraftingControllers(
            CraftingMenuController craftingMenuController,
            CraftingDetailMenuController craftingDetailController,
            CraftingRecipeRegistry craftingRecipeRegistry
    ) {
        this.craftingMenuController = craftingMenuController;
        this.craftingDetailController = craftingDetailController;
        this.craftingRecipeRegistry = craftingRecipeRegistry;
    }

    public void setGuideController(GuideMenuController guideMenuController, GuideRegistry guideRegistry) {
        this.guideMenuController = guideMenuController;
        this.guideRegistry = guideRegistry;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        if (event.getPlayer() == null) {
            return;
        }
        java.util.UUID id = event.getPlayer().getUniqueId();
        if (recipeDetailController != null) recipeDetailController.clearActiveRecipe(id);
        if (craftingMenuController != null) craftingMenuController.clearSession(id);
        if (craftingDetailController != null) craftingDetailController.clearState(id);
        if (guideMenuController != null) guideMenuController.clearSession(id);
    }

    public void setExperimentationHandler(dev.darkblade.croppy.platform.paper.discovery.StationExperimentationHandler experimentationHandler) {
        this.experimentationHandler = experimentationHandler;
    }

    public void setStationActionRegistry(StationActionRegistry stationActionRegistry) {
        this.stationActionRegistry = stationActionRegistry;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof dev.darkblade.croppy.platform.paper.menu.editor.ItemEditorInventoryHolder editorHolder) {
            event.setCancelled(true);
            if (itemEditorController != null && event.getWhoClicked() instanceof Player player) {
                itemEditorController.handleClick(player, editorHolder.getSession(), event.getRawSlot(), event.getClick());
            }
            return;
        }
        if (!(event.getInventory().getHolder() instanceof PaperMenuHolder holder)) {
            return;
        }

        int rawSlot = event.getRawSlot();
        MenuDefinition menu = holder.getMenu();
        int menuSize = menu.size();
        ClickType clickType = event.getClick();

        // 1. Double click in entire inventory window: cancel to prevent collecting from outputs or decorations
        if (clickType == ClickType.DOUBLE_CLICK) {
            event.setCancelled(true);
            return;
        }

        // 2. Interacting inside the top menu inventory
        if (rawSlot >= 0 && rawSlot < menuSize) {
            Optional<SlotDefinition> slotOpt = menu.getSlotAt(rawSlot);
            if (slotOpt.isEmpty()) {
                event.setCancelled(true);
                return;
            }

            SlotDefinition slotDef = slotOpt.get();
            SlotType type = slotDef.type();

            // Cancel any number key or offhand swap on non-input slots
            if (type != SlotType.INPUT && (clickType == ClickType.NUMBER_KEY || clickType == ClickType.SWAP_OFFHAND)) {
                event.setCancelled(true);
                return;
            }

            // A. Passive / Indicator / Button slots
            if (type == SlotType.DECORATION || type == SlotType.STATUS) {
                if (event.getWhoClicked() instanceof Player player) {
                    handleSpecialMenuClick(player, holder, event.getCurrentItem(), clickType);
                }
                event.setCancelled(true);
                return;
            }

            if (type == SlotType.ACTION) {
                event.setCancelled(true);
                if (event.getWhoClicked() instanceof Player player) {
                    handleActionClick(player, holder, slotDef, clickType);
                }
                return;
            }

            // B. Output slots (extraction / pickup only)
            if (type == SlotType.OUTPUT) {
                InventoryAction action = event.getAction();
                if (isPlacingAction(action)) {
                    event.setCancelled(true);
                    return;
                }
                // Allow pickup, schedule synchronization
                scheduleSync(holder, event.getWhoClicked() instanceof Player p ? p : null);
                return;
            }

            // C. Input slots (allow placing / taking, schedule synchronization)
            if (type == SlotType.INPUT) {
                scheduleSync(holder, event.getWhoClicked() instanceof Player p ? p : null);
                return;
            }
        }

        // 3. Interacting inside player inventory while menu is open
        if (rawSlot >= menuSize) {
            // Shift-click from player inventory: redirect strictly to INPUT slots
            if (event.isShiftClick()) {
                event.setCancelled(true);
                ItemStack current = event.getCurrentItem();
                if (current != null && !current.getType().isAir()) {
                    routeShiftClickToInputs(holder, current);
                    if (event.getWhoClicked() instanceof Player p) {
                        p.updateInventory();
                    }
                    scheduleSync(holder, event.getWhoClicked() instanceof Player p ? p : null);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof dev.darkblade.croppy.platform.paper.menu.editor.ItemEditorInventoryHolder) {
            event.setCancelled(true);
            return;
        }
        if (!(event.getInventory().getHolder() instanceof PaperMenuHolder holder)) {
            return;
        }

        MenuDefinition menu = holder.getMenu();
        int menuSize = menu.size();

        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot >= 0 && rawSlot < menuSize) {
                Optional<SlotDefinition> slotOpt = menu.getSlotAt(rawSlot);
                if (slotOpt.isEmpty() || slotOpt.get().type() != SlotType.INPUT) {
                    event.setCancelled(true);
                    return;
                }
            }
        }

        scheduleSync(holder, event.getWhoClicked() instanceof Player p ? p : null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof dev.darkblade.croppy.platform.paper.menu.editor.ItemEditorInventoryHolder) {
            if (itemEditorController != null && event.getPlayer() instanceof Player player) {
                itemEditorController.handleClose(player);
            }
            return;
        }
        if (!(event.getInventory().getHolder() instanceof PaperMenuHolder holder)) {
            return;
        }

        syncStorageFromGui(holder);
        if (event.getPlayer() instanceof Player player && holder.getStation().isPresent()) {
            StationInstance station = holder.getStation().get();
            if (!hasStartProcessButton(holder.getMenu())) {
                PaperMenuTicker ticker = (menuService != null) ? menuService.getTicker() : null;
                EvaluationContext ctx = (ticker != null)
                        ? ticker.enrichContext(holder.getContext(), station, player)
                        : holder.getContext().with("player", player);
                processEngine.tryStartProcess(station, ctx);
            }
        }
    }

    private void handleSpecialMenuClick(Player player, PaperMenuHolder holder, ItemStack clicked, ClickType clickType) {
        if (clicked == null || !clicked.hasItemMeta()) {
            return;
        }
        ItemMeta meta = clicked.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        // 1. Compendium menu interactions: dynamic category tabs + recipe detail cards
        if (CompendiumMenuController.MENU_KEY.equals(holder.getMenu().getKey())) {
            String catKeyStr = pdc.get(CompendiumMenuController.CATEGORY_TAB_KEY, PersistentDataType.STRING);
            if (catKeyStr != null && compendiumController != null) {
                compendiumController.setCategory(player, Key.parse(catKeyStr));
                return;
            }

            String recKeyStr = pdc.get(CompendiumMenuController.RECIPE_KEY, PersistentDataType.STRING);
            if (recKeyStr != null && recipeRegistry != null && discoveryEngine != null && recipeDetailController != null) {
                Key recKey = Key.parse(recKeyStr);
                recipeRegistry.get(recKey).ifPresent(recipe -> {
                    KnowledgeState state = discoveryEngine.getKnowledgeState(player.getUniqueId(), recipe.key());
                    if (state == KnowledgeState.DISCOVERED) {
                        recipeDetailController.openDetail(player, recipe);
                    }
                });
            }
            return;
        }

        // 2. Back button + crafting cross-link clicks in recipe detail menu
        if (RecipeDetailMenuController.DETAIL_MENU_KEY.equals(holder.getMenu().getKey())) {
            String action = pdc.get(new NamespacedKey("croppy", "action"), PersistentDataType.STRING);
            if ("compendium_back".equalsIgnoreCase(action) && compendiumController != null) {
                compendiumController.backToCompendium(player);
                return;
            }
            String craftKeyStr = pdc.get(CraftingMenuController.CRAFTING_RECIPE_KEY, PersistentDataType.STRING);
            if (craftKeyStr != null && craftingDetailController != null && craftingRecipeRegistry != null) {
                Key craftKey = Key.parse(craftKeyStr);
                craftingRecipeRegistry.get(craftKey).ifPresent(craftRecipe -> {
                    dev.darkblade.croppy.api.recipe.RecipeDefinition active = (recipeDetailController != null)
                            ? recipeDetailController.getActiveRecipe(player.getUniqueId()).orElse(null)
                            : null;
                    craftingDetailController.openFromRecipeDetail(player, craftRecipe, active);
                });
            }
            return;
        }

        // 2b. Crafting browser menu interactions (category tabs + recipe cards)
        if (CraftingMenuController.CRAFTING_MENU_KEY.equals(holder.getMenu().getKey())) {
            String catStr = pdc.get(CraftingMenuController.CRAFTING_CATEGORY_KEY, PersistentDataType.STRING);
            if (catStr != null && craftingMenuController != null) {
                craftingMenuController.setCategory(player, catStr);
                return;
            }
            String craftKeyStr = pdc.get(CraftingMenuController.CRAFTING_RECIPE_KEY, PersistentDataType.STRING);
            if (craftKeyStr != null && craftingDetailController != null && craftingRecipeRegistry != null) {
                craftingRecipeRegistry.get(Key.parse(craftKeyStr))
                        .ifPresent(craftRecipe -> craftingDetailController.openFromBrowser(player, craftRecipe));
            }
            return;
        }

        // 2c. Crafting detail menu interactions (sub-ingredient drill-down)
        if (CraftingDetailMenuController.DETAIL_MENU_KEY.equals(holder.getMenu().getKey())) {
            String craftKeyStr = pdc.get(CraftingMenuController.CRAFTING_RECIPE_KEY, PersistentDataType.STRING);
            if (craftKeyStr != null && craftingDetailController != null && craftingRecipeRegistry != null) {
                craftingRecipeRegistry.get(Key.parse(craftKeyStr))
                        .ifPresent(subRecipe -> craftingDetailController.openSubRecipe(player, subRecipe));
            }
            return;
        }

        // 2d. Guides index menu interactions (category tabs + chapter cards -> native Book)
        if (GuideMenuController.GUIDE_MENU_KEY.equals(holder.getMenu().getKey())) {
            String catKeyStr = pdc.get(GuideMenuController.GUIDE_CATEGORY_KEY, PersistentDataType.STRING);
            if (catKeyStr != null && guideMenuController != null) {
                guideMenuController.setCategory(player, Key.parse(catKeyStr));
                return;
            }
            String guideKeyStr = pdc.get(GuideMenuController.GUIDE_KEY, PersistentDataType.STRING);
            if (guideKeyStr != null && guideMenuController != null && guideRegistry != null) {
                guideRegistry.get(Key.parse(guideKeyStr))
                        .ifPresent(guide -> guideMenuController.openGuideBook(player, guide));
            }
            return;
        }

        // 3. Item catalog interactions
        if (ItemCatalogController.MENU_KEY.equals(holder.getMenu().getKey())) {
            if (itemCatalogController == null) {
                return;
            }

            // A. Category tab click
            String catKeyStr = pdc.get(ItemCatalogController.CATEGORY_TAB_KEY, PersistentDataType.STRING);
            if (catKeyStr != null) {
                itemCatalogController.setCategory(player, Key.parse(catKeyStr));
                return;
            }

            // B. Item card click (Administrative Spawner)
            String itemIdStr = pdc.get(ItemCatalogController.CATALOG_ITEM_KEY, PersistentDataType.STRING);
            if (itemIdStr != null) {
                if (!player.hasPermission("croppy.admin.items")) {
                    if (messageService != null) {
                        messageService.sendPrefixedMessage(player, "command.no-permission");
                    } else {
                        player.sendMessage(miniMessage.deserialize("<red>You do not have permission to spawn items.</red>"));
                    }
                    return;
                }

                Key itemKey = Key.parse(itemIdStr);
                itemFactory.getItemRegistry().get(itemKey).ifPresent(def -> {
                    if (clickType.isShiftClick()) {
                        itemCatalogController.handleCommandSuggest(player, def);
                    } else if (clickType.isLeftClick()) {
                        itemCatalogController.handleItemSpawn(player, def, 1);
                    } else if (clickType.isRightClick()) {
                        int maxStack = 64;
                        org.bukkit.Material mat = org.bukkit.Material.matchMaterial(def.materialKey());
                        if (mat != null && mat.getMaxStackSize() > 0) {
                            maxStack = mat.getMaxStackSize();
                        }
                        itemCatalogController.handleItemSpawn(player, def, maxStack);
                    } else if (clickType == ClickType.DROP) {
                        itemCatalogController.handleItemDrop(player, def, 1);
                    } else if (clickType == ClickType.CONTROL_DROP) {
                        int maxStack = 64;
                        org.bukkit.Material mat = org.bukkit.Material.matchMaterial(def.materialKey());
                        if (mat != null && mat.getMaxStackSize() > 0) {
                            maxStack = mat.getMaxStackSize();
                        }
                        itemCatalogController.handleItemDrop(player, def, maxStack);
                    }
                });
            }
        }
    }

    private void handleActionClick(Player player, PaperMenuHolder holder, SlotDefinition slotDef, ClickType clickType) {
        for (MenuAction action : slotDef.actions()) {
            if (!matchesFilter(action.click(), clickType)) {
                continue;
            }
            if (!MenuExpressionEvaluator.isActionAllowed(action, holder.getContext())) {
                continue;
            }

            executeAction(player, holder, action);
        }
        renderer.refreshDynamicSlots(holder);
    }

    private void executeAction(Player player, PaperMenuHolder holder, MenuAction action) {
        MenuActionType type = action.type();
        String target = action.target();

        switch (type) {
            case STATION_ACTION -> {
                if (holder.getStation().isPresent()) {
                    StationInstance station = holder.getStation().get();
                    if ("START_PROCESS".equalsIgnoreCase(target)) {
                        syncStorageFromGui(holder);
                        PaperMenuTicker ticker = (menuService != null) ? menuService.getTicker() : null;
                        EvaluationContext freshContext = (ticker != null)
                                ? ticker.enrichContext(holder.getContext(), station, player)
                                : holder.getContext().with("player", player);
                        boolean started = processEngine.tryStartProcess(station, freshContext);
                        if (!started && tryDispatchStationAction(player, station, "START_PROCESS")) {
                            started = true;
                        }
                        if (started) {
                            EvaluationContext updatedContext = (ticker != null)
                                    ? ticker.enrichContext(freshContext, station, player)
                                    : freshContext.with("process.state", "RUNNING");
                            holder.setContext(updatedContext);
                            renderer.populateStorageContents(holder);
                            renderer.refreshDynamicSlots(holder);
                        } else {
                            Optional<ThermalComponent> thermalOpt = station.getComponent(ThermalComponent.class);
                            double temp = thermalOpt.map(ThermalComponent::getTemperature).orElse(20.0);
                            Optional<StorageComponent> storageOpt = station.getComponent(StorageComponent.class);
                            boolean hasInputs = storageOpt.isPresent() && !storageOpt.get().getInputs().isEmpty();
                            if (!hasInputs) {
                                if (messageService != null) {
                                    messageService.sendPrefixedMessage(player, "station.cooking.missing-ingredients");
                                } else {
                                    player.sendMessage(miniMessage.deserialize("<red>No valid recipe ingredients found in the input slots.</red>"));
                                }
                            } else if (temp < 75.0) {
                                if (messageService != null) {
                                    messageService.sendPrefixedMessage(player, "station.cooking.not-hot-enough",
                                            "temp", (int) temp,
                                            "required", 75);
                                } else {
                                    player.sendMessage(miniMessage.deserialize("<red>The cookware is not hot enough! (<gold>" + (int) temp + "°C</gold> / <yellow>75°C required</yellow>).</red>"));
                                }
                            } else {
                                if (messageService != null) {
                                    messageService.sendPrefixedMessage(player, "station.cooking.no-recipe-match");
                                } else {
                                    player.sendMessage(miniMessage.deserialize("<red>No matching recipe found for the provided ingredients.</red>"));
                                }
                            }
                        }
                    } else if (target.toUpperCase(Locale.ROOT).startsWith("SELECT_RECIPE:")) {
                        syncStorageFromGui(holder);
                        String rawKey = target.substring("SELECT_RECIPE:".length()).trim();
                        Key recipeKey = rawKey.contains(":") ? Key.parse(rawKey) : Key.of("croppy", rawKey);
                        PaperMenuTicker ticker = (menuService != null) ? menuService.getTicker() : null;
                        EvaluationContext freshContext = (ticker != null)
                                ? ticker.enrichContext(holder.getContext(), station, player)
                                : holder.getContext().with("player", player);
                        if (processEngine.tryStartProcess(station, recipeKey, freshContext)) {
                            EvaluationContext updatedContext = (ticker != null)
                                    ? ticker.enrichContext(freshContext, station, player)
                                    : freshContext.with("process.state", "RUNNING");
                            holder.setContext(updatedContext);
                            renderer.populateStorageContents(holder);
                            renderer.refreshDynamicSlots(holder);
                        } else if (messageService != null) {
                            messageService.sendPrefixedMessage(player, "station.cooking.no-recipe-match");
                        } else {
                            player.sendMessage(miniMessage.deserialize("<red>No matching recipe found for the provided ingredients.</red>"));
                        }
                    } else if ("EXPERIMENT".equalsIgnoreCase(target) || "DISCOVER_RECIPE".equalsIgnoreCase(target)) {
                        syncStorageFromGui(holder);
                        if (!tryDispatchStationAction(player, station, "EXPERIMENT") && experimentationHandler != null) {
                            experimentationHandler.handleExperimentation(player, station);
                        }
                    } else if ("CANCEL_PROCESS".equalsIgnoreCase(target)) {
                        station.getComponent(ProcessComponent.class).ifPresent(ProcessComponent::clearActiveProcess);
                    } else if ("TOGGLE_POWER".equalsIgnoreCase(target)) {
                        station.getComponent(HeatSourceComponent.class).ifPresent(heat -> {
                            heat.setActive(!heat.isActive());
                        });
                    } else if (target.toUpperCase(Locale.ROOT).startsWith("ADJUST_TEMP:")
                            || "INCREASE_HEAT".equalsIgnoreCase(target)
                            || "DECREASE_HEAT".equalsIgnoreCase(target)) {
                        station.getComponent(HeatSourceComponent.class).ifPresent(heat -> {
                            double delta = 0.0;
                            if ("INCREASE_HEAT".equalsIgnoreCase(target)) {
                                delta = 10.0;
                            } else if ("DECREASE_HEAT".equalsIgnoreCase(target)) {
                                delta = -10.0;
                            } else {
                                String rawDelta = target.substring("ADJUST_TEMP:".length()).trim();
                                if (rawDelta.startsWith("+")) {
                                    rawDelta = rawDelta.substring(1);
                                }
                                try {
                                    delta = Double.parseDouble(rawDelta);
                                } catch (NumberFormatException ignored) {}
                            }
                            heat.setTargetTemperature(heat.getTargetTemperature() + delta);
                        });
                    } else if ("PROMPT_CHAT_TEMP".equalsIgnoreCase(target) || "SET_TEMP_CHAT".equalsIgnoreCase(target)) {
                        station.getComponent(HeatSourceComponent.class).ifPresent(heat -> {
                            if (chatPromptService != null) {
                                chatPromptService.startTemperaturePrompt(
                                        player,
                                        heat.getMinTemperature(),
                                        heat.getMaxTemperature(),
                                        newTemp -> {
                                            heat.setTargetTemperature(newTemp);
                                            if (player.isOnline() && menuService != null) {
                                                menuService.openStationMenu(player, station);
                                            }
                                        },
                                        () -> {
                                            if (player.isOnline() && menuService != null) {
                                                menuService.openStationMenu(player, station);
                                            }
                                        }
                                );
                            }
                        });
                    } else if (tryDispatchStationAction(player, station, target)) {
                        renderer.populateStorageContents(holder);
                        renderer.refreshDynamicSlots(holder);
                    }
                }
            }
            case PLAYER_COMMAND -> {
                String cmd = PaperMenuRenderer.replacePlaceholders(target, holder.getContext());
                if (cmd.startsWith("/")) {
                    cmd = cmd.substring(1);
                }
                player.performCommand(cmd);
            }
            case CONSOLE_COMMAND -> {
                String cmd = PaperMenuRenderer.replacePlaceholders(target, holder.getContext());
                if (cmd.startsWith("/")) {
                    cmd = cmd.substring(1);
                }
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            }
            case SOUND -> {
                try {
                    if (soundService != null) {
                        soundService.playRaw(player, target, -1.0f, -1.0f);
                    } else {
                        player.playSound(player.getLocation(), target, 1.0f, 1.0f);
                    }
                } catch (Exception ignored) {}
            }
            case MESSAGE -> {
                var msgService = itemFactory.getMessageService();
                String localized = (msgService != null)
                        ? msgService.resolveInline(player, holder.getMenu().getKey().namespace(), target)
                        : target;
                String msg = PaperMenuRenderer.replacePlaceholders(localized, holder.getContext());
                player.sendMessage(miniMessage.deserialize(msg));
            }
            case CLOSE -> player.closeInventory();
            default -> {}
        }
    }

    private void routeShiftClickToInputs(PaperMenuHolder holder, ItemStack item) {
        Inventory inv = holder.getInventory();
        if (inv == null || item == null || item.getType().isAir() || item.getAmount() <= 0) {
            return;
        }

        List<Integer> inputSlots = holder.getMenu().getSlotsForType(SlotType.INPUT);
        int remaining = item.getAmount();

        // 1. Try stacking into existing matching input stacks
        for (int slot : inputSlots) {
            ItemStack existing = inv.getItem(slot);
            if (existing != null && existing.isSimilar(item)) {
                int max = resolveGuiMaxStackSize(existing);
                int space = max - existing.getAmount();
                if (space > 0) {
                    int add = Math.min(space, remaining);
                    existing.setAmount(existing.getAmount() + add);
                    remaining -= add;
                    if (remaining <= 0) {
                        break;
                    }
                }
            }
        }

        // 2. Place into empty input slots
        if (remaining > 0) {
            for (int slot : inputSlots) {
                ItemStack existing = inv.getItem(slot);
                if (existing == null || existing.getType().isAir()) {
                    int toPlace = Math.min(remaining, resolveGuiMaxStackSize(item));
                    ItemStack placed = item.clone();
                    placed.setAmount(toPlace);
                    inv.setItem(slot, placed);
                    remaining -= toPlace;
                    if (remaining <= 0) break;
                }
            }
        }

        // Update player's stack
        item.setAmount(remaining);
    }

    private int resolveGuiMaxStackSize(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return 64;
        }
        int bukkitMax = stack.getMaxStackSize() > 0 ? stack.getMaxStackSize() : 64;
        int domainMax = itemFactory.toStoredItem(stack)
                .map(itemFactory::resolveMaxStackSize)
                .orElse(64);
        return Math.max(1, Math.min(bukkitMax, domainMax));
    }

    private void scheduleSync(PaperMenuHolder holder, Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            syncStorageFromGui(holder);
            if (player != null && holder.getStation().isPresent()) {
                StationInstance station = holder.getStation().get();
                PaperMenuTicker ticker = (menuService != null) ? menuService.getTicker() : null;
                EvaluationContext ctx = (ticker != null)
                        ? ticker.enrichContext(holder.getContext(), station, player)
                        : holder.getContext().with("player", player);
                holder.setContext(ctx);

                if (!hasStartProcessButton(holder.getMenu())) {
                    boolean started = processEngine.tryStartProcess(station, ctx);
                    if (started) {
                        EvaluationContext updated = (ticker != null)
                                ? ticker.enrichContext(ctx, station, player)
                                : ctx.with("process.state", "RUNNING");
                        holder.setContext(updated);
                        renderer.populateStorageContents(holder);
                    }
                }
            }
            renderer.refreshDynamicSlots(holder);
        });
    }

    private boolean hasStartProcessButton(MenuDefinition menu) {
        if (menu == null) return false;
        for (int i = 0; i < menu.size(); i++) {
            Optional<SlotDefinition> slot = menu.getSlotAt(i);
            if (slot.isPresent() && slot.get().type() == SlotType.ACTION) {
                for (MenuAction action : slot.get().actions()) {
                    if (action.type() == MenuActionType.STATION_ACTION && "START_PROCESS".equalsIgnoreCase(action.target())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public void syncStorageFromGui(PaperMenuHolder holder) {
        Optional<StationInstance> stationOpt = holder.getStation();
        if (stationOpt.isEmpty()) {
            return;
        }

        StationInstance station = stationOpt.get();
        Optional<StorageComponent> storageOpt = station.getComponent(StorageComponent.class);
        if (storageOpt.isEmpty()) {
            return;
        }

        Inventory inv = holder.getInventory();
        if (inv == null) {
            return;
        }

        StorageComponent storage = storageOpt.get();
        if (storage instanceof DefaultStorageComponent defaultStorage) {
            defaultStorage.setMaxStackSizeResolver(itemFactory::resolveMaxStackSize);
        }

        MenuDefinition menu = holder.getMenu();
        List<Integer> inputSlots = menu.getSlotsForType(SlotType.INPUT);
        List<Integer> outputSlots = menu.getSlotsForType(SlotType.OUTPUT);
        if (inputSlots.isEmpty() && outputSlots.isEmpty()) {
            return;
        }

        // Sync inputs only if the menu defines INPUT slots
        if (!inputSlots.isEmpty()) {
            storage.extractInputs();
            for (int slot : inputSlots) {
                ItemStack inItem = inv.getItem(slot);
                if (inItem != null && !inItem.getType().isAir()) {
                    itemFactory.toStoredItem(inItem).ifPresent(storage::addInput);
                }
            }
        }

        // Sync outputs only if the menu defines OUTPUT slots
        if (!outputSlots.isEmpty()) {
            storage.extractOutputs();
            for (int slot : outputSlots) {
                ItemStack outItem = inv.getItem(slot);
                if (outItem != null && !outItem.getType().isAir()) {
                    itemFactory.toStoredItem(outItem).ifPresent(storage::addOutput);
                }
            }
        }

        station.getComponent(DisplayComponent.class).ifPresent(display -> {
            if (!storage.getInputs().isEmpty()) {
                display.setDisplayedItem(storage.getInputs().get(0).itemKey());
            } else if (!storage.getOutputs().isEmpty()) {
                display.setDisplayedItem(storage.getOutputs().get(0).itemKey());
            } else {
                display.setDisplayedItem(null);
                display.setStatusText(null);
            }
            display.setDirty(true);
        });

        processEngine.clearFinishedProcessIfOutputsEmpty(station);
    }

    private boolean tryDispatchStationAction(Player player, StationInstance station, String actionName) {
        if (stationActionRegistry == null || stationActionRegistry.isEmpty()) {
            return false;
        }
        for (StationActionContributor contributor : stationActionRegistry.values()) {
            if (contributor.supports(station, actionName)) {
                Optional<String> result = contributor.execute(player.getUniqueId(), station, actionName);
                if (result.isPresent()) {
                    String msg = result.get();
                    if (!msg.isEmpty()) {
                        var msgService = itemFactory.getMessageService();
                        String localized = (msgService != null)
                                ? msgService.resolveInline(player, station.getStationKey().namespace(), msg)
                                : msg;
                        player.sendMessage(miniMessage.deserialize(localized));
                    }
                    return true;
                }
            }
        }
        return false;
    }

    private Key resolveItemKey(ItemStack item) {
        return itemFactory.getItemId(item)
                .orElseGet(() -> Key.of("minecraft", item.getType().name().toLowerCase(Locale.ROOT)));
    }

    private boolean isPlacingAction(InventoryAction action) {
        return action == InventoryAction.PLACE_ALL
                || action == InventoryAction.PLACE_ONE
                || action == InventoryAction.PLACE_SOME
                || action == InventoryAction.SWAP_WITH_CURSOR
                || action == InventoryAction.HOTBAR_SWAP;
    }

    private boolean matchesFilter(ClickTypeFilter filter, ClickType clickType) {
        if (filter == ClickTypeFilter.ALL) return true;
        return switch (filter) {
            case LEFT -> clickType == ClickType.LEFT;
            case RIGHT -> clickType == ClickType.RIGHT;
            case SHIFT_LEFT -> clickType == ClickType.SHIFT_LEFT;
            case SHIFT_RIGHT -> clickType == ClickType.SHIFT_RIGHT;
            case SHIFT -> clickType == ClickType.SHIFT_LEFT || clickType == ClickType.SHIFT_RIGHT;
            case MIDDLE -> clickType == ClickType.MIDDLE;
            default -> false;
        };
    }
}
