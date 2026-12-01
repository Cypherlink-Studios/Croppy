package dev.darkblade.croppy.api.station.component;

import dev.darkblade.croppy.api.expression.VariableProvider;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Station component managing multiple independent spatial item slots on a single station.
 */
public interface MultiSlotComponent extends StationComponent, VariableProvider {

    @Override
    default String getVariableNamespace() {
        return "slots";
    }

    @Override
    default void populateVariables(Map<String, Object> variables) {
        variables.put("count", getSlotCount());
        variables.put("occupied", getOccupiedCount());
        variables.put("has_items", hasAnyItems());
    }

    /**
     * @return total number of fixed slots managed by this component
     */
    int getSlotCount();

    /**
     * @return unmodifiable ordered list of all slot states
     */
    List<StationSlotState> getSlots();

    /**
     * Retrieves a slot state by zero-based index.
     *
     * @param slotIndex zero-based slot index
     * @return slot state if index is within {@code [0, getSlotCount())}
     */
    Optional<StationSlotState> getSlot(int slotIndex);

    /**
     * @return number of slots currently holding an item
     */
    default int getOccupiedCount() {
        int count = 0;
        for (StationSlotState slot : getSlots()) {
            if (!slot.isEmpty()) {
                count++;
            }
        }
        return count;
    }

    /**
     * @return true if at least one slot holds an item
     */
    default boolean hasAnyItems() {
        return getOccupiedCount() > 0;
    }

    /**
     * Finds the first empty slot index, if any.
     *
     * @return zero-based index of the first unoccupied slot
     */
    default Optional<Integer> findFirstEmptySlot() {
        for (StationSlotState slot : getSlots()) {
            if (slot.isEmpty()) {
                return Optional.of(slot.getSlotIndex());
            }
        }
        return Optional.empty();
    }

    /**
     * Clears the specified slot and marks this component dirty.
     *
     * @param slotIndex zero-based slot index
     */
    void clearSlot(int slotIndex);

    /**
     * @return true if slot visual representation requires synchronization
     */
    boolean isDirty();

    /**
     * Marks whether slot visual representation requires synchronization.
     *
     * @param dirty dirty flag
     */
    void setDirty(boolean dirty);
}
