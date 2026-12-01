package dev.darkblade.croppy.core.station;

import dev.darkblade.croppy.api.station.StationDefinition;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.api.station.component.StationSlotState;
import dev.darkblade.croppy.api.station.visual.DisplayTransform;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.core.station.component.DefaultMultiSlotComponent;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MultiSlotAndLoaderTest {

    @Test
    void multiSlotComponentTracksIndependentSlotsAndClearMarksDirty() {
        DefaultMultiSlotComponent multi = new DefaultMultiSlotComponent(4);
        assertEquals(4, multi.getSlotCount());
        assertFalse(multi.hasAnyItems());
        assertEquals(0, multi.getOccupiedCount());
        assertEquals(0, multi.findFirstEmptySlot().orElseThrow());

        StationSlotState s0 = multi.getSlot(0).orElseThrow();
        s0.setItem(StoredItem.of(Key.of("croppy_cuisine", "chorizo_raw"), 1, 2));
        s0.setElapsedTicks(40L);
        s0.setPhase("SEAR_1");
        s0.setAttribute("flipped", false);

        StationSlotState s2 = multi.getSlot(2).orElseThrow();
        s2.setItem(StoredItem.of(Key.of("croppy_cuisine", "vacio_raw"), 1, 1));
        s2.setAttribute("doneness", "JUGOSO");

        assertEquals(2, multi.getOccupiedCount());
        assertEquals(1, multi.findFirstEmptySlot().orElseThrow());
        assertEquals("SEAR_1", s0.getPhase());
        assertEquals(false, s0.getAttribute("flipped").orElseThrow());
        assertEquals("JUGOSO", s2.getAttribute("doneness").orElseThrow());

        multi.setDirty(false);
        multi.clearSlot(0);
        assertTrue(multi.isDirty());
        assertTrue(s0.isEmpty());
        assertEquals(0L, s0.getElapsedTicks());
        assertEquals("IDLE", s0.getPhase());
        assertTrue(s0.getAttributes().isEmpty());
        assertEquals(1, multi.getOccupiedCount());
    }

    @Test
    void yamlLoaderParsesSlotDisplaysAndSelfHeatProperties() {
        String yaml = """
                id: "croppy_cuisine:parrilla"
                name: "<gold>Parrilla</gold>"
                block: "minecraft:barrier"
                interaction: "PHYSICAL"
                input_capacity: 1
                output_capacity: 0
                has_display: true
                visual:
                  hide_base_block: true
                  slot_displays:
                    - translation: [-0.22, 0.88, -0.22]
                      scale: [0.35, 0.35, 0.35]
                    - translation: [0.22, 0.88, -0.22]
                      scale: [0.35, 0.35, 0.35]
                properties:
                  self_heat: "true"
                  multi_slot_count: "4"
                """;
        YamlStationLoader loader = new YamlStationLoader();
        StationDefinition def = loader.load(new ByteArrayInputStream(yaml.getBytes(StandardCharsets.UTF_8)), "parrilla.yml");

        assertEquals("true", def.properties().get("self_heat"));
        assertEquals("4", def.properties().get("multi_slot_count"));
        List<DisplayTransform> slotTransforms = def.getVisualDefinition().orElseThrow().slotTransforms();
        assertEquals(2, slotTransforms.size());
        assertEquals(-0.22, slotTransforms.get(0).translationX(), 0.001);
        assertEquals(0.88, slotTransforms.get(0).translationY(), 0.001);
        assertEquals(0.35f, slotTransforms.get(0).scaleX(), 0.001f);
        assertEquals(0.22, slotTransforms.get(1).translationX(), 0.001);
    }
}
