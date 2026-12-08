package dev.darkblade.croppy.api.item;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.identifier.Keyed;
import dev.darkblade.croppy.api.station.StoredItem;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Platform-independent contributor bridging domain {@link StoredItem} metadata
 * (such as batch identifiers or custom properties) to item persistent data tags and MiniMessage lore.
 */
public interface ItemMetadataContributor extends Keyed {

    /**
     * Returns whether this contributor applies to the given {@link StoredItem}.
     *
     * @param item stored item
     * @return true if this contributor should serialize/format metadata for the item
     */
    boolean supports(StoredItem item);

    /**
     * Serializes domain properties from {@code item} into string key-value pairs
     * to be stored in platform persistent data. Keys should be namespaced (e.g. {@code "brewery:batch_id"}).
     *
     * @param item stored item
     * @return map of namespaced string keys to string values
     */
    default Map<String, String> serializeMetadata(StoredItem item) {
        return Map.of();
    }

    /**
     * Formats optional MiniMessage lore lines to append when constructing the item stack.
     *
     * @param item stored item
     * @return MiniMessage lore lines
     */
    default List<String> formatLore(StoredItem item) {
        return List.of();
    }

    /**
     * Formats optional MiniMessage lore lines for the specified target {@link LocaleRef}.
     * Defaults to {@link #formatLore(StoredItem)} for backwards compatibility.
     *
     * @param item   stored item
     * @param locale target locale reference
     * @return MiniMessage lore lines
     */
    default List<String> formatLore(StoredItem item, LocaleRef locale) {
        return formatLore(item);
    }

    /**
     * Extracts domain properties from platform persistent data tags when reconstructing a {@link StoredItem}.
     *
     * @param itemKey item key
     * @param pdcTags namespaced string tags present on the item
     * @return extracted property entries to merge into {@link StoredItem#properties()}
     */
    default Map<String, Object> deserializeMetadata(dev.darkblade.croppy.api.identifier.Key itemKey, Map<String, String> pdcTags) {
        return Map.of();
    }

    /**
     * Optionally resolves an override {@code item_model} key for the constructed item stack.
     *
     * @param item stored item
     * @return optional item model key (e.g. {@code brewery:item/apple_cider_small})
     */
    default Optional<Key> resolveItemModel(StoredItem item) {
        return Optional.empty();
    }

    /**
     * Optionally resolves a MiniMessage display name override for the constructed item stack.
     *
     * @param item stored item
     * @return optional MiniMessage display name
     */
    default Optional<String> resolveDisplayName(StoredItem item) {
        return Optional.empty();
    }

    /**
     * Optionally resolves a MiniMessage display name override for the specified target {@link LocaleRef}.
     * Defaults to {@link #resolveDisplayName(StoredItem)} for backwards compatibility.
     *
     * @param item   stored item
     * @param locale target locale reference
     * @return optional MiniMessage display name
     */
    default Optional<String> resolveDisplayName(StoredItem item, LocaleRef locale) {
        return resolveDisplayName(item);
    }

    /**
     * Optionally resolves dynamic {@link ConsumableProperties} for the constructed item stack,
     * overriding or supplementing static {@link ItemDefinition} consumable defaults.
     *
     * @param item stored item
     * @return optional dynamic consumable properties
     */
    default Optional<ConsumableProperties> resolveConsumableProperties(StoredItem item) {
        return Optional.empty();
    }

    /**
     * Optionally resolves a dynamic max stack size override (e.g. {@code 1} for unique stateful containers)
     * for the constructed item stack.
     *
     * @param item stored item
     * @return optional max stack size in {@code [1, 99]}
     */
    default Optional<Integer> resolveMaxStackSize(StoredItem item) {
        return Optional.empty();
    }

    /**
     * Serializes domain properties from {@code item} into typed key-value PDC entries.
     * Defaults to wrapping {@link #serializeMetadata(StoredItem)} values as {@link PdcTagType#STRING}
     * for full backwards compatibility.
     *
     * @param item stored item
     * @return map of namespaced keys to typed {@link PdcTagValue}s
     */
    default Map<String, PdcTagValue> serializeTypedMetadata(StoredItem item) {
        Map<String, String> stringTags = serializeMetadata(item);
        if (stringTags == null || stringTags.isEmpty()) {
            return Map.of();
        }
        Map<String, PdcTagValue> typed = new LinkedHashMap<>(stringTags.size());
        for (Map.Entry<String, String> entry : stringTags.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                typed.put(entry.getKey(), PdcTagValue.ofString(entry.getValue()));
            }
        }
        return typed;
    }

    /**
     * Extracts domain properties from typed platform persistent data tags when reconstructing a {@link StoredItem}.
     * Defaults to extracting {@link PdcTagType#STRING} entries and delegating to
     * {@link #deserializeMetadata(Key, Map)} for full backwards compatibility.
     *
     * @param itemKey item key
     * @param pdcTags namespaced typed tags present on the item
     * @return extracted property entries to merge into {@link StoredItem#properties()}
     */
    default Map<String, Object> deserializeTypedMetadata(Key itemKey, Map<String, PdcTagValue> pdcTags) {
        if (pdcTags == null || pdcTags.isEmpty()) {
            return Map.of();
        }
        Map<String, String> stringTags = new LinkedHashMap<>();
        for (Map.Entry<String, PdcTagValue> entry : pdcTags.entrySet()) {
            PdcTagValue val = entry.getValue();
            if (val != null && val.type() == PdcTagType.STRING) {
                stringTags.put(entry.getKey(), val.asString());
            }
        }
        if (stringTags.isEmpty()) {
            return Map.of();
        }
        return deserializeMetadata(itemKey, stringTags);
    }

    /**
     * Returns declarative editable field descriptors exposed by this contributor for {@code item}
     * in the interactive GUI item editor or programmatic APIs.
     *
     * @param item stored item
     * @return list of editable field descriptors (empty by default)
     */
    default List<EditableItemField> getEditableFields(StoredItem item) {
        return List.of();
    }

    /**
     * Applies an edit to a field previously declared by {@link #getEditableFields(StoredItem)},
     * returning the updated {@link StoredItem} if this contributor handled the field.
     *
     * @param item     current stored item
     * @param fieldKey field identifier from {@link EditableItemField#key()}
     * @param newValue validated new value
     * @return optional updated {@link StoredItem}, or empty if unhandled
     */
    default Optional<StoredItem> applyFieldEdit(StoredItem item, String fieldKey, Object newValue) {
        return Optional.empty();
    }
}
