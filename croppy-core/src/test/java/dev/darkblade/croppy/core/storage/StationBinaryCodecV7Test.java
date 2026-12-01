package dev.darkblade.croppy.core.storage;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.station.StationDefinition;
import dev.darkblade.croppy.api.station.StationInstance;
import dev.darkblade.croppy.api.station.StationInteractionType;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.api.station.component.MultiSlotComponent;
import dev.darkblade.croppy.api.station.component.StationSlotState;
import dev.darkblade.croppy.api.world.BlockPosition;
import dev.darkblade.croppy.core.station.DefaultStationInstance;
import dev.darkblade.croppy.core.station.component.DefaultMultiSlotComponent;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class StationBinaryCodecV7Test {

    @Test
    void roundTripsMultiSlotComponentState() {
        Key stationKey = Key.of("croppy_cuisine", "parrilla");
        StationDefinition def = new StationDefinition(stationKey, "Parrilla", "minecraft:barrier",
                StationInteractionType.PHYSICAL, 1, 0, true, List.of(), Map.of("multi_slot_count", "4"));
        DefaultStationInstance station = new DefaultStationInstance(stationKey, new BlockPosition("world", 4, 65, -8), def);

        DefaultMultiSlotComponent multi = new DefaultMultiSlotComponent(4);
        StationSlotState slot0 = multi.getSlot(0).orElseThrow();
        slot0.setItem(new StoredItem(Key.of("croppy_cuisine", "tira_asado_raw"), 1, 2, Map.of("cut_grade", "prime")));
        slot0.setElapsedTicks(120L);
        slot0.setPhase("SEAR_2");
        slot0.setAttribute("flipped", true);
        slot0.setAttribute("doneness", "A_PUNTO");
        slot0.setAttribute("flip_score", 0.95);

        StationSlotState slot3 = multi.getSlot(3).orElseThrow();
        slot3.setItem(StoredItem.of(Key.of("croppy_cuisine", "chorizo_cooked"), 1, 3));
        slot3.setElapsedTicks(200L);
        slot3.setPhase("READY");

        station.setComponent(MultiSlotComponent.class, multi);

        byte[] bytes = StationBinaryCodec.serialize(List.of(station));
        List<StationInstance> restored = StationBinaryCodec.deserialize(bytes, k -> k.equals(stationKey) ? Optional.of(def) : Optional.empty());

        assertEquals(1, restored.size());
        MultiSlotComponent rMulti = restored.get(0).getComponent(MultiSlotComponent.class).orElseThrow();
        assertEquals(4, rMulti.getSlotCount());
        assertEquals(2, rMulti.getOccupiedCount());

        StationSlotState r0 = rMulti.getSlot(0).orElseThrow();
        assertEquals(Key.of("croppy_cuisine", "tira_asado_raw"), r0.getItem().orElseThrow().itemKey());
        assertEquals(2, r0.getItem().orElseThrow().quality());
        assertEquals("prime", r0.getItem().orElseThrow().properties().get("cut_grade"));
        assertEquals(120L, r0.getElapsedTicks());
        assertEquals("SEAR_2", r0.getPhase());
        assertEquals(true, r0.getAttribute("flipped").orElseThrow());
        assertEquals("A_PUNTO", r0.getAttribute("doneness").orElseThrow());
        assertEquals(0.95, (Double) r0.getAttribute("flip_score").orElseThrow(), 0.0001);

        assertTrue(rMulti.getSlot(1).orElseThrow().isEmpty());
        assertTrue(rMulti.getSlot(2).orElseThrow().isEmpty());
        StationSlotState r3 = rMulti.getSlot(3).orElseThrow();
        assertEquals(Key.of("croppy_cuisine", "chorizo_cooked"), r3.getItem().orElseThrow().itemKey());
        assertEquals("READY", r3.getPhase());
    }

    @Test
    void deserializesLegacyV6PayloadWithoutMultiSlot() throws IOException {
        Key stationKey = Key.of("croppy", "skillet");
        StationDefinition def = new StationDefinition(stationKey, "Skillet", "minecraft:barrier",
                StationInteractionType.PHYSICAL, 4, 2, true, List.of(), Map.of());

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(baos)) {
            out.writeInt(0x53544154); // MAGIC
            out.writeInt(6);          // legacy v6
            out.writeInt(1);          // 1 station
            out.writeUTF(stationKey.asString());
            out.writeUTF("world");
            out.writeInt(1);
            out.writeInt(64);
            out.writeInt(2);
            out.writeFloat(90.0f);
            out.writeBoolean(false); // storage
            out.writeBoolean(false); // process
            out.writeBoolean(false); // display
            out.writeBoolean(false); // thermal
            out.writeBoolean(false); // heatSource
            out.writeBoolean(false); // varStore
        }

        List<StationInstance> restored = StationBinaryCodec.deserialize(
                baos.toByteArray(), k -> k.equals(stationKey) ? Optional.of(def) : Optional.empty());
        assertEquals(1, restored.size());
        assertEquals(90.0f, restored.get(0).getYaw());
        assertTrue(restored.get(0).getComponent(MultiSlotComponent.class).isEmpty());
    }
}
