package dev.darkblade.croppy.core.station.component;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.station.StoredItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DefaultStorageComponentTest {

    private final Key eggKey = Key.of("minecraft", "egg");
    private final Key milkKey = Key.of("minecraft", "milk_bucket");

    @Test
    @DisplayName("Should initialize with empty containers and valid capacities")
    void testInitialEmptyState() {
        DefaultStorageComponent storage = new DefaultStorageComponent(4, 2);
        assertEquals(4, storage.getInputCapacity());
        assertEquals(2, storage.getOutputCapacity());
        assertTrue(storage.getInputs().isEmpty());
        assertTrue(storage.getOutputs().isEmpty());
    }

    @Test
    @DisplayName("Should stack identical input items into the same slot up to 64")
    void testAddInputStacking() {
        DefaultStorageComponent storage = new DefaultStorageComponent(4, 2);

        assertTrue(storage.addInput(StoredItem.of(eggKey, 1)));
        assertTrue(storage.addInput(StoredItem.of(eggKey, 1)));
        assertTrue(storage.addInput(StoredItem.of(eggKey, 1)));
        assertTrue(storage.addInput(StoredItem.of(eggKey, 1)));

        List<StoredItem> inputs = storage.getInputs();
        assertEquals(1, inputs.size(), "All 4 individual eggs should be merged into a single slot");
        assertEquals(4, inputs.get(0).amount());
        assertEquals(eggKey, inputs.get(0).itemKey());
    }

    @Test
    @DisplayName("Should not stack items with different quality tiers into the same slot")
    void testAddInputDifferentQuality() {
        DefaultStorageComponent storage = new DefaultStorageComponent(4, 2);

        assertTrue(storage.addInput(StoredItem.of(eggKey, 1, 0)));
        assertTrue(storage.addInput(StoredItem.of(eggKey, 1, 2)));

        List<StoredItem> inputs = storage.getInputs();
        assertEquals(2, inputs.size());
        assertEquals(1, inputs.get(0).amount());
        assertEquals(0, inputs.get(0).quality());
        assertEquals(1, inputs.get(1).amount());
        assertEquals(2, inputs.get(1).quality());
    }

    @Test
    @DisplayName("Should respect input capacity for distinct item types")
    void testAddInputCapacityLimit() {
        DefaultStorageComponent storage = new DefaultStorageComponent(2, 2);

        assertTrue(storage.addInput(StoredItem.of(eggKey, 10)));
        assertTrue(storage.addInput(StoredItem.of(milkKey, 1)));

        // Third distinct item cannot fit
        Key flourKey = Key.of("croppy", "flour");
        assertFalse(storage.addInput(StoredItem.of(flourKey, 1)));
        assertEquals(2, storage.getInputs().size());
    }

    @Test
    @DisplayName("Should cumulatively deduct across split slots when removing input")
    void testRemoveInputCumulative() {
        DefaultStorageComponent storage = new DefaultStorageComponent(4, 2);

        // Intentionally create 2 slots of eggs with different qualities
        storage.addInput(StoredItem.of(eggKey, 2, 0));
        storage.addInput(StoredItem.of(eggKey, 3, 1));
        assertEquals(2, storage.getInputs().size());

        // Remove 4 eggs across both slots
        boolean removed = storage.removeInput(eggKey, 4);
        assertTrue(removed);

        List<StoredItem> remaining = storage.getInputs();
        assertEquals(1, remaining.size());
        assertEquals(1, remaining.get(0).amount());
        assertEquals(1, remaining.get(0).quality());
    }

    @Test
    @DisplayName("Should fail atomic removal without modifying inputs if insufficient total quantity")
    void testRemoveInputInsufficient() {
        DefaultStorageComponent storage = new DefaultStorageComponent(4, 2);
        storage.addInput(StoredItem.of(eggKey, 3));

        boolean removed = storage.removeInput(eggKey, 5);
        assertFalse(removed);
        assertEquals(1, storage.getInputs().size());
        assertEquals(3, storage.getInputs().get(0).amount());
    }

    @Test
    @DisplayName("Should extract all input items atomically and clear inputs")
    void testExtractInputs() {
        DefaultStorageComponent storage = new DefaultStorageComponent(4, 2);
        storage.addInput(StoredItem.of(eggKey, 4));
        storage.addInput(StoredItem.of(milkKey, 1));

        List<StoredItem> extracted = storage.extractInputs();
        assertEquals(2, extracted.size());
        assertTrue(storage.getInputs().isEmpty(), "Storage inputs must be empty after extractInputs()");
    }

    @Test
    @DisplayName("Should extract all output items atomically and clear outputs")
    void testExtractOutputs() {
        DefaultStorageComponent storage = new DefaultStorageComponent(4, 2);
        storage.addOutput(StoredItem.of(Key.of("croppy", "fried_egg"), 2));

        List<StoredItem> extracted = storage.extractOutputs();
        assertEquals(1, extracted.size());
        assertEquals(2, extracted.get(0).amount());
        assertTrue(storage.getOutputs().isEmpty(), "Storage outputs must be empty after extractOutputs()");
    }

    @Test
    @DisplayName("Should clear all inputs and outputs on clear()")
    void testClear() {
        DefaultStorageComponent storage = new DefaultStorageComponent(4, 2);
        storage.addInput(StoredItem.of(eggKey, 2));
        storage.addOutput(StoredItem.of(milkKey, 1));

        storage.clear();
        assertTrue(storage.getInputs().isEmpty());
        assertTrue(storage.getOutputs().isEmpty());
    }

    @Test
    @DisplayName("Should respect per-item maxStackSize for non-stackable and 16-stack items")
    void testRespectsMaxStackSizePerItem() {
        DefaultStorageComponent storage = new DefaultStorageComponent(3, 3, item -> {
            if (item.itemKey().equals(milkKey)) return 1;
            if (item.itemKey().equals(eggKey)) return 16;
            return 64;
        });

        assertTrue(storage.addInput(StoredItem.of(milkKey, 1)));
        assertTrue(storage.addInput(StoredItem.of(milkKey, 1)));
        assertEquals(2, storage.getInputs().size(), "Non-stackable items must occupy separate slots");
        assertEquals(1, storage.getInputs().get(0).amount());
        assertEquals(1, storage.getInputs().get(1).amount());

        assertFalse(storage.addInput(StoredItem.of(eggKey, 20)),
                "20 eggs require 2 slots (16 + 4), so atomic insertion into 1 remaining slot must fail");
        assertEquals(2, storage.getInputs().size(), "Failed atomic insert must leave existing slots untouched");

        assertTrue(storage.addInput(StoredItem.of(eggKey, 16)));
        assertFalse(storage.addInput(StoredItem.of(milkKey, 1)), "No free slots left after 2 milk buckets and 1 egg stack");

        assertTrue(storage.addOutput(StoredItem.of(milkKey, 1)));
        assertTrue(storage.addOutput(StoredItem.of(milkKey, 1)));
        assertEquals(2, storage.getOutputs().size(), "Non-stackable output items must not merge");
    }

    @Test
    @DisplayName("Should not stack items with different properties metadata even when key and quality match")
    void testDifferentPropertiesNeverMerge() {
        DefaultStorageComponent storage = new DefaultStorageComponent(4, 4);

        StoredItem wineBottle = new StoredItem(Key.of("brewery", "small_bottle"), 1, 1,
                java.util.Map.of("brewery_batch_id", "batch-1"));
        StoredItem beerBottle = new StoredItem(Key.of("brewery", "small_bottle"), 1, 1,
                java.util.Map.of("brewery_batch_id", "batch-2"));

        assertTrue(storage.addOutput(wineBottle));
        assertTrue(storage.addOutput(beerBottle));
        assertEquals(2, storage.getOutputs().size());
        assertEquals("batch-1", storage.getOutputs().get(0).properties().get("brewery_batch_id"));
        assertEquals("batch-2", storage.getOutputs().get(1).properties().get("brewery_batch_id"));
    }
}
