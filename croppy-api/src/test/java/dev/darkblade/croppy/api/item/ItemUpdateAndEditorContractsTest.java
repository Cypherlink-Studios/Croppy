package dev.darkblade.croppy.api.item;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.station.StoredItem;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ItemUpdateAndEditorContractsTest {

    @Test
    void pdcTagValueValidatesTypeMatchingAndParsesAllPrimitives() {
        assertEquals("hello", PdcTagValue.ofString("hello").asString());
        assertEquals(42, PdcTagValue.ofInt(42).asInt());
        assertEquals(99L, PdcTagValue.ofLong(99L).asLong());
        assertEquals(3.5, PdcTagValue.ofDouble(3.5).asDouble(), 1e-9);
        assertEquals(1.25f, ((Float) PdcTagValue.ofFloat(1.25f).value()), 1e-6f);
        assertEquals((byte) 7, PdcTagValue.ofByte((byte) 7).value());
        assertTrue(PdcTagValue.ofBoolean(true).asBoolean());

        assertThrows(IllegalArgumentException.class, () -> new PdcTagValue(PdcTagType.INTEGER, "not_an_int"));
        assertThrows(IllegalArgumentException.class, () -> PdcTagValue.parse(PdcTagType.INTEGER, "abc"));
        assertThrows(IllegalArgumentException.class, () -> PdcTagValue.parse(PdcTagType.BOOLEAN, "maybe"));

        assertEquals(PdcTagValue.ofInt(12), PdcTagValue.parse(PdcTagType.INTEGER, " 12 "));
        assertEquals(PdcTagValue.ofBoolean(true), PdcTagValue.parse(PdcTagType.BOOLEAN, "true"));
        assertEquals(PdcTagValue.ofBoolean(false), PdcTagValue.parse(PdcTagType.BOOLEAN, "0"));
    }

    @Test
    void editableItemFieldValidatesEnumAndBounds() {
        EditableItemField intField = EditableItemField.ofInt("durability", "Durability", 10, 0, 100, "Remaining uses");
        assertEquals(EditableFieldType.INTEGER, intField.type());
        assertEquals(0.0, intField.minValue());
        assertEquals(100.0, intField.maxValue());

        EditableItemField enumField = EditableItemField.ofEnum("tier", "Tier", "gold", List.of("copper", "iron", "gold"), "Can tier");
        assertEquals(List.of("copper", "iron", "gold"), enumField.allowedValues());

        assertThrows(IllegalArgumentException.class, () ->
                new EditableItemField("bad_enum", "Bad", EditableFieldType.ENUM, "a", null, null, List.of(), false, ""));
        assertThrows(IllegalArgumentException.class, () ->
                EditableItemField.ofInt("bad_bounds", "Bad", 5, 10, 5, ""));
        assertThrows(IllegalArgumentException.class, () ->
                EditableItemField.ofString("  ", "Blank", "x", ""));
    }

    @Test
    void legacyStringOnlyContributorRemainsCompatibleWithTypedHooks() {
        ItemMetadataContributor legacy = new ItemMetadataContributor() {
            @Override
            public Key getKey() {
                return Key.of("test", "legacy");
            }

            @Override
            public boolean supports(StoredItem item) {
                return item.properties().containsKey("tag");
            }

            @Override
            public Map<String, String> serializeMetadata(StoredItem item) {
                return Map.of("test:tag", String.valueOf(item.properties().get("tag")));
            }

            @Override
            public Map<String, Object> deserializeMetadata(Key itemKey, Map<String, String> pdcTags) {
                return pdcTags.containsKey("test:tag") ? Map.of("tag", pdcTags.get("test:tag")) : Map.of();
            }
        };

        StoredItem item = new StoredItem(Key.of("croppy", "sample"), 1, 0, Map.of("tag", "v1"));
        Map<String, PdcTagValue> serialized = legacy.serializeTypedMetadata(item);
        assertEquals(PdcTagValue.ofString("v1"), serialized.get("test:tag"));

        Map<String, Object> deserialized = legacy.deserializeTypedMetadata(
                item.itemKey(),
                Map.of("test:tag", PdcTagValue.ofString("v1"), "test:num", PdcTagValue.ofInt(5))
        );
        assertEquals("v1", deserialized.get("tag"));
        assertTrue(legacy.getEditableFields(item).isEmpty());
        assertEquals(Optional.empty(), legacy.applyFieldEdit(item, "tag", "v2"));
    }

    @Test
    void itemUpdateResultAggregatesCountsImmutably() {
        ItemUpdateResult r = ItemUpdateResult.EMPTY
                .merge(ItemUpdateResult.single(ItemUpdateStatus.UPDATED))
                .merge(ItemUpdateResult.single(ItemUpdateStatus.UNCHANGED))
                .merge(ItemUpdateResult.single(ItemUpdateStatus.SKIPPED_NOT_CROPPY))
                .merge(ItemUpdateResult.single(ItemUpdateStatus.SKIPPED_UNREGISTERED))
                .merge(ItemUpdateResult.single(ItemUpdateStatus.FAILED));

        assertEquals(5, r.scanned());
        assertEquals(1, r.updated());
        assertEquals(1, r.unchanged());
        assertEquals(1, r.skippedNotCroppy());
        assertEquals(1, r.skippedUnregistered());
        assertEquals(2, r.totalSkipped());
        assertEquals(1, r.failed());
        assertTrue(r.hasUpdates());
        assertThrows(IllegalArgumentException.class, () -> new ItemUpdateResult(-1, 0, 0, 0, 0, 0));
    }
}
