package dev.darkblade.croppy.core.sound;

import dev.darkblade.croppy.api.identifier.Key;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Pure Java normalizer converting custom namespaced keys, dot-delimited vanilla keys,
 * and legacy uppercase Bukkit {@code Sound} enum identifiers into canonical lowercase {@link Key}s.
 */
public final class SoundKeyNormalizer {

    private static final String MINECRAFT_NAMESPACE = "minecraft";

    /**
     * Exact lookup table for multi-word vanilla sound keys whose legacy Bukkit enum names
     * cannot be reconstructed unambiguously by replacing underscores with dots.
     */
    private static final Map<String, String> LEGACY_ENUM_MAP = Map.ofEntries(
            Map.entry("BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE", "block.bubble_column.upwards_inside"),
            Map.entry("BLOCK_BUBBLE_COLUMN_UPWARDS_AMBIENT", "block.bubble_column.upwards_ambient"),
            Map.entry("BLOCK_BUBBLE_COLUMN_WHIRLPOOL_INSIDE", "block.bubble_column.whirlpool_inside"),
            Map.entry("BLOCK_BUBBLE_COLUMN_WHIRLPOOL_AMBIENT", "block.bubble_column.whirlpool_ambient"),
            Map.entry("BLOCK_BUBBLE_COLUMN_BUBBLE_POP", "block.bubble_column.bubble_pop"),
            Map.entry("BLOCK_BREWING_STAND_BREW", "block.brewing_stand.brew"),
            Map.entry("BLOCK_CAMPFIRE_CRACKLE", "block.campfire.crackle"),
            Map.entry("BLOCK_CHEST_OPEN", "block.chest.open"),
            Map.entry("BLOCK_CHEST_CLOSE", "block.chest.close"),
            Map.entry("BLOCK_COMPOSTER_FILL_SUCCESS", "block.composter.fill_success"),
            Map.entry("BLOCK_COMPOSTER_FILL", "block.composter.fill"),
            Map.entry("BLOCK_DISPENSER_FAIL", "block.dispenser.fail"),
            Map.entry("BLOCK_ENCHANTMENT_TABLE_USE", "block.enchantment_table.use"),
            Map.entry("BLOCK_FIRE_AMBIENT", "block.fire.ambient"),
            Map.entry("BLOCK_FIRE_EXTINGUISH", "block.fire.extinguish"),
            Map.entry("BLOCK_GRINDSTONE_USE", "block.grindstone.use"),
            Map.entry("BLOCK_IRON_TRAPDOOR_CLOSE", "block.iron_trapdoor.close"),
            Map.entry("BLOCK_IRON_TRAPDOOR_OPEN", "block.iron_trapdoor.open"),
            Map.entry("BLOCK_NOTE_BLOCK_BASS", "block.note_block.bass"),
            Map.entry("BLOCK_NOTE_BLOCK_CHIME", "block.note_block.chime"),
            Map.entry("BLOCK_NOTE_BLOCK_PLING", "block.note_block.pling"),
            Map.entry("BLOCK_SWEET_BERRY_BUSH_PICK_BERRIES", "block.sweet_berry_bush.pick_berries"),
            Map.entry("ENTITY_GENERIC_BURN", "entity.generic.burn"),
            Map.entry("ENTITY_GENERIC_DRINK", "entity.generic.drink"),
            Map.entry("ENTITY_GENERIC_EAT", "entity.generic.eat"),
            Map.entry("ENTITY_ITEM_BREAK", "entity.item.break"),
            Map.entry("ENTITY_ITEM_FRAME_ADD_ITEM", "entity.item_frame.add_item"),
            Map.entry("ENTITY_ITEM_FRAME_REMOVE_ITEM", "entity.item_frame.remove_item"),
            Map.entry("ENTITY_ITEM_PICKUP", "entity.item.pickup"),
            Map.entry("ENTITY_PLAYER_HURT_ON_FIRE", "entity.player.hurt_on_fire"),
            Map.entry("ENTITY_PLAYER_LEVELUP", "entity.player.levelup"),
            Map.entry("ENTITY_SHEEP_SHEAR", "entity.sheep.shear"),
            Map.entry("ITEM_BONE_MEAL_USE", "item.bone_meal.use"),
            Map.entry("ITEM_BOOK_PAGE_TURN", "item.book.page_turn"),
            Map.entry("ITEM_BOTTLE_FILL", "item.bottle.fill"),
            Map.entry("ITEM_BOTTLE_EMPTY", "item.bottle.empty"),
            Map.entry("ITEM_BUCKET_EMPTY", "item.bucket.empty"),
            Map.entry("ITEM_BUCKET_FILL", "item.bucket.fill"),
            Map.entry("ITEM_CHORUS_FRUIT_TELEPORT", "item.chorus_fruit.teleport"),
            Map.entry("ITEM_FLINTANDSTEEL_USE", "item.flintandsteel.use"),
            Map.entry("ITEM_LODESTONE_COMPASS_LOCK", "item.lodestone_compass.lock"),
            Map.entry("UI_BUTTON_CLICK", "ui.button.click"),
            Map.entry("UI_TOAST_CHALLENGE_COMPLETE", "ui.toast.challenge_complete")
    );

    private SoundKeyNormalizer() {
    }

    /**
     * Normalizes a raw sound string into a canonical {@link Key}, defaulting unnamespaced keys
     * to {@code minecraft}.
     *
     * @param rawSound raw sound identifier string
     * @return normalized {@link Key}, or empty if blank or invalid
     */
    public static Optional<Key> normalize(String rawSound) {
        return normalize(rawSound, MINECRAFT_NAMESPACE);
    }

    /**
     * Normalizes a raw sound string into a canonical {@link Key}.
     *
     * <p>Rules:
     * <ul>
     *   <li>Namespaced inputs (containing {@code :}) are lowercased and parsed directly.</li>
     *   <li>Legacy uppercase Bukkit enum identifiers (no {@code :}, no {@code .}, contains {@code _}
     *       and matches uppercase enum form) resolve to {@code minecraft:<dot.separated>}.</li>
     *   <li>Unnamespaced dot-delimited vanilla keys (e.g., {@code block.grass.break}) resolve under
     *       {@code defaultNamespace} (typically {@code minecraft} for sound targets).</li>
     * </ul>
     *
     * @param rawSound         raw sound identifier string
     * @param defaultNamespace fallback namespace for unnamespaced non-legacy strings
     * @return normalized {@link Key}, or empty if blank or invalid
     */
    public static Optional<Key> normalize(String rawSound, String defaultNamespace) {
        if (rawSound == null || rawSound.isBlank()) {
            return Optional.empty();
        }
        String trimmed = rawSound.trim();
        String fallbackNs = (defaultNamespace == null || defaultNamespace.isBlank())
                ? MINECRAFT_NAMESPACE
                : defaultNamespace.trim().toLowerCase(Locale.ROOT);

        try {
            if (trimmed.contains(":")) {
                return Optional.of(Key.parse(trimmed.toLowerCase(Locale.ROOT)));
            }

            if (isLegacyEnumName(trimmed)) {
                String upper = trimmed.toUpperCase(Locale.ROOT);
                String mapped = LEGACY_ENUM_MAP.get(upper);
                if (mapped != null) {
                    return Optional.of(Key.of(MINECRAFT_NAMESPACE, mapped));
                }
                return Optional.of(Key.of(MINECRAFT_NAMESPACE, upper.toLowerCase(Locale.ROOT).replace('_', '.')));
            }

            return Optional.of(Key.of(fallbackNs, trimmed.toLowerCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /**
     * Convenience helper returning the canonical {@code namespace:value} string form.
     *
     * @param rawSound raw sound identifier string
     * @return normalized string form, or empty if invalid
     */
    public static Optional<String> normalizeToString(String rawSound) {
        return normalize(rawSound).map(Key::asString);
    }

    private static boolean isLegacyEnumName(String value) {
        if (value.indexOf('.') >= 0 || value.indexOf('_') < 0) {
            return false;
        }
        boolean hasUppercaseLetter = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= 'a' && c <= 'z') {
                return false;
            }
            if (c >= 'A' && c <= 'Z') {
                hasUppercaseLetter = true;
            }
        }
        return hasUppercaseLetter;
    }
}
