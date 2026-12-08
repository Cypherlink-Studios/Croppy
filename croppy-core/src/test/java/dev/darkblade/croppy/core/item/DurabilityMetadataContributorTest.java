package dev.darkblade.croppy.core.item;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.EditableItemField;
import dev.darkblade.croppy.api.item.PdcTagType;
import dev.darkblade.croppy.api.item.PdcTagValue;
import dev.darkblade.croppy.api.station.StoredItem;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DurabilityMetadataContributorTest {

    private final DurabilityMetadataContributor contributor = new DurabilityMetadataContributor();

    @Test
    void roundTripsIntegerDurabilityAndAppliesFieldEdit() {
        Key key = Key.of("croppy", "chef_knife");
        Map<String, Object> props = contributor.deserializeTypedMetadata(
                key,
                Map.of(DurabilityMetadataContributor.PDC_DURABILITY, PdcTagValue.ofInt(17))
        );
        assertEquals(17, props.get(DurabilityMetadataContributor.PROP_DURABILITY));

        StoredItem stored = new StoredItem(key, 1, 0, props);
        assertTrue(contributor.supports(stored));

        Map<String, PdcTagValue> serialized = contributor.serializeTypedMetadata(stored);
        assertEquals(PdcTagType.INTEGER, serialized.get(DurabilityMetadataContributor.PDC_DURABILITY).type());
        assertEquals(17, serialized.get(DurabilityMetadataContributor.PDC_DURABILITY).asInt());

        List<EditableItemField> fields = contributor.getEditableFields(stored);
        assertEquals(1, fields.size());
        assertEquals("durability", fields.get(0).key());
        assertEquals(17, fields.get(0).currentValue());

        Optional<StoredItem> edited = contributor.applyFieldEdit(stored, "durability", 42);
        assertTrue(edited.isPresent());
        assertEquals(42, edited.get().properties().get(DurabilityMetadataContributor.PROP_DURABILITY));

        // Negative values clamp to 0
        Optional<StoredItem> clamped = contributor.applyFieldEdit(stored, "durability", -5);
        assertTrue(clamped.isPresent());
        assertEquals(0, clamped.get().properties().get(DurabilityMetadataContributor.PROP_DURABILITY));
    }
}
