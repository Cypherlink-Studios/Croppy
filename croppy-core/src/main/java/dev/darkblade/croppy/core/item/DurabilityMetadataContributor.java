package dev.darkblade.croppy.core.item;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.EditableItemField;
import dev.darkblade.croppy.api.item.ItemMetadataContributor;
import dev.darkblade.croppy.api.item.PdcTagType;
import dev.darkblade.croppy.api.item.PdcTagValue;
import dev.darkblade.croppy.api.station.StoredItem;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Built-in core {@link ItemMetadataContributor} preserving and exposing custom
 * {@code croppy:durability} integer metadata across item updates and GUI edits.
 */
public final class DurabilityMetadataContributor implements ItemMetadataContributor {

    public static final Key KEY = Key.of("croppy", "durability_metadata");
    public static final String PDC_DURABILITY = "croppy:durability";
    public static final String PROP_DURABILITY = "croppy:durability";
    public static final String FIELD_DURABILITY = "durability";

    @Override
    public Key getKey() {
        return KEY;
    }

    @Override
    public boolean supports(StoredItem item) {
        return item != null && item.properties().containsKey(PROP_DURABILITY);
    }

    @Override
    public Map<String, PdcTagValue> serializeTypedMetadata(StoredItem item) {
        if (!supports(item)) {
            return Map.of();
        }
        int durability = parseInt(item.properties().get(PROP_DURABILITY), 0);
        return Map.of(PDC_DURABILITY, PdcTagValue.ofInt(Math.max(0, durability)));
    }

    @Override
    public Map<String, Object> deserializeTypedMetadata(Key itemKey, Map<String, PdcTagValue> pdcTags) {
        if (pdcTags == null || !pdcTags.containsKey(PDC_DURABILITY)) {
            return Map.of();
        }
        PdcTagValue raw = pdcTags.get(PDC_DURABILITY);
        if (raw == null) {
            return Map.of();
        }
        if (raw.type() == PdcTagType.INTEGER || raw.type() == PdcTagType.LONG) {
            return Map.of(PROP_DURABILITY, Math.max(0, raw.asInt()));
        }
        if (raw.type() == PdcTagType.STRING) {
            try {
                return Map.of(PROP_DURABILITY, Math.max(0, Integer.parseInt(raw.asString().trim())));
            } catch (NumberFormatException ignored) {
                return Map.of();
            }
        }
        return Map.of();
    }

    @Override
    public List<EditableItemField> getEditableFields(StoredItem item) {
        if (!supports(item)) {
            return List.of();
        }
        int current = parseInt(item.properties().get(PROP_DURABILITY), 0);
        return List.of(EditableItemField.ofInt(
                FIELD_DURABILITY,
                "Custom Durability",
                current,
                0,
                null,
                "Remaining custom durability uses"
        ));
    }

    @Override
    public Optional<StoredItem> applyFieldEdit(StoredItem item, String fieldKey, Object newValue) {
        if (item == null || !FIELD_DURABILITY.equals(fieldKey) || newValue == null) {
            return Optional.empty();
        }
        int parsed;
        if (newValue instanceof Number n) {
            parsed = n.intValue();
        } else {
            try {
                parsed = Integer.parseInt(String.valueOf(newValue).trim());
            } catch (NumberFormatException e) {
                return Optional.empty();
            }
        }
        int clamped = Math.max(0, parsed);
        Map<String, Object> updatedProps = new LinkedHashMap<>(item.properties());
        updatedProps.put(PROP_DURABILITY, clamped);
        return Optional.of(new StoredItem(item.itemKey(), item.amount(), item.quality(), updatedProps));
    }

    private static int parseInt(Object raw, int fallback) {
        if (raw instanceof Number n) {
            return n.intValue();
        }
        if (raw != null) {
            try {
                return Integer.parseInt(String.valueOf(raw).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }
}
