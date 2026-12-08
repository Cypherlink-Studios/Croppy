package dev.darkblade.croppy.platform.paper.item;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.item.ItemMetadataContributor;
import dev.darkblade.croppy.api.item.ItemMetadataRegistry;
import dev.darkblade.croppy.api.item.ItemRegistry;
import dev.darkblade.croppy.api.item.ItemUpdateOptions;
import dev.darkblade.croppy.api.item.ItemUpdateResult;
import dev.darkblade.croppy.api.item.ItemUpdateService;
import dev.darkblade.croppy.api.item.ItemUpdateStatus;
import dev.darkblade.croppy.api.item.PdcTagValue;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.station.StoredItem;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Paper implementation of {@link ItemUpdateService} performing state-preserving synchronization
 * of existing Croppy {@link ItemStack}s against their current {@link ItemDefinition}s.
 */
public class PaperItemUpdateService implements ItemUpdateService {

    /**
     * Result of synchronizing a single {@link ItemStack}.
     *
     * @param status      update outcome status
     * @param resultStack updated stack when {@code status == UPDATED}, otherwise the original stack
     */
    public record SingleUpdateOutcome(ItemUpdateStatus status, ItemStack resultStack) {}

    private static final List<PersistentDataType<?, ?>> PRESERVED_PDC_TYPES = List.of(
            PersistentDataType.STRING,
            PersistentDataType.INTEGER,
            PersistentDataType.LONG,
            PersistentDataType.DOUBLE,
            PersistentDataType.FLOAT,
            PersistentDataType.SHORT,
            PersistentDataType.BYTE,
            PersistentDataType.BOOLEAN,
            PersistentDataType.BYTE_ARRAY,
            PersistentDataType.INTEGER_ARRAY,
            PersistentDataType.LONG_ARRAY,
            PersistentDataType.TAG_CONTAINER
    );

    private final Server server;
    private final ItemFactory itemFactory;
    private final ItemRegistry itemRegistry;
    private final ItemMetadataRegistry metadataRegistry;
    private final CroppyLogger logger;

    public PaperItemUpdateService(
            Server server,
            ItemFactory itemFactory,
            ItemRegistry itemRegistry,
            ItemMetadataRegistry metadataRegistry,
            CroppyLogger logger
    ) {
        this.server = server;
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory cannot be null");
        this.itemRegistry = Objects.requireNonNull(itemRegistry, "itemRegistry cannot be null");
        this.metadataRegistry = metadataRegistry;
        this.logger = logger != null ? logger : NoOpCroppyLogger.INSTANCE;
    }

    @Override
    public ItemUpdateResult updatePlayerInventory(
            UUID playerId,
            Predicate<Key> itemFilter,
            boolean handOnly,
            ItemUpdateOptions options
    ) {
        Objects.requireNonNull(playerId, "playerId cannot be null");
        if (server == null) {
            return ItemUpdateResult.EMPTY;
        }
        Player player = server.getPlayer(playerId);
        if (player == null || !player.isOnline()) {
            return ItemUpdateResult.EMPTY;
        }
        return updatePlayerInventory(player, itemFilter, handOnly, options);
    }

    /**
     * Synchronizes matching Croppy items in the given online {@link Player}'s inventory.
     * Must be called on the server main thread.
     */
    public ItemUpdateResult updatePlayerInventory(
            Player player,
            Predicate<Key> itemFilter,
            boolean handOnly,
            ItemUpdateOptions options
    ) {
        Objects.requireNonNull(player, "player cannot be null");
        Predicate<Key> filter = itemFilter != null ? itemFilter : k -> true;
        ItemUpdateOptions opts = options != null ? options : ItemUpdateOptions.DEFAULT;

        PlayerInventory inventory = player.getInventory();
        if (inventory == null) {
            return ItemUpdateResult.EMPTY;
        }

        if (handOnly) {
            int heldSlot = inventory.getHeldItemSlot();
            ItemStack held = inventory.getItem(heldSlot);
            return updateSlotIfMatches(inventory, heldSlot, held, filter, opts);
        }

        ItemUpdateResult total = ItemUpdateResult.EMPTY;
        int size = inventory.getSize();
        for (int slot = 0; slot < size; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            total = total.merge(updateSlotIfMatches(inventory, slot, stack, filter, opts));
        }
        return total;
    }

    private ItemUpdateResult updateSlotIfMatches(
            PlayerInventory inventory,
            int slot,
            ItemStack stack,
            Predicate<Key> filter,
            ItemUpdateOptions opts
    ) {
        if (stack == null || stack.getType().isAir()) {
            return ItemUpdateResult.EMPTY;
        }
        Optional<Key> idOpt = itemFactory.getItemId(stack);
        if (idOpt.isEmpty()) {
            return ItemUpdateResult.single(ItemUpdateStatus.SKIPPED_NOT_CROPPY);
        }
        Key itemKey = idOpt.get();
        if (!filter.test(itemKey)) {
            return ItemUpdateResult.EMPTY;
        }

        try {
            SingleUpdateOutcome outcome = updateItemStack(stack, opts);
            if (outcome.status() == ItemUpdateStatus.UPDATED && outcome.resultStack() != null) {
                inventory.setItem(slot, outcome.resultStack());
            }
            return ItemUpdateResult.single(outcome.status());
        } catch (Exception e) {
            logger.warn(LogChannel.CORE, "Failed to update item " + itemKey.asString()
                    + " in slot " + slot + ": " + e.getMessage());
            return ItemUpdateResult.single(ItemUpdateStatus.FAILED);
        }
    }

    /**
     * Synchronizes a single {@link ItemStack} against its current {@link ItemDefinition},
     * preserving runtime Croppy/contributor state, vanilla enchantments/damage, and foreign PDC entries.
     */
    public SingleUpdateOutcome updateItemStack(ItemStack original, ItemUpdateOptions options) {
        if (original == null || original.getType().isAir()) {
            return new SingleUpdateOutcome(ItemUpdateStatus.SKIPPED_NOT_CROPPY, original);
        }
        ItemUpdateOptions opts = options != null ? options : ItemUpdateOptions.DEFAULT;

        Optional<Key> idOpt = itemFactory.getItemId(original);
        if (idOpt.isEmpty()) {
            return new SingleUpdateOutcome(ItemUpdateStatus.SKIPPED_NOT_CROPPY, original);
        }
        Key itemKey = idOpt.get();
        Optional<ItemDefinition> defOpt = itemRegistry.get(itemKey);
        if (defOpt.isEmpty()) {
            return new SingleUpdateOutcome(ItemUpdateStatus.SKIPPED_UNREGISTERED, original);
        }
        ItemDefinition definition = defOpt.get();

        // 1. Reconstruct domain StoredItem (quality + all contributor runtime properties)
        Optional<StoredItem> storedOpt = itemFactory.toStoredItem(original);
        if (storedOpt.isEmpty()) {
            return new SingleUpdateOutcome(ItemUpdateStatus.FAILED, original);
        }
        StoredItem stored = storedOpt.get();

        // 2. Capture vanilla metadata and foreign PDC entries from the original stack
        ItemMeta oldMeta = original.getItemMeta();
        Map<Enchantment, Integer> preservedEnchants = Map.of();
        Integer preservedDamage = null;
        Map<NamespacedKey, RawPdcEntry> foreignPdc = Map.of();

        if (oldMeta != null) {
            if (opts.preserveVanillaMetadata()) {
                Map<Enchantment, Integer> enchants = oldMeta.getEnchants();
                if (enchants != null && !enchants.isEmpty()) {
                    preservedEnchants = new LinkedHashMap<>(enchants);
                }
                if (oldMeta instanceof Damageable damageable && damageable.hasDamage()) {
                    preservedDamage = damageable.getDamage();
                }
            }
            if (opts.preserveForeignPdc()) {
                Set<NamespacedKey> managedKeys = collectManagedPdcKeys(definition, stored);
                foreignPdc = extractForeignPdc(oldMeta.getPersistentDataContainer(), managedKeys);
            }
        }

        // 3. Rebuild fresh stack from latest ItemDefinition + StoredItem runtime state
        ItemStack rebuilt = itemFactory.createBukkitItem(stored);
        if (rebuilt == null) {
            return new SingleUpdateOutcome(ItemUpdateStatus.FAILED, original);
        }

        // 4. Re-apply preserved vanilla metadata and foreign PDC entries
        if (!preservedEnchants.isEmpty()) {
            rebuilt.addUnsafeEnchantments(preservedEnchants);
        }

        ItemMeta newMeta = rebuilt.getItemMeta();
        if (newMeta != null) {
            boolean metaChanged = false;
            if (preservedDamage != null && newMeta instanceof Damageable newDamageable) {
                int maxDurability = rebuilt.getType().getMaxDurability();
                if (maxDurability > 0) {
                    newDamageable.setDamage(Math.min(preservedDamage, Math.max(0, maxDurability - 1)));
                    metaChanged = true;
                }
            }
            if (!foreignPdc.isEmpty()) {
                PersistentDataContainer newPdc = newMeta.getPersistentDataContainer();
                if (newPdc != null) {
                    for (Map.Entry<NamespacedKey, RawPdcEntry> entry : foreignPdc.entrySet()) {
                        entry.getValue().writeTo(newPdc, entry.getKey());
                    }
                    metaChanged = true;
                }
            }
            if (metaChanged) {
                rebuilt.setItemMeta(newMeta);
            }
        }

        // 5. Compare rebuilt vs original
        if (rebuilt.equals(original)) {
            return new SingleUpdateOutcome(ItemUpdateStatus.UNCHANGED, original);
        }
        return new SingleUpdateOutcome(ItemUpdateStatus.UPDATED, rebuilt);
    }

    private Set<NamespacedKey> collectManagedPdcKeys(ItemDefinition definition, StoredItem stored) {
        Set<NamespacedKey> managed = new HashSet<>();
        managed.add(itemFactory.getItemIdKey());
        managed.add(itemFactory.getCategoryKey());
        managed.add(itemFactory.getQualityKey());
        managed.add(itemFactory.getPaintingVariantKey());

        for (String yamlKey : definition.pdcProperties().keySet()) {
            managed.add(itemFactory.parseOrMakeKey(yamlKey));
        }

        if (metadataRegistry != null) {
            for (ItemMetadataContributor contributor : metadataRegistry.values()) {
                if (contributor.supports(stored)) {
                    Map<String, PdcTagValue> tags = contributor.serializeTypedMetadata(stored);
                    if (tags != null) {
                        for (String keyStr : tags.keySet()) {
                            managed.add(itemFactory.parseOrMakeKey(keyStr));
                        }
                    }
                }
            }
        }
        return managed;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private Map<NamespacedKey, RawPdcEntry> extractForeignPdc(
            PersistentDataContainer pdc,
            Set<NamespacedKey> managedKeys
    ) {
        if (pdc == null) {
            return Map.of();
        }
        Map<NamespacedKey, RawPdcEntry> foreign = new LinkedHashMap<>();
        for (NamespacedKey key : pdc.getKeys()) {
            if (managedKeys.contains(key)) {
                continue;
            }
            for (PersistentDataType<?, ?> type : PRESERVED_PDC_TYPES) {
                try {
                    Object val = pdc.get(key, (PersistentDataType) type);
                    if (val != null) {
                        foreign.put(key, new RawPdcEntry((PersistentDataType) type, val));
                        break;
                    }
                } catch (IllegalArgumentException | ClassCastException ignored) {
                }
            }
        }
        return foreign;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private record RawPdcEntry(PersistentDataType type, Object value) {
        void writeTo(PersistentDataContainer target, NamespacedKey key) {
            target.set(key, type, value);
        }
    }
}
