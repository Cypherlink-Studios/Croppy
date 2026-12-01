package dev.darkblade.croppy.api.station.component;

import dev.darkblade.croppy.api.station.StoredItem;

import java.util.Map;
import java.util.Optional;

/**
 * Mutable state container for a single independent slot inside a {@link MultiSlotComponent}.
 */
public interface StationSlotState {

    /**
     * @return zero-based slot index within the parent multi-slot component
     */
    int getSlotIndex();

    /**
     * @return stored item currently occupying this slot, if any
     */
    Optional<StoredItem> getItem();

    /**
     * Sets or clears the item occupying this slot.
     *
     * @param item item to place in the slot, or {@code null} to clear
     */
    void setItem(StoredItem item);

    /**
     * @return true if this slot currently contains no item
     */
    default boolean isEmpty() {
        return getItem().isEmpty();
    }

    /**
     * @return elapsed processing ticks accumulated for the current item
     */
    long getElapsedTicks();

    /**
     * Sets elapsed processing ticks for this slot.
     *
     * @param elapsedTicks non-negative tick count
     */
    void setElapsedTicks(long elapsedTicks);

    /**
     * @return current slot phase identifier (e.g. "IDLE", "SEAR_1", "READY")
     */
    String getPhase();

    /**
     * Sets the current slot phase identifier.
     *
     * @param phase phase name (non-null; blank defaults to "IDLE")
     */
    void setPhase(String phase);

    /**
     * @return unmodifiable view of scalar slot attributes
     */
    Map<String, Object> getAttributes();

    /**
     * Retrieves a single scalar attribute by key.
     *
     * @param key attribute key
     * @return attribute value if present
     */
    Optional<Object> getAttribute(String key);

    /**
     * Sets or removes a scalar attribute on this slot.
     * Supported types for binary persistence are String, Integer, Long, Double, Float, and Boolean.
     *
     * @param key   attribute key
     * @param value attribute value, or {@code null} to remove
     */
    void setAttribute(String key, Object value);

    /**
     * Resets item, elapsed ticks, phase, and all attributes for this slot.
     */
    void clear();
}
