package dev.darkblade.croppy.platform.paper.menu.editor;

import com.destroystokyo.paper.profile.PlayerProfile;
import dev.darkblade.croppy.api.i18n.MessageKey;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.EditableFieldType;
import dev.darkblade.croppy.api.item.EditableItemField;
import dev.darkblade.croppy.api.item.ItemMetadataContributor;
import dev.darkblade.croppy.api.item.ItemMetadataRegistry;
import dev.darkblade.croppy.api.item.ItemUpdateOptions;
import dev.darkblade.croppy.api.item.ItemUpdateStatus;
import dev.darkblade.croppy.api.item.PdcTagType;
import dev.darkblade.croppy.api.item.PdcTagValue;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.platform.paper.command.selector.InventorySlotRef;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import dev.darkblade.croppy.platform.paper.item.PaperItemUpdateService;
import dev.darkblade.croppy.platform.paper.prompt.ChatPromptService;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataContainer;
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
import java.util.function.Consumer;

/**
 * Interactive 54-slot GUI controller for {@code /croppy item edit}, supporting
 * working-copy preview, presentation/visual/stack/Croppy-core/addon/typed-PDC/vanilla
 * sub-editors, in-editor Sync/Update, Undo, Cancel, and conflict-safe Save.
 */
public class ItemEditorMenuController {

    private static final int SIZE = 54;
    private static final int PREVIEW_SLOT = 4;
    private static final int PAGE_ITEMS = 36;
    private static final NamespacedKey DURABILITY_KEY = new NamespacedKey("croppy", "durability");

    private final ItemFactory itemFactory;
    private final ItemMetadataRegistry metadataRegistry;
    private final PaperItemUpdateService updateService;
    private final PaperMessageService messageService;
    private final ChatPromptService chatPromptService;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    private final Map<UUID, ItemEditSession> sessions = new ConcurrentHashMap<>();

    public ItemEditorMenuController(
            ItemFactory itemFactory,
            ItemMetadataRegistry metadataRegistry,
            PaperItemUpdateService updateService,
            PaperMessageService messageService,
            ChatPromptService chatPromptService
    ) {
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory cannot be null");
        this.metadataRegistry = metadataRegistry;
        this.updateService = updateService;
        this.messageService = messageService;
        this.chatPromptService = chatPromptService;
    }

    public ItemEditSession openEditor(Player editor, Player target, InventorySlotRef slotRef, ItemStack targetItem) {
        Objects.requireNonNull(editor, "editor cannot be null");
        Objects.requireNonNull(target, "target cannot be null");
        Objects.requireNonNull(slotRef, "slotRef cannot be null");
        Objects.requireNonNull(targetItem, "targetItem cannot be null");

        ItemEditSession session = new ItemEditSession(
                editor.getUniqueId(),
                target.getUniqueId(),
                target.getName(),
                slotRef,
                targetItem
        );
        sessions.put(editor.getUniqueId(), session);
        renderAndOpen(editor, session);
        return session;
    }

    public Optional<ItemEditSession> getSession(UUID editorId) {
        return Optional.ofNullable(sessions.get(editorId));
    }

    public void closeSession(UUID editorId) {
        if (editorId != null) {
            sessions.remove(editorId);
        }
    }

    public void handleClose(Player editor) {
        if (editor == null) {
            return;
        }
        ItemEditSession session = sessions.get(editor.getUniqueId());
        if (session != null && !session.isAwaitingChatPrompt()) {
            sessions.remove(editor.getUniqueId());
        }
    }

    public void renderAndOpen(Player editor, ItemEditSession session) {
        ItemEditorInventoryHolder holder = new ItemEditorInventoryHolder(session);
        Component title = miniMessage.deserialize("<dark_green><bold>Item Editor</bold></dark_green> <dark_gray>| <gray>"
                + session.getTargetPlayerName() + " (" + session.getSlotRef().displayLabel() + ")</gray>");
        Inventory inv = Bukkit.createInventory(holder, SIZE, title);
        holder.setInventory(inv);
        populateScreen(inv, session);
        editor.openInventory(inv);
    }

    private void populateScreen(Inventory inv, ItemEditSession session) {
        fillBorder(inv);
        inv.setItem(PREVIEW_SLOT, session.getWorkingCopy().clone());

        switch (session.getCurrentScreen()) {
            case HUB -> populateHub(inv, session);
            case LORE -> populateLoreScreen(inv, session);
            case VISUALS -> populateVisualsScreen(inv, session);
            case CROPPY_CORE -> populateCroppyCoreScreen(inv, session);
            case ADDON_DATA -> populateAddonDataScreen(inv, session);
            case PDC_INSPECTOR -> populatePdcScreen(inv, session);
            case VANILLA_META -> populateVanillaScreen(inv, session);
        }
    }

    private void populateHub(Inventory inv, ItemEditSession session) {
        ItemStack copy = session.getWorkingCopy();
        Optional<Key> itemId = itemFactory.getItemId(copy);
        List<ContributorFieldRef> addonFields = collectAddonFields(copy);

        inv.setItem(19, button(Material.NAME_TAG, "<gold>Display Name</gold>", List.of(
                "<gray>Left-Click: <white>Set MiniMessage name</white>",
                "<gray>Right-Click: <red>Clear custom name</red>"
        )));
        inv.setItem(21, button(Material.WRITABLE_BOOK, "<gold>Lore Editor</gold>", List.of(
                "<gray>Lines: <white>" + getLoreCount(copy) + "</white>",
                "<gray>Click to add, edit, reorder, or delete lore"
        )));
        inv.setItem(23, button(Material.PAINTING, "<aqua>Visuals & Model</aqua>", List.of(
                "<gray>Material: <white>" + copy.getType().name() + "</white>",
                "<gray>Edit material, item_model, CMD, skull, painting"
        )));
        inv.setItem(25, button(Material.CHEST, "<yellow>Amount & Max Stack</yellow>", List.of(
                "<gray>Amount: <white>" + copy.getAmount() + "</white>",
                "<gray>Left/Right-Click: <white>+1 / -1 amount</white>",
                "<gray>Shift-Left-Click: <white>Set Max Stack Size (1-99)</white>"
        )));

        inv.setItem(28, button(Material.WHEAT, "<green>Croppy Core</green>", List.of(
                "<gray>Item ID: <white>" + itemId.map(Key::asString).orElse("<none / vanilla>") + "</white>",
                "<gray>Edit item_id, category, quality, durability"
        )));
        inv.setItem(30, button(Material.BREWING_STAND, "<light_purple>Addon / Contributor Data</light_purple>", List.of(
                "<gray>Editable fields: <white>" + addonFields.size() + "</white>",
                addonFields.isEmpty()
                        ? "<dark_gray>No dynamic contributor fields on this item"
                        : "<gray>Click to edit runtime contributor fields"
        )));
        inv.setItem(32, button(Material.COMMAND_BLOCK, "<aqua>PDC Inspector</aqua>", List.of(
                "<gray>Typed PDC tags: <white>" + countPdcTags(copy) + "</white>",
                "<gray>Add, edit, or delete typed PDC entries"
        )));
        inv.setItem(34, button(Material.ENCHANTED_BOOK, "<blue>Vanilla Meta</blue>", List.of(
                "<gray>Enchantments, damage, ItemFlags, consumables"
        )));

        // Bottom action bar
        if (itemId.isPresent()) {
            inv.setItem(45, button(Material.NETHER_STAR, "<aqua>Sync / Update Definition</aqua>", List.of(
                    "<gray>Re-sync working copy from <white>" + itemId.get().asString() + "</white>",
                    "<gray>Preserves runtime state, enchants, and foreign PDC"
            )));
        } else {
            inv.setItem(45, button(Material.GRAY_DYE, "<dark_gray>Sync / Update (Unavailable)</dark_gray>", List.of(
                    "<gray>Not a Croppy item (no croppy:item_id)"
            )));
        }

        inv.setItem(47, button(Material.CLOCK, "<yellow>Undo All Changes</yellow>", List.of(
                "<gray>Reset working copy to original snapshot"
        )));
        inv.setItem(51, button(Material.BARRIER, "<red>Cancel / Discard</red>", List.of(
                "<gray>Close editor without modifying target slot"
        )));

        if (session.isOverwriteConfirmPending()) {
            inv.setItem(53, button(Material.ORANGE_CONCRETE, "<gold><bold>CONFIRM OVERWRITE</bold></gold>", List.of(
                    "<red>Target slot changed while editing!",
                    "<yellow>Click again to overwrite target slot"
            )));
        } else {
            inv.setItem(53, button(Material.LIME_CONCRETE, "<green><bold>Save & Apply</bold></green>", List.of(
                    "<gray>Write edited item to <white>" + session.getTargetPlayerName()
                            + "</white> (" + session.getSlotRef().displayLabel() + ")"
            )));
        }
    }

    private void populateLoreScreen(Inventory inv, ItemEditSession session) {
        ItemMeta meta = session.getWorkingCopy().getItemMeta();
        List<Component> lore = (meta != null && meta.lore() != null) ? meta.lore() : List.of();
        int start = session.getPage() * PAGE_ITEMS;
        for (int i = 0; i < PAGE_ITEMS && (start + i) < lore.size(); i++) {
            int lineIdx = start + i;
            String serialized = miniMessage.serialize(lore.get(lineIdx));
            inv.setItem(9 + i, button(Material.PAPER, "<yellow>Line #" + (lineIdx + 1) + "</yellow>", List.of(
                    serialized,
                    "",
                    "<gray>Left-Click: <white>Edit line</white>",
                    "<gray>Right-Click: <red>Delete line</red>",
                    "<gray>Shift-Left / Shift-Right: <white>Move Up / Down</white>"
            )));
        }
        inv.setItem(45, backButton());
        addPaginationButtons(inv, session.getPage(), lore.size());
        inv.setItem(49, button(Material.EMERALD, "<green>Add Lore Line</green>", List.of("<gray>Click to append a MiniMessage line")));
        inv.setItem(53, button(Material.RED_DYE, "<red>Clear All Lore</red>", List.of("<gray>Remove all lore lines")));
    }

    private void populateVisualsScreen(Inventory inv, ItemEditSession session) {
        ItemStack copy = session.getWorkingCopy();
        ItemMeta meta = copy.getItemMeta();
        String itemModelStr = (meta != null && meta.hasItemModel() && meta.getItemModel() != null)
                ? meta.getItemModel().asString() : "<none>";
        String cmdStr = (meta != null && meta.hasCustomModelData())
                ? String.valueOf(meta.getCustomModelData()) : "<none>";
        String paintingStr = itemFactory.extractPaintingVariant(copy).map(Key::asString).orElse("<none>");

        inv.setItem(19, button(copy.getType(), "<gold>Material</gold>", List.of(
                "<gray>Current: <white>" + copy.getType().name() + "</white>",
                "<gray>Click to set Bukkit Material"
        )));
        inv.setItem(21, button(Material.ITEM_FRAME, "<aqua>Native item_model</aqua>", List.of(
                "<gray>Current: <white>" + itemModelStr + "</white>",
                "<gray>Left-Click: <white>Set namespace:key</white>",
                "<gray>Right-Click: <red>Clear</red>"
        )));
        inv.setItem(23, button(Material.COMPARATOR, "<yellow>Custom Model Data</yellow>", List.of(
                "<gray>Current: <white>" + cmdStr + "</white>",
                "<gray>Left-Click: <white>Set integer</white>",
                "<gray>Right-Click: <red>Clear</red>"
        )));
        inv.setItem(25, button(Material.PLAYER_HEAD, "<light_purple>Skull Texture</light_purple>", List.of(
                "<gray>Applies when Material is PLAYER_HEAD",
                "<gray>Left-Click: <white>Set base64 / URL</white>",
                "<gray>Right-Click: <red>Clear profile</red>"
        )));
        inv.setItem(31, button(Material.PAINTING, "<green>Painting Variant</green>", List.of(
                "<gray>Current: <white>" + paintingStr + "</white>",
                "<gray>Left-Click: <white>Set namespace:key</white>",
                "<gray>Right-Click: <red>Clear</red>"
        )));
        inv.setItem(45, backButton());
    }

    private void populateCroppyCoreScreen(Inventory inv, ItemEditSession session) {
        ItemStack copy = session.getWorkingCopy();
        ItemMeta meta = copy.getItemMeta();
        PersistentDataContainer pdc = meta != null ? meta.getPersistentDataContainer() : null;

        String itemId = itemFactory.getItemId(copy).map(Key::asString).orElse("<none>");
        String category = itemFactory.getCategory(copy).orElse("<none>");
        Integer quality = pdc != null ? pdc.get(itemFactory.getQualityKey(), PersistentDataType.INTEGER) : null;
        Integer durability = pdc != null ? pdc.get(DURABILITY_KEY, PersistentDataType.INTEGER) : null;

        inv.setItem(19, button(Material.NAME_TAG, "<green>croppy:item_id</green>", List.of(
                "<gray>Current: <white>" + itemId + "</white>",
                "<gray>Left-Click: <white>Set namespace:id</white>",
                "<gray>Right-Click: <red>Remove</red>"
        )));
        inv.setItem(21, button(Material.BOOK, "<aqua>croppy:category</aqua>", List.of(
                "<gray>Current: <white>" + category + "</white>",
                "<gray>Left-Click: <white>Set category</white>",
                "<gray>Right-Click: <red>Remove</red>"
        )));
        inv.setItem(23, button(Material.GOLD_INGOT, "<gold>croppy:quality</gold>", List.of(
                "<gray>Current: <white>" + (quality != null ? quality : 0) + "</white> <dark_gray>(0-3)</dark_gray>",
                "<gray>Left-Click: <white>+1</white> | Right-Click: <white>-1</white>",
                "<gray>Shift-Right-Click: <red>Remove tag</red>"
        )));
        inv.setItem(25, button(Material.ANVIL, "<yellow>croppy:durability</yellow>", List.of(
                "<gray>Current: <white>" + (durability != null ? durability : "<none>") + "</white>",
                "<gray>Left-Click: <white>Set integer</white>",
                "<gray>Right-Click: <red>Remove</red>"
        )));
        inv.setItem(45, backButton());
    }

    private void populateAddonDataScreen(Inventory inv, ItemEditSession session) {
        List<ContributorFieldRef> fields = collectAddonFields(session.getWorkingCopy());
        int start = session.getPage() * PAGE_ITEMS;
        for (int i = 0; i < PAGE_ITEMS && (start + i) < fields.size(); i++) {
            ContributorFieldRef ref = fields.get(start + i);
            EditableItemField f = ref.field();
            List<String> lore = new ArrayList<>();
            lore.add("<gray>Contributor: <white>" + ref.contributor().getKey().asString() + "</white>");
            lore.add("<gray>Type: <aqua>" + f.type().name() + "</aqua>");
            lore.add("<gray>Value: <yellow>" + String.valueOf(f.currentValue()) + "</yellow>");
            if (!f.description().isBlank()) {
                lore.add("<dark_gray>" + f.description());
            }
            if (f.readOnly()) {
                lore.add("<red>Read-only</red>");
            } else if (f.type() == EditableFieldType.BOOLEAN) {
                lore.add("<gray>Click to toggle");
            } else if (f.type() == EditableFieldType.ENUM) {
                lore.add("<gray>Left/Right-Click to cycle options");
            } else {
                lore.add("<gray>Click to enter new value");
            }
            inv.setItem(9 + i, button(Material.GLOWSTONE_DUST, "<light_purple>" + f.displayName() + "</light_purple>", lore));
        }
        inv.setItem(45, backButton());
        addPaginationButtons(inv, session.getPage(), fields.size());
    }

    private void populatePdcScreen(Inventory inv, ItemEditSession session) {
        ItemMeta meta = session.getWorkingCopy().getItemMeta();
        List<Map.Entry<String, PdcTagValue>> entries = meta != null
                ? new ArrayList<>(ItemFactory.readTypedPdcTags(meta.getPersistentDataContainer()).entrySet())
                : List.of();
        int start = session.getPage() * PAGE_ITEMS;
        for (int i = 0; i < PAGE_ITEMS && (start + i) < entries.size(); i++) {
            Map.Entry<String, PdcTagValue> entry = entries.get(start + i);
            inv.setItem(9 + i, button(Material.PAPER, "<aqua>" + entry.getKey() + "</aqua>", List.of(
                    "<gray>Type: <white>" + entry.getValue().type().name() + "</white>",
                    "<gray>Value: <yellow>" + entry.getValue().asString() + "</yellow>",
                    "",
                    "<gray>Left-Click: <white>Edit value</white>",
                    "<gray>Right-Click: <red>Delete tag</red>"
            )));
        }
        inv.setItem(45, backButton());
        addPaginationButtons(inv, session.getPage(), entries.size());
        inv.setItem(49, button(Material.EMERALD, "<green>Add Typed PDC Tag</green>", List.of(
                "<gray>Format: <white>namespace:key TYPE value</white>",
                "<dark_gray>Types: STRING, INTEGER, LONG, DOUBLE, FLOAT, BYTE, BOOLEAN"
        )));
    }

    private void populateVanillaScreen(Inventory inv, ItemEditSession session) {
        ItemStack copy = session.getWorkingCopy();
        ItemMeta meta = copy.getItemMeta();
        int enchantCount = meta != null ? meta.getEnchants().size() : 0;
        int damage = (meta instanceof Damageable d && d.hasDamage()) ? d.getDamage() : 0;

        inv.setItem(19, button(Material.ENCHANTED_BOOK, "<light_purple>Add / Edit Enchantment</light_purple>", List.of(
                "<gray>Active enchantments: <white>" + enchantCount + "</white>",
                "<gray>Click to enter: <white><enchant> <level></white> (0 removes)"
        )));
        inv.setItem(21, button(Material.GRINDSTONE, "<red>Clear Enchantments</red>", List.of(
                "<gray>Remove all enchantments"
        )));
        inv.setItem(23, button(Material.ANVIL, "<yellow>Vanilla Damage</yellow>", List.of(
                "<gray>Current damage: <white>" + damage + "</white>",
                "<gray>Left-Click: <white>Set damage</white>",
                "<gray>Right-Click: <green>Repair to 0</green>"
        )));
        inv.setItem(25, button(Material.APPLE, "<gold>Clear Consumable Components</gold>", List.of(
                "<gray>Removes FOOD / CONSUMABLE / USE_REMAINDER / USE_COOLDOWN"
        )));

        ItemFlag[] flags = ItemFlag.values();
        for (int i = 0; i < flags.length && i < 8; i++) {
            ItemFlag flag = flags[i];
            boolean enabled = meta != null && meta.hasItemFlag(flag);
            inv.setItem(28 + i, button(
                    enabled ? Material.LIME_DYE : Material.GRAY_DYE,
                    (enabled ? "<green>" : "<gray>") + flag.name(),
                    List.of("<gray>Click to toggle ItemFlag")
            ));
        }
        inv.setItem(45, backButton());
    }

    public void handleClick(Player editor, ItemEditSession session, int rawSlot, ClickType clickType) {
        if (rawSlot < 0 || rawSlot >= SIZE) {
            return;
        }
        switch (session.getCurrentScreen()) {
            case HUB -> handleHubClick(editor, session, rawSlot, clickType);
            case LORE -> handleLoreClick(editor, session, rawSlot, clickType);
            case VISUALS -> handleVisualsClick(editor, session, rawSlot, clickType);
            case CROPPY_CORE -> handleCroppyCoreClick(editor, session, rawSlot, clickType);
            case ADDON_DATA -> handleAddonDataClick(editor, session, rawSlot, clickType);
            case PDC_INSPECTOR -> handlePdcClick(editor, session, rawSlot, clickType);
            case VANILLA_META -> handleVanillaClick(editor, session, rawSlot, clickType);
        }
    }

    private void handleHubClick(Player editor, ItemEditSession session, int slot, ClickType click) {
        switch (slot) {
            case 19 -> { // Display Name
                if (click.isRightClick()) {
                    mutateMeta(session, meta -> meta.displayName(null));
                    renderAndOpen(editor, session);
                } else {
                    prompt(editor, session, "<yellow>Enter new MiniMessage Display Name (or 'cancel'):</yellow>", val -> {
                        mutateMeta(session, meta -> meta.displayName(miniMessage.deserialize(val).decoration(TextDecoration.ITALIC, false)));
                    });
                }
            }
            case 21 -> {
                session.setCurrentScreen(ItemEditSession.Screen.LORE);
                renderAndOpen(editor, session);
            }
            case 23 -> {
                session.setCurrentScreen(ItemEditSession.Screen.VISUALS);
                renderAndOpen(editor, session);
            }
            case 25 -> { // Amount / Max Stack
                if (click.isShiftClick()) {
                    prompt(editor, session, "<yellow>Enter Max Stack Size (1-99, or 'cancel'):</yellow>", val -> {
                        try {
                            int parsed = Integer.parseInt(val.trim());
                            itemFactory.applyMaxStackSizeComponent(session.getWorkingCopy(), Math.clamp(parsed, 1, 99));
                        } catch (NumberFormatException e) {
                            sendError(editor, "Invalid integer: " + val);
                        }
                    });
                } else {
                    int delta = click.isRightClick() ? -1 : 1;
                    int next = Math.clamp(session.getWorkingCopy().getAmount() + delta, 1, 99);
                    session.getWorkingCopy().setAmount(next);
                    renderAndOpen(editor, session);
                }
            }
            case 28 -> {
                session.setCurrentScreen(ItemEditSession.Screen.CROPPY_CORE);
                renderAndOpen(editor, session);
            }
            case 30 -> {
                session.setCurrentScreen(ItemEditSession.Screen.ADDON_DATA);
                renderAndOpen(editor, session);
            }
            case 32 -> {
                session.setCurrentScreen(ItemEditSession.Screen.PDC_INSPECTOR);
                renderAndOpen(editor, session);
            }
            case 34 -> {
                session.setCurrentScreen(ItemEditSession.Screen.VANILLA_META);
                renderAndOpen(editor, session);
            }
            case 45 -> { // Sync / Update from ItemDefinition
                if (updateService != null && itemFactory.getItemId(session.getWorkingCopy()).isPresent()) {
                    var outcome = updateService.updateItemStack(session.getWorkingCopy(), ItemUpdateOptions.DEFAULT);
                    if (outcome.status() == ItemUpdateStatus.UPDATED && outcome.resultStack() != null) {
                        session.setWorkingCopy(outcome.resultStack());
                        playSound(editor, Sound.BLOCK_ANVIL_USE);
                        sendInfo(editor, MessageKey.of("item-editor.synced"), "<green>Working copy synchronized with current ItemDefinition.</green>");
                    } else if (outcome.status() == ItemUpdateStatus.UNCHANGED) {
                        sendInfo(editor, MessageKey.of("item-editor.already-synced"), "<gray>Item is already up to date with its ItemDefinition.</gray>");
                    } else {
                        sendError(editor, "Could not sync item: " + outcome.status().name());
                    }
                    renderAndOpen(editor, session);
                }
            }
            case 47 -> { // Undo
                session.undoAll();
                playSound(editor, Sound.UI_BUTTON_CLICK);
                renderAndOpen(editor, session);
            }
            case 51 -> { // Cancel
                closeSession(editor.getUniqueId());
                editor.closeInventory();
                sendInfo(editor, MessageKey.of("item-editor.cancelled"), "<gray>Item edit discarded.</gray>");
            }
            case 53 -> { // Save
                ItemEditSession.SaveOutcome result = session.save(Bukkit::getPlayer);
                switch (result) {
                    case SAVED -> {
                        closeSession(editor.getUniqueId());
                        editor.closeInventory();
                        playSound(editor, Sound.ENTITY_EXPERIENCE_ORB_PICKUP);
                        sendInfo(editor, MessageKey.of("item-editor.saved"), "<green>Item changes saved to target slot.</green>");
                    }
                    case TARGET_OFFLINE -> {
                        playSound(editor, Sound.BLOCK_NOTE_BLOCK_BASS);
                        sendInfo(editor, MessageKey.of("item-editor.target-offline"), "<red>Target player is offline. Changes were not saved.</red>");
                    }
                    case CONFLICT_CONFIRM_REQUIRED -> {
                        playSound(editor, Sound.BLOCK_NOTE_BLOCK_PLING);
                        sendInfo(editor, MessageKey.of("item-editor.slot-conflict"), "<yellow>Target slot changed while editing! Click Save again to overwrite.</yellow>");
                        renderAndOpen(editor, session);
                    }
                }
            }
            default -> {}
        }
    }

    private void handleLoreClick(Player editor, ItemEditSession session, int slot, ClickType click) {
        if (slot == 45) {
            session.setCurrentScreen(ItemEditSession.Screen.HUB);
            renderAndOpen(editor, session);
            return;
        }
        if (handlePaginationClick(editor, session, slot)) return;
        if (slot == 49) {
            prompt(editor, session, "<yellow>Enter new MiniMessage lore line (or 'cancel'):</yellow>", val -> {
                mutateMeta(session, meta -> {
                    List<Component> lore = meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();
                    lore.add(miniMessage.deserialize(val).decoration(TextDecoration.ITALIC, false));
                    meta.lore(lore);
                });
            });
            return;
        }
        if (slot == 53) {
            mutateMeta(session, meta -> meta.lore(null));
            renderAndOpen(editor, session);
            return;
        }
        if (slot >= 9 && slot < 45) {
            int lineIdx = session.getPage() * PAGE_ITEMS + (slot - 9);
            ItemMeta meta = session.getWorkingCopy().getItemMeta();
            List<Component> current = (meta != null && meta.lore() != null) ? new ArrayList<>(meta.lore()) : List.of();
            if (lineIdx >= current.size()) return;

            if (click.isShiftClick()) {
                int swapIdx = click.isLeftClick() ? lineIdx - 1 : lineIdx + 1;
                if (swapIdx >= 0 && swapIdx < current.size()) {
                    Component tmp = current.get(lineIdx);
                    current.set(lineIdx, current.get(swapIdx));
                    current.set(swapIdx, tmp);
                    mutateMeta(session, m -> m.lore(current));
                    renderAndOpen(editor, session);
                }
            } else if (click.isRightClick()) {
                current.remove(lineIdx);
                mutateMeta(session, m -> m.lore(current.isEmpty() ? null : current));
                renderAndOpen(editor, session);
            } else {
                prompt(editor, session, "<yellow>Enter replacement MiniMessage for line #" + (lineIdx + 1) + " (or 'cancel'):</yellow>", val -> {
                    mutateMeta(session, m -> {
                        List<Component> list = m.lore() != null ? new ArrayList<>(m.lore()) : new ArrayList<>();
                        if (lineIdx < list.size()) {
                            list.set(lineIdx, miniMessage.deserialize(val).decoration(TextDecoration.ITALIC, false));
                            m.lore(list);
                        }
                    });
                });
            }
        }
    }

    private void handleVisualsClick(Player editor, ItemEditSession session, int slot, ClickType click) {
        if (slot == 45) {
            session.setCurrentScreen(ItemEditSession.Screen.HUB);
            renderAndOpen(editor, session);
            return;
        }
        switch (slot) {
            case 19 -> prompt(editor, session, "<yellow>Enter Bukkit Material name (e.g. APPLE, PAPER):</yellow>", val -> {
                String norm = val.trim().toUpperCase(Locale.ROOT).replace("MINECRAFT:", "");
                Material mat = Material.matchMaterial(norm);
                if (mat == null || mat.isAir()) {
                    sendError(editor, "Invalid material: " + val);
                    return;
                }
                ItemStack old = session.getWorkingCopy();
                ItemStack changed = old.withType(mat);
                session.setWorkingCopy(changed);
            });
            case 21 -> {
                if (click.isRightClick()) {
                    mutateMeta(session, meta -> meta.setItemModel(null));
                    renderAndOpen(editor, session);
                } else {
                    prompt(editor, session, "<yellow>Enter native item_model (namespace:key):</yellow>", val -> {
                        try {
                            Key k = Key.parse(val.trim());
                            mutateMeta(session, meta -> meta.setItemModel(new NamespacedKey(k.namespace(), k.value())));
                        } catch (IllegalArgumentException e) {
                            sendError(editor, "Invalid key: " + val);
                        }
                    });
                }
            }
            case 23 -> {
                if (click.isRightClick()) {
                    mutateMeta(session, meta -> meta.setCustomModelData(null));
                    renderAndOpen(editor, session);
                } else {
                    prompt(editor, session, "<yellow>Enter Custom Model Data integer:</yellow>", val -> {
                        try {
                            int cmd = Integer.parseInt(val.trim());
                            mutateMeta(session, meta -> meta.setCustomModelData(cmd));
                        } catch (NumberFormatException e) {
                            sendError(editor, "Invalid integer: " + val);
                        }
                    });
                }
            }
            case 25 -> {
                if (click.isRightClick()) {
                    mutateMeta(session, meta -> {
                        if (meta instanceof SkullMeta sm) sm.setPlayerProfile(null);
                    });
                    renderAndOpen(editor, session);
                } else {
                    prompt(editor, session, "<yellow>Enter skull texture (Base64 or Mojang URL):</yellow>", val -> {
                        PlayerProfile profile = itemFactory.createProfileFromTexture(val.trim());
                        if (profile != null) {
                            mutateMeta(session, meta -> {
                                if (meta instanceof SkullMeta sm) sm.setPlayerProfile(profile);
                            });
                        }
                    });
                }
            }
            case 31 -> {
                if (click.isRightClick()) {
                    mutateMeta(session, meta -> meta.getPersistentDataContainer().remove(itemFactory.getPaintingVariantKey()));
                    renderAndOpen(editor, session);
                } else {
                    prompt(editor, session, "<yellow>Enter painting variant key (namespace:key):</yellow>", val -> {
                        try {
                            Key k = Key.parse(val.trim());
                            mutateMeta(session, meta -> meta.getPersistentDataContainer()
                                    .set(itemFactory.getPaintingVariantKey(), PersistentDataType.STRING, k.asString()));
                        } catch (IllegalArgumentException e) {
                            sendError(editor, "Invalid key: " + val);
                        }
                    });
                }
            }
            default -> {}
        }
    }

    private void handleCroppyCoreClick(Player editor, ItemEditSession session, int slot, ClickType click) {
        if (slot == 45) {
            session.setCurrentScreen(ItemEditSession.Screen.HUB);
            renderAndOpen(editor, session);
            return;
        }
        switch (slot) {
            case 19 -> {
                if (click.isRightClick()) {
                    mutateMeta(session, m -> m.getPersistentDataContainer().remove(itemFactory.getItemIdKey()));
                    renderAndOpen(editor, session);
                } else {
                    prompt(editor, session, "<yellow>Enter croppy:item_id (namespace:id):</yellow>", val -> {
                        try {
                            Key k = Key.parse(val.trim());
                            mutateMeta(session, m -> m.getPersistentDataContainer()
                                    .set(itemFactory.getItemIdKey(), PersistentDataType.STRING, k.asString()));
                        } catch (IllegalArgumentException e) {
                            sendError(editor, "Invalid key: " + val);
                        }
                    });
                }
            }
            case 21 -> {
                if (click.isRightClick()) {
                    mutateMeta(session, m -> m.getPersistentDataContainer().remove(itemFactory.getCategoryKey()));
                    renderAndOpen(editor, session);
                } else {
                    prompt(editor, session, "<yellow>Enter croppy:category:</yellow>", val -> {
                        mutateMeta(session, m -> m.getPersistentDataContainer()
                                .set(itemFactory.getCategoryKey(), PersistentDataType.STRING, val.trim()));
                    });
                }
            }
            case 23 -> {
                if (click.isShiftClick() && click.isRightClick()) {
                    mutateMeta(session, m -> m.getPersistentDataContainer().remove(itemFactory.getQualityKey()));
                } else {
                    int delta = click.isRightClick() ? -1 : 1;
                    mutateMeta(session, m -> {
                        Integer cur = m.getPersistentDataContainer().get(itemFactory.getQualityKey(), PersistentDataType.INTEGER);
                        int next = Math.clamp((cur != null ? cur : 0) + delta, 0, 3);
                        m.getPersistentDataContainer().set(itemFactory.getQualityKey(), PersistentDataType.INTEGER, next);
                    });
                }
                renderAndOpen(editor, session);
            }
            case 25 -> {
                if (click.isRightClick()) {
                    mutateMeta(session, m -> m.getPersistentDataContainer().remove(DURABILITY_KEY));
                    renderAndOpen(editor, session);
                } else {
                    prompt(editor, session, "<yellow>Enter custom durability integer (>= 0):</yellow>", val -> {
                        try {
                            int dur = Math.max(0, Integer.parseInt(val.trim()));
                            mutateMeta(session, m -> m.getPersistentDataContainer()
                                    .set(DURABILITY_KEY, PersistentDataType.INTEGER, dur));
                        } catch (NumberFormatException e) {
                            sendError(editor, "Invalid integer: " + val);
                        }
                    });
                }
            }
            default -> {}
        }
    }

    private void handleAddonDataClick(Player editor, ItemEditSession session, int slot, ClickType click) {
        if (slot == 45) {
            session.setCurrentScreen(ItemEditSession.Screen.HUB);
            renderAndOpen(editor, session);
            return;
        }
        if (handlePaginationClick(editor, session, slot)) return;
        if (slot < 9 || slot >= 45) return;

        List<ContributorFieldRef> fields = collectAddonFields(session.getWorkingCopy());
        int idx = session.getPage() * PAGE_ITEMS + (slot - 9);
        if (idx >= fields.size()) return;

        ContributorFieldRef ref = fields.get(idx);
        EditableItemField field = ref.field();
        if (field.readOnly()) return;

        if (field.type() == EditableFieldType.BOOLEAN) {
            boolean cur = Boolean.TRUE.equals(field.currentValue());
            applyContributorEdit(editor, session, ref.contributor(), field.key(), !cur);
            renderAndOpen(editor, session);
        } else if (field.type() == EditableFieldType.ENUM) {
            List<String> opts = field.allowedValues();
            int curIdx = opts.indexOf(String.valueOf(field.currentValue()));
            int nextIdx = (curIdx + (click.isRightClick() ? -1 : 1) + opts.size()) % opts.size();
            applyContributorEdit(editor, session, ref.contributor(), field.key(), opts.get(nextIdx));
            renderAndOpen(editor, session);
        } else {
            prompt(editor, session, "<yellow>Enter new " + field.type() + " value for <white>" + field.displayName() + "</white>:</yellow>", val -> {
                Object parsed = parseFieldValue(field, val);
                if (parsed == null) {
                    sendError(editor, "Invalid value for " + field.displayName() + ": " + val);
                    return;
                }
                applyContributorEdit(editor, session, ref.contributor(), field.key(), parsed);
            });
        }
    }

    private void applyContributorEdit(
            Player editor,
            ItemEditSession session,
            ItemMetadataContributor contributor,
            String fieldKey,
            Object newValue
    ) {
        Optional<StoredItem> storedOpt = itemFactory.toStoredItem(session.getWorkingCopy());
        if (storedOpt.isEmpty()) return;
        Optional<StoredItem> updatedOpt = contributor.applyFieldEdit(storedOpt.get(), fieldKey, newValue);
        if (updatedOpt.isEmpty()) {
            sendError(editor, "Contributor rejected edit for field '" + fieldKey + "'.");
            return;
        }
        ItemStack rebuilt = itemFactory.createBukkitItem(updatedOpt.get());
        if (rebuilt != null) {
            session.setWorkingCopy(rebuilt);
        }
    }

    private void handlePdcClick(Player editor, ItemEditSession session, int slot, ClickType click) {
        if (slot == 45) {
            session.setCurrentScreen(ItemEditSession.Screen.HUB);
            renderAndOpen(editor, session);
            return;
        }
        if (handlePaginationClick(editor, session, slot)) return;
        if (slot == 49) {
            prompt(editor, session, "<yellow>Enter PDC tag: <white>namespace:key TYPE value</white> (e.g. croppy:note STRING hi):</yellow>", val -> {
                String[] parts = val.trim().split("\\s+", 3);
                if (parts.length < 3) {
                    sendError(editor, "Expected: namespace:key TYPE value");
                    return;
                }
                try {
                    NamespacedKey nk = itemFactory.parseOrMakeKey(parts[0]);
                    PdcTagType type = PdcTagType.valueOf(parts[1].toUpperCase(Locale.ROOT));
                    PdcTagValue tagVal = PdcTagValue.parse(type, parts[2]);
                    mutateMeta(session, m -> ItemFactory.writeTypedPdcTag(m.getPersistentDataContainer(), nk, tagVal));
                } catch (IllegalArgumentException e) {
                    sendError(editor, "Invalid PDC entry: " + e.getMessage());
                }
            });
            return;
        }
        if (slot >= 9 && slot < 45) {
            ItemMeta meta = session.getWorkingCopy().getItemMeta();
            if (meta == null) return;
            List<Map.Entry<String, PdcTagValue>> entries = new ArrayList<>(
                    ItemFactory.readTypedPdcTags(meta.getPersistentDataContainer()).entrySet()
            );
            int idx = session.getPage() * PAGE_ITEMS + (slot - 9);
            if (idx >= entries.size()) return;
            Map.Entry<String, PdcTagValue> entry = entries.get(idx);
            NamespacedKey nk = itemFactory.parseOrMakeKey(entry.getKey());

            if (click.isRightClick()) {
                mutateMeta(session, m -> m.getPersistentDataContainer().remove(nk));
                renderAndOpen(editor, session);
            } else {
                PdcTagType type = entry.getValue().type();
                prompt(editor, session, "<yellow>Enter new " + type + " value for <aqua>" + entry.getKey() + "</aqua>:</yellow>", val -> {
                    try {
                        PdcTagValue parsed = PdcTagValue.parse(type, val);
                        mutateMeta(session, m -> ItemFactory.writeTypedPdcTag(m.getPersistentDataContainer(), nk, parsed));
                    } catch (IllegalArgumentException e) {
                        sendError(editor, "Invalid " + type + " value: " + val);
                    }
                });
            }
        }
    }

    private void handleVanillaClick(Player editor, ItemEditSession session, int slot, ClickType click) {
        if (slot == 45) {
            session.setCurrentScreen(ItemEditSession.Screen.HUB);
            renderAndOpen(editor, session);
            return;
        }
        switch (slot) {
            case 19 -> prompt(editor, session, "<yellow>Enter enchantment & level (e.g. sharpness 5, or sharpness 0 to remove):</yellow>", val -> {
                String[] parts = val.trim().split("\\s+");
                if (parts.length < 2) {
                    sendError(editor, "Expected: <enchantment> <level>");
                    return;
                }
                NamespacedKey enchKey = parts[0].contains(":")
                        ? NamespacedKey.fromString(parts[0].toLowerCase(Locale.ROOT))
                        : NamespacedKey.minecraft(parts[0].toLowerCase(Locale.ROOT));
                Enchantment ench = enchKey != null
                        ? RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(enchKey)
                        : null;
                if (ench == null) {
                    sendError(editor, "Unknown enchantment: " + parts[0]);
                    return;
                }
                try {
                    int lvl = Integer.parseInt(parts[1]);
                    if (lvl <= 0) {
                        session.getWorkingCopy().removeEnchantment(ench);
                    } else {
                        session.getWorkingCopy().addUnsafeEnchantment(ench, lvl);
                    }
                } catch (NumberFormatException e) {
                    sendError(editor, "Invalid level: " + parts[1]);
                }
            });
            case 21 -> {
                ItemMeta meta = session.getWorkingCopy().getItemMeta();
                if (meta != null) {
                    for (Enchantment e : new ArrayList<>(meta.getEnchants().keySet())) {
                        session.getWorkingCopy().removeEnchantment(e);
                    }
                }
                renderAndOpen(editor, session);
            }
            case 23 -> {
                if (click.isRightClick()) {
                    mutateMeta(session, m -> {
                        if (m instanceof Damageable d) d.setDamage(0);
                    });
                    renderAndOpen(editor, session);
                } else {
                    prompt(editor, session, "<yellow>Enter vanilla damage integer (>= 0):</yellow>", val -> {
                        try {
                            int dmg = Math.max(0, Integer.parseInt(val.trim()));
                            mutateMeta(session, m -> {
                                if (m instanceof Damageable d) d.setDamage(dmg);
                            });
                        } catch (NumberFormatException e) {
                            sendError(editor, "Invalid integer: " + val);
                        }
                    });
                }
            }
            case 25 -> {
                try {
                    session.getWorkingCopy().unsetData(DataComponentTypes.FOOD);
                    session.getWorkingCopy().unsetData(DataComponentTypes.CONSUMABLE);
                    session.getWorkingCopy().unsetData(DataComponentTypes.USE_REMAINDER);
                    session.getWorkingCopy().unsetData(DataComponentTypes.USE_COOLDOWN);
                } catch (Throwable ignored) {
                }
                renderAndOpen(editor, session);
            }
            default -> {
                if (slot >= 28 && slot < 36) {
                    ItemFlag[] flags = ItemFlag.values();
                    int idx = slot - 28;
                    if (idx < flags.length) {
                        ItemFlag flag = flags[idx];
                        mutateMeta(session, m -> {
                            if (m.hasItemFlag(flag)) {
                                m.removeItemFlags(flag);
                            } else {
                                m.addItemFlags(flag);
                            }
                        });
                        renderAndOpen(editor, session);
                    }
                }
            }
        }
    }

    private boolean handlePaginationClick(Player editor, ItemEditSession session, int slot) {
        if (slot == 48 && session.getPage() > 0) {
            session.setPage(session.getPage() - 1);
            renderAndOpen(editor, session);
            return true;
        }
        if (slot == 50) {
            session.setPage(session.getPage() + 1);
            renderAndOpen(editor, session);
            return true;
        }
        return false;
    }

    private void prompt(Player editor, ItemEditSession session, String promptMsg, Consumer<String> onValue) {
        if (chatPromptService == null) {
            sendError(editor, "Chat prompt service is unavailable.");
            return;
        }
        session.setAwaitingChatPrompt(true);
        chatPromptService.startValuePrompt(
                editor,
                promptMsg,
                val -> {
                    session.setAwaitingChatPrompt(false);
                    onValue.accept(val);
                    renderAndOpen(editor, session);
                },
                () -> {
                    session.setAwaitingChatPrompt(false);
                    if (editor.isOnline()) {
                        renderAndOpen(editor, session);
                    }
                }
        );
    }

    private void mutateMeta(ItemEditSession session, Consumer<ItemMeta> mutator) {
        ItemStack copy = session.getWorkingCopy();
        ItemMeta meta = copy.getItemMeta();
        if (meta != null) {
            mutator.accept(meta);
            copy.setItemMeta(meta);
        }
    }

    private List<ContributorFieldRef> collectAddonFields(ItemStack stack) {
        if (metadataRegistry == null || metadataRegistry.isEmpty()) {
            return List.of();
        }
        Optional<StoredItem> storedOpt = itemFactory.toStoredItem(stack);
        if (storedOpt.isEmpty()) {
            return List.of();
        }
        StoredItem stored = storedOpt.get();
        List<ContributorFieldRef> out = new ArrayList<>();
        for (ItemMetadataContributor contributor : metadataRegistry.values()) {
            if (contributor.supports(stored)) {
                List<EditableItemField> fields = contributor.getEditableFields(stored);
                if (fields != null) {
                    for (EditableItemField field : fields) {
                        out.add(new ContributorFieldRef(contributor, field));
                    }
                }
            }
        }
        return out;
    }

    private Object parseFieldValue(EditableItemField field, String raw) {
        String trimmed = raw.trim();
        try {
            return switch (field.type()) {
                case STRING -> raw;
                case INTEGER -> {
                    int v = Integer.parseInt(trimmed);
                    if (field.minValue() != null && v < field.minValue()) yield null;
                    if (field.maxValue() != null && v > field.maxValue()) yield null;
                    yield v;
                }
                case DOUBLE -> {
                    double v = Double.parseDouble(trimmed);
                    if (field.minValue() != null && v < field.minValue()) yield null;
                    if (field.maxValue() != null && v > field.maxValue()) yield null;
                    yield v;
                }
                case BOOLEAN -> Boolean.parseBoolean(trimmed);
                case ENUM -> field.allowedValues().contains(trimmed) ? trimmed : null;
            };
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void fillBorder(Inventory inv) {
        ItemStack filler = button(Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < 9; i++) {
            inv.setItem(i, filler);
            inv.setItem(45 + i, filler);
        }
    }

    private void addPaginationButtons(Inventory inv, int page, int totalItems) {
        if (page > 0) {
            inv.setItem(48, button(Material.ARROW, "<yellow>Previous Page</yellow>", List.of()));
        }
        if ((page + 1) * PAGE_ITEMS < totalItems) {
            inv.setItem(50, button(Material.ARROW, "<yellow>Next Page</yellow>", List.of()));
        }
    }

    private ItemStack backButton() {
        return button(Material.ARROW, "<yellow>Back to Hub</yellow>", List.of());
    }

    private ItemStack button(Material mat, String nameMm, List<String> loreMm) {
        ItemStack stack = new ItemStack(mat, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(miniMessage.deserialize(nameMm).decoration(TextDecoration.ITALIC, false));
            if (loreMm != null && !loreMm.isEmpty()) {
                List<Component> lore = new ArrayList<>(loreMm.size());
                for (String line : loreMm) {
                    lore.add(miniMessage.deserialize(line).decoration(TextDecoration.ITALIC, false));
                }
                meta.lore(lore);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private int getLoreCount(ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        return (meta != null && meta.lore() != null) ? meta.lore().size() : 0;
    }

    private int countPdcTags(ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        return meta != null ? ItemFactory.readTypedPdcTags(meta.getPersistentDataContainer()).size() : 0;
    }

    private void sendInfo(Player player, MessageKey key, String fallbackMm) {
        if (messageService != null && messageService.getCatalog().getTemplate(
                messageService.getCatalog().getDefaultLocale(), key).isPresent()) {
            messageService.sendPrefixedMessage(player, key);
        } else {
            player.sendMessage(miniMessage.deserialize("<gradient:#70e000:#38b000><bold>Croppy</bold></gradient> <dark_gray>» " + fallbackMm));
        }
    }

    private void sendError(Player player, String msg) {
        player.sendMessage(miniMessage.deserialize("<gradient:#70e000:#38b000><bold>Croppy</bold></gradient> <dark_gray>» <red>" + msg + "</red>"));
    }

    private void playSound(Player player, Sound sound) {
        try {
            player.playSound(player.getLocation(), sound, 0.8f, 1.1f);
        } catch (Throwable ignored) {
        }
    }

    private record ContributorFieldRef(ItemMetadataContributor contributor, EditableItemField field) {}
}
