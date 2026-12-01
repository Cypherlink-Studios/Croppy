package dev.darkblade.croppy.core.station.component;

import dev.darkblade.croppy.api.station.component.MultiSlotComponent;
import dev.darkblade.croppy.api.station.component.StationSlotState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Thread-safe default implementation of {@link MultiSlotComponent}.
 */
public final class DefaultMultiSlotComponent implements MultiSlotComponent {

    private final List<StationSlotState> slots;
    private volatile boolean dirty;

    public DefaultMultiSlotComponent(int slotCount) {
        if (slotCount <= 0) {
            throw new IllegalArgumentException("slotCount must be positive: " + slotCount);
        }
        List<StationSlotState> list = new ArrayList<>(slotCount);
        for (int i = 0; i < slotCount; i++) {
            list.add(new DefaultStationSlotState(i));
        }
        this.slots = Collections.unmodifiableList(list);
    }

    @Override
    public int getSlotCount() {
        return slots.size();
    }

    @Override
    public List<StationSlotState> getSlots() {
        return slots;
    }

    @Override
    public Optional<StationSlotState> getSlot(int slotIndex) {
        if (slotIndex < 0 || slotIndex >= slots.size()) {
            return Optional.empty();
        }
        return Optional.of(slots.get(slotIndex));
    }

    @Override
    public void clearSlot(int slotIndex) {
        getSlot(slotIndex).ifPresent(slot -> {
            slot.clear();
            this.dirty = true;
        });
    }

    @Override
    public boolean isDirty() {
        return dirty;
    }

    @Override
    public void setDirty(boolean dirty) {
        this.dirty = dirty;
    }
}
