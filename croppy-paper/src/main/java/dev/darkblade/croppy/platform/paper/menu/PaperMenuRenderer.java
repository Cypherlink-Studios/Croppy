package dev.darkblade.croppy.platform.paper.menu;

import dev.darkblade.croppy.api.expression.EvaluationContext;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.i18n.MessageKey;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.menu.MenuDefinition;
import dev.darkblade.croppy.api.menu.MenuItemTemplate;
import dev.darkblade.croppy.api.menu.SlotDefinition;
import dev.darkblade.croppy.api.menu.SlotType;
import dev.darkblade.croppy.api.station.StationInstance;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.api.station.component.StorageComponent;
import dev.darkblade.croppy.core.menu.MenuExpressionEvaluator;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Service responsible for constructing Bukkit {@link Inventory} containers from {@link MenuDefinition}
 * layouts and synchronizing domain state.
 */
public class PaperMenuRenderer {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{([a-zA-Z0-9_.-]+)\\}");

    private final ItemFactory itemFactory;
    private final PaperMessageService messageService;
    private final MiniMessage miniMessage;

    public PaperMenuRenderer(ItemFactory itemFactory) {
        this(itemFactory, itemFactory != null ? itemFactory.getMessageService() : null);
    }

    public PaperMenuRenderer(ItemFactory itemFactory, PaperMessageService messageService) {
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory cannot be null");
        this.messageService = messageService;
        this.miniMessage = MiniMessage.miniMessage();
    }

    /**
     * Constructs and populates a new Bukkit {@link Inventory} for the specified holder.
     *
     * @param holder menu holder
     * @return constructed and populated inventory
     */
    public Inventory createInventory(PaperMenuHolder holder) {
        Objects.requireNonNull(holder, "holder cannot be null");
        MenuDefinition menu = holder.getMenu();
        PaperMessageService activeMsg = resolveMessageService();
        LocaleRef locale = resolveLocale(holder.getContext(), activeMsg);
        String namespace = menu.getKey().namespace();

        String localizedTitle = (activeMsg != null)
                ? activeMsg.resolveContentText(locale, "menu", menu.getKey(), "title", menu.title())
                : menu.title();
        String rawTitle = replacePlaceholders(localizedTitle, holder.getContext());
        Component titleComponent = deserializeMenuText(activeMsg, holder.getContext(), namespace, rawTitle)
                .decoration(TextDecoration.ITALIC, false);
        Inventory inv = Bukkit.createInventory(holder, menu.size(), titleComponent);
        holder.setInventory(inv);

        // 1. Fill base static & conditional slots
        int totalSlots = menu.size();
        for (int i = 0; i < totalSlots; i++) {
            final int slotIndex = i;
            Optional<SlotDefinition> slotOpt = menu.getSlotAt(slotIndex);
            if (slotOpt.isEmpty()) {
                continue;
            }
            SlotDefinition slot = slotOpt.get();
            if (slot.type() == SlotType.DECORATION) {
                slot.getDefaultTemplate().ifPresent(t -> inv.setItem(slotIndex, renderTemplate(t, holder.getContext(), namespace)));
            } else if (slot.type() == SlotType.ACTION || slot.type() == SlotType.STATUS) {
                Optional<MenuItemTemplate> template = MenuExpressionEvaluator.resolveTemplate(slot, holder.getContext());
                template.ifPresent(t -> inv.setItem(slotIndex, renderTemplate(t, holder.getContext(), namespace)));
            }
        }

        // 2. Synchronize station storage contents if station is present
        if (holder.getStation().isPresent()) {
            populateStorageContents(holder);
        }

        return inv;
    }

    /**
     * Populates input and output slots in the menu inventory from the station's {@link StorageComponent}.
     *
     * @param holder the menu holder
     */
    public void populateStorageContents(PaperMenuHolder holder) {
        Optional<StationInstance> stationOpt = holder.getStation();
        if (stationOpt.isEmpty()) {
            return;
        }

        StationInstance station = stationOpt.get();
        Inventory inv = holder.getInventory();
        if (inv == null) {
            return;
        }

        Optional<StorageComponent> storageOpt = station.getComponent(StorageComponent.class);
        if (storageOpt.isEmpty()) {
            return;
        }

        StorageComponent storage = storageOpt.get();
        MenuDefinition menu = holder.getMenu();

        // 1. Populate INPUT slots
        List<Integer> inputSlots = menu.getSlotsForType(SlotType.INPUT);
        List<StoredItem> inputs = storage.getInputs();
        for (int i = 0; i < inputSlots.size(); i++) {
            int slot = inputSlots.get(i);
            if (i < inputs.size()) {
                inv.setItem(slot, createBukkitItem(inputs.get(i)));
            } else {
                inv.setItem(slot, null);
            }
        }

        // 2. Populate OUTPUT slots
        List<Integer> outputSlots = menu.getSlotsForType(SlotType.OUTPUT);
        List<StoredItem> outputs = storage.getOutputs();
        for (int i = 0; i < outputSlots.size(); i++) {
            int slot = outputSlots.get(i);
            if (i < outputs.size()) {
                inv.setItem(slot, createBukkitItem(outputs.get(i)));
            } else {
                inv.setItem(slot, null);
            }
        }
    }

    /**
     * Populates only the output slots in the menu inventory from the station's {@link StorageComponent}.
     *
     * @param holder the menu holder
     */
    public void populateOutputContents(PaperMenuHolder holder) {
        Optional<StationInstance> stationOpt = holder.getStation();
        if (stationOpt.isEmpty()) {
            return;
        }

        StationInstance station = stationOpt.get();
        Inventory inv = holder.getInventory();
        if (inv == null) {
            return;
        }

        Optional<StorageComponent> storageOpt = station.getComponent(StorageComponent.class);
        if (storageOpt.isEmpty()) {
            return;
        }

        StorageComponent storage = storageOpt.get();
        MenuDefinition menu = holder.getMenu();

        List<Integer> outputSlots = menu.getSlotsForType(SlotType.OUTPUT);
        List<StoredItem> outputs = storage.getOutputs();
        for (int i = 0; i < outputSlots.size(); i++) {
            int slot = outputSlots.get(i);
            if (i < outputs.size()) {
                inv.setItem(slot, createBukkitItem(outputs.get(i)));
            } else {
                inv.setItem(slot, null);
            }
        }
    }

    /**
     * Refreshes dynamic status and action indicators in the menu without rebuilding the container.
     *
     * @param holder the menu holder
     */
    public void refreshDynamicSlots(PaperMenuHolder holder) {
        Inventory inv = holder.getInventory();
        if (inv == null) {
            return;
        }

        MenuDefinition menu = holder.getMenu();
        String namespace = menu.getKey().namespace();

        // Refresh STATUS slots
        for (int slot : menu.getSlotsForType(SlotType.STATUS)) {
            menu.getSlotAt(slot).ifPresent(slotDef -> {
                Optional<MenuItemTemplate> template = MenuExpressionEvaluator.resolveTemplate(slotDef, holder.getContext());
                ItemStack item = template.map(t -> renderTemplate(t, holder.getContext(), namespace)).orElse(null);
                inv.setItem(slot, item);
            });
        }

        // Refresh ACTION slots (in case conditional templates apply)
        for (int slot : menu.getSlotsForType(SlotType.ACTION)) {
            menu.getSlotAt(slot).ifPresent(slotDef -> {
                Optional<MenuItemTemplate> template = MenuExpressionEvaluator.resolveTemplate(slotDef, holder.getContext());
                ItemStack item = template.map(t -> renderTemplate(t, holder.getContext(), namespace)).orElse(null);
                inv.setItem(slot, item);
            });
        }

        // Keep storage contents synchronized
        if (holder.getStation().isPresent()) {
            populateStorageContents(holder);
        }
    }

    /**
     * Renders an {@link ItemStack} from a {@link MenuItemTemplate} resolving MiniMessage formatting and placeholders.
     *
     * @param template template definition
     * @param context  evaluation context
     * @return constructed ItemStack
     */
    public ItemStack renderTemplate(MenuItemTemplate template, EvaluationContext context) {
        return renderTemplate(template, context, MessageKey.DEFAULT_NAMESPACE);
    }

    /**
     * Renders an {@link ItemStack} from a {@link MenuItemTemplate} resolving {@code <i18n:...>} tags,
     * placeholders, and MiniMessage formatting for the viewing player's locale.
     */
    public ItemStack renderTemplate(MenuItemTemplate template, EvaluationContext context, String defaultNamespace) {
        Objects.requireNonNull(template, "template cannot be null");
        Material mat = resolveMaterial(template.material());
        ItemStack item = new ItemStack(mat, template.amount());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        PaperMessageService activeMsg = resolveMessageService();
        LocaleRef locale = resolveLocale(context, activeMsg);
        String ns = (defaultNamespace == null || defaultNamespace.isBlank()) ? MessageKey.DEFAULT_NAMESPACE : defaultNamespace;
        EvaluationContext displayContext = localizeDisplayContext(context, activeMsg, locale);

        if (template.displayName() != null && !template.displayName().isBlank()) {
            String localized = (activeMsg != null)
                    ? activeMsg.resolveInline(locale, ns, template.displayName())
                    : template.displayName();
            String resolved = replacePlaceholders(localized, displayContext);
            meta.displayName(deserializeMenuText(activeMsg, displayContext, ns, resolved).decoration(TextDecoration.ITALIC, false));
        }

        if (!template.lore().isEmpty()) {
            List<String> rawLines = (activeMsg != null)
                    ? activeMsg.resolveInlineLines(locale, ns, template.lore())
                    : template.lore();
            List<Component> lore = new ArrayList<>(rawLines.size());
            for (String line : rawLines) {
                String resolved = replacePlaceholders(line, displayContext);
                for (String splitLine : resolved.split("\n", -1)) {
                    lore.add(deserializeMenuText(activeMsg, displayContext, ns, splitLine).decoration(TextDecoration.ITALIC, false));
                }
            }
            meta.lore(lore);
        }

        if (template.customModelData() > 0) {
            meta.setCustomModelData(template.customModelData());
        }

        if (template.glow()) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        item.setItemMeta(meta);
        return item;
    }

    private PaperMessageService resolveMessageService() {
        return messageService != null ? messageService : itemFactory.getMessageService();
    }

    private EvaluationContext localizeDisplayContext(EvaluationContext context, PaperMessageService activeMsg, LocaleRef locale) {
        if (context == null || activeMsg == null) {
            return context;
        }
        EvaluationContext display = context;
        Optional<Object> stationZone = context.getVariable("station.thermal_zone");
        if (stationZone.isPresent()) {
            display = display.with("station.thermal_zone",
                    activeMsg.resolveThermalZoneLabel(locale, stationZone.get().toString()));
        }
        Optional<Object> thermalZone = context.getVariable("thermal.zone");
        if (thermalZone.isPresent()) {
            display = display.with("thermal.zone",
                    activeMsg.resolveThermalZoneLabel(locale, thermalZone.get().toString()));
        }
        return display;
    }

    private Component deserializeMenuText(PaperMessageService activeMsg, EvaluationContext context, String defaultNamespace, String text) {
        if (activeMsg == null) {
            return miniMessage.deserialize(text);
        }
        Player viewer = resolveViewerPlayer(context);
        return activeMsg.deserialize(viewer, defaultNamespace, text);
    }

    private Player resolveViewerPlayer(EvaluationContext context) {
        if (context != null) {
            Optional<Object> playerObj = context.getVariable("player");
            if (playerObj.isPresent() && playerObj.get() instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    private LocaleRef resolveLocale(EvaluationContext context, PaperMessageService activeMsg) {
        Player player = resolveViewerPlayer(context);
        if (player != null) {
            return LocaleRef.from(player.locale());
        }
        return activeMsg != null ? activeMsg.getCatalog().getDefaultLocale() : LocaleRef.EN_US;
    }

    /**
     * Creates an ItemStack representing a stored domain item.
     *
     * @param stored domain stored item
     * @return constructed Bukkit ItemStack
     */
    public ItemStack createBukkitItem(StoredItem stored) {
        return itemFactory.createBukkitItem(stored);
    }

    /**
     * Resolves namespaced key or material string into a Bukkit {@link Material}.
     */
    public Material resolveMaterial(String raw) {
        if (raw == null || raw.isBlank()) {
            return Material.BARRIER;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("MINECRAFT:")) {
            normalized = normalized.substring("MINECRAFT:".length());
        }
        Material mat = Material.matchMaterial(normalized);
        return (mat != null) ? mat : Material.STONE;
    }

    /**
     * Replaces `{variable}` tokens with values from the {@link EvaluationContext}.
     */
    public static String replacePlaceholders(String text, EvaluationContext context) {
        if (text == null || text.isBlank() || context == null) {
            return (text == null) ? "" : text;
        }

        Matcher matcher = PLACEHOLDER_PATTERN.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String varName = matcher.group(1);
            Optional<Object> val = context.getVariable(varName);
            String replacement = val.map(Object::toString).orElse("");
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
