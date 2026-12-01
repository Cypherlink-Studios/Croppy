package dev.darkblade.croppy.api.station;

import dev.darkblade.croppy.api.station.visual.StationInteractionBox;
import dev.darkblade.croppy.api.station.visual.StationVisualDefinition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StationVisualDefinitionTest {

    @Test
    @DisplayName("Canonical constructor retains hideBaseBlock, interactionBox, and slotTransforms")
    void testCanonicalConstructor() {
        StationInteractionBox box = new StationInteractionBox(0.8f, 0.25f);
        dev.darkblade.croppy.api.station.visual.DisplayTransform slot0 =
                new dev.darkblade.croppy.api.station.visual.DisplayTransform(-0.22, 0.88, -0.22, 0.35f, 0.35f, 0.35f, 90f, 0f, 0f);
        StationVisualDefinition visual = new StationVisualDefinition(null, null, null, true, box, java.util.List.of(slot0));

        assertTrue(visual.hideBaseBlock());
        assertTrue(visual.getInteractionBox().isPresent());
        assertEquals(box, visual.getInteractionBox().get());
        assertEquals(1, visual.slotTransforms().size());
        assertEquals(slot0, visual.slotTransforms().get(0));
    }

    @Test
    @DisplayName("Backward-compatible constructor defaults hideBaseBlock to false and interactionBox/slotTransforms to empty")
    void testBackwardCompatibleConstructor() {
        StationVisualDefinition visual = new StationVisualDefinition(null, null, null);

        assertFalse(visual.hideBaseBlock());
        assertTrue(visual.getInteractionBox().isEmpty());
        assertTrue(visual.slotTransforms().isEmpty());
    }
}
