package dev.darkblade.croppy.platform.paper.command.selector;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Immutable reference to a target slot in a {@link PlayerInventory},
 * supporting {@code mainhand}, {@code offhand}, armor aliases, and numeric indices {@code 0..40}.
 */
public record InventorySlotRef(SlotKind kind, int numericIndex, String displayLabel) {

    public enum SlotKind {
        MAIN_HAND,
        OFF_HAND,
        HELMET,
        CHESTPLATE,
        LEGGINGS,
        BOOTS,
        INDEX
    }

    public static final int MIN_SLOT = 0;
    public static final int MAX_SLOT = 40;

    public static final InventorySlotRef MAIN_HAND = new InventorySlotRef(SlotKind.MAIN_HAND, -1, "mainhand");
    public static final InventorySlotRef OFF_HAND = new InventorySlotRef(SlotKind.OFF_HAND, 40, "offhand");
    public static final InventorySlotRef HELMET = new InventorySlotRef(SlotKind.HELMET, 39, "helmet");
    public static final InventorySlotRef CHESTPLATE = new InventorySlotRef(SlotKind.CHESTPLATE, 38, "chestplate");
    public static final InventorySlotRef LEGGINGS = new InventorySlotRef(SlotKind.LEGGINGS, 37, "leggings");
    public static final InventorySlotRef BOOTS = new InventorySlotRef(SlotKind.BOOTS, 36, "boots");

    private static final List<String> ALIAS_SUGGESTIONS = List.of(
            "mainhand", "offhand", "helmet", "chestplate", "leggings", "boots"
    );

    /**
     * Parses a raw slot token. Blank or {@code null} defaults to {@link #MAIN_HAND}.
     */
    public static Optional<InventorySlotRef> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.of(MAIN_HAND);
        }
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        return switch (norm) {
            case "mainhand", "main", "hand" -> Optional.of(MAIN_HAND);
            case "offhand", "off" -> Optional.of(OFF_HAND);
            case "helmet", "head" -> Optional.of(HELMET);
            case "chestplate", "chest" -> Optional.of(CHESTPLATE);
            case "leggings", "legs" -> Optional.of(LEGGINGS);
            case "boots", "feet" -> Optional.of(BOOTS);
            default -> {
                try {
                    int idx = Integer.parseInt(norm);
                    if (idx < MIN_SLOT || idx > MAX_SLOT) {
                        yield Optional.empty();
                    }
                    yield Optional.of(new InventorySlotRef(SlotKind.INDEX, idx, "slot " + idx));
                } catch (NumberFormatException e) {
                    yield Optional.empty();
                }
            }
        };
    }

    public int resolveSlotIndex(PlayerInventory inventory) {
        return switch (kind) {
            case MAIN_HAND -> inventory.getHeldItemSlot();
            case OFF_HAND -> 40;
            case HELMET -> 39;
            case CHESTPLATE -> 38;
            case LEGGINGS -> 37;
            case BOOTS -> 36;
            case INDEX -> numericIndex;
        };
    }

    public ItemStack getItem(PlayerInventory inventory) {
        if (inventory == null) {
            return null;
        }
        return switch (kind) {
            case MAIN_HAND -> inventory.getItemInMainHand();
            case OFF_HAND -> inventory.getItemInOffHand();
            case HELMET -> inventory.getHelmet();
            case CHESTPLATE -> inventory.getChestplate();
            case LEGGINGS -> inventory.getLeggings();
            case BOOTS -> inventory.getBoots();
            case INDEX -> inventory.getItem(numericIndex);
        };
    }

    public void setItem(PlayerInventory inventory, ItemStack stack) {
        if (inventory == null) {
            return;
        }
        switch (kind) {
            case MAIN_HAND -> inventory.setItemInMainHand(stack);
            case OFF_HAND -> inventory.setItemInOffHand(stack);
            case HELMET -> inventory.setHelmet(stack);
            case CHESTPLATE -> inventory.setChestplate(stack);
            case LEGGINGS -> inventory.setLeggings(stack);
            case BOOTS -> inventory.setBoots(stack);
            case INDEX -> inventory.setItem(numericIndex, stack);
        }
    }

    public static List<String> suggestions() {
        return ALIAS_SUGGESTIONS;
    }
}
