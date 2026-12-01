package dev.darkblade.croppy.core.station.component;

import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.api.station.component.StationSlotState;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe default implementation of {@link StationSlotState}.
 */
public final class DefaultStationSlotState implements StationSlotState {

    public static final String DEFAULT_PHASE = "IDLE";

    private final int slotIndex;
    private volatile StoredItem item;
    private volatile long elapsedTicks;
    private volatile String phase = DEFAULT_PHASE;
    private final Map<String, Object> attributes = new ConcurrentHashMap<>();

    public DefaultStationSlotState(int slotIndex) {
        if (slotIndex < 0) {
            throw new IllegalArgumentException("slotIndex cannot be negative: " + slotIndex);
        }
        this.slotIndex = slotIndex;
    }

    @Override
    public int getSlotIndex() {
        return slotIndex;
    }

    @Override
    public Optional<StoredItem> getItem() {
        return Optional.ofNullable(item);
    }

    @Override
    public void setItem(StoredItem item) {
        this.item = item;
    }

    @Override
    public long getElapsedTicks() {
        return elapsedTicks;
    }

    @Override
    public void setElapsedTicks(long elapsedTicks) {
        this.elapsedTicks = Math.max(0L, elapsedTicks);
    }

    @Override
    public String getPhase() {
        return phase;
    }

    @Override
    public void setPhase(String phase) {
        this.phase = (phase == null || phase.isBlank()) ? DEFAULT_PHASE : phase;
    }

    @Override
    public Map<String, Object> getAttributes() {
        return Collections.unmodifiableMap(attributes);
    }

    @Override
    public Optional<Object> getAttribute(String key) {
        if (key == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(attributes.get(key));
    }

    @Override
    public void setAttribute(String key, Object value) {
        if (key == null || key.isBlank()) {
            return;
        }
        if (value == null) {
            attributes.remove(key);
        } else {
            attributes.put(key, value);
        }
    }

    @Override
    public synchronized void clear() {
        this.item = null;
        this.elapsedTicks = 0L;
        this.phase = DEFAULT_PHASE;
        this.attributes.clear();
    }
}
