package dev.darkblade.croppy.api.item;

import java.util.List;
import java.util.Objects;

/**
 * Declarative, platform-independent descriptor for a runtime item field exposed by an
 * {@link ItemMetadataContributor} for editing in the GUI item editor or programmatic APIs.
 *
 * @param key           stable field identifier passed back to {@link ItemMetadataContributor#applyFieldEdit}
 * @param displayName   human-readable or MiniMessage label shown to the administrator
 * @param type          field value type
 * @param currentValue  current value (nullable if unset)
 * @param minValue      optional inclusive minimum bound for numeric fields
 * @param maxValue      optional inclusive maximum bound for numeric fields
 * @param allowedValues non-empty allowed values when {@code type == ENUM}, otherwise empty
 * @param readOnly      whether the field is informational only
 * @param description   optional short helper description
 */
public record EditableItemField(
        String key,
        String displayName,
        EditableFieldType type,
        Object currentValue,
        Double minValue,
        Double maxValue,
        List<String> allowedValues,
        boolean readOnly,
        String description
) {

    public EditableItemField {
        Objects.requireNonNull(key, "key cannot be null");
        if (key.isBlank()) {
            throw new IllegalArgumentException("key cannot be blank");
        }
        Objects.requireNonNull(displayName, "displayName cannot be null");
        Objects.requireNonNull(type, "type cannot be null");
        allowedValues = allowedValues != null ? List.copyOf(allowedValues) : List.of();
        if (type == EditableFieldType.ENUM && allowedValues.isEmpty()) {
            throw new IllegalArgumentException("ENUM field '" + key + "' must define non-empty allowedValues");
        }
        if (minValue != null && maxValue != null && minValue > maxValue) {
            throw new IllegalArgumentException("minValue (" + minValue + ") cannot exceed maxValue (" + maxValue + ")");
        }
        description = description != null ? description : "";
    }

    public static EditableItemField ofInt(String key, String displayName, int currentValue, Integer min, Integer max, String description) {
        return new EditableItemField(
                key,
                displayName,
                EditableFieldType.INTEGER,
                currentValue,
                min != null ? min.doubleValue() : null,
                max != null ? max.doubleValue() : null,
                List.of(),
                false,
                description
        );
    }

    public static EditableItemField ofDouble(String key, String displayName, double currentValue, Double min, Double max, String description) {
        return new EditableItemField(
                key,
                displayName,
                EditableFieldType.DOUBLE,
                currentValue,
                min,
                max,
                List.of(),
                false,
                description
        );
    }

    public static EditableItemField ofBoolean(String key, String displayName, boolean currentValue, String description) {
        return new EditableItemField(
                key,
                displayName,
                EditableFieldType.BOOLEAN,
                currentValue,
                null,
                null,
                List.of(),
                false,
                description
        );
    }

    public static EditableItemField ofString(String key, String displayName, String currentValue, String description) {
        return new EditableItemField(
                key,
                displayName,
                EditableFieldType.STRING,
                currentValue,
                null,
                null,
                List.of(),
                false,
                description
        );
    }

    public static EditableItemField ofEnum(String key, String displayName, String currentValue, List<String> allowedValues, String description) {
        return new EditableItemField(
                key,
                displayName,
                EditableFieldType.ENUM,
                currentValue,
                null,
                null,
                allowedValues,
                false,
                description
        );
    }
}
