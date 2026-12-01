package dev.darkblade.croppy.core.station;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.station.StationTickListener;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Thread-safe registry mapping station keys to addon-registered {@link StationTickListener} callbacks.
 */
public final class DefaultStationTickRegistry {

    private final Map<Key, CopyOnWriteArrayList<StationTickListener>> listeners = new ConcurrentHashMap<>();

    public void register(Key stationKey, StationTickListener listener) {
        Objects.requireNonNull(stationKey, "stationKey cannot be null");
        Objects.requireNonNull(listener, "listener cannot be null");
        listeners.computeIfAbsent(stationKey, k -> new CopyOnWriteArrayList<>()).addIfAbsent(listener);
    }

    public void unregister(Key stationKey, StationTickListener listener) {
        if (stationKey == null || listener == null) {
            return;
        }
        CopyOnWriteArrayList<StationTickListener> list = listeners.get(stationKey);
        if (list != null) {
            list.remove(listener);
            if (list.isEmpty()) {
                listeners.remove(stationKey, list);
            }
        }
    }

    public List<StationTickListener> getListeners(Key stationKey) {
        if (stationKey == null) {
            return List.of();
        }
        CopyOnWriteArrayList<StationTickListener> list = listeners.get(stationKey);
        return (list == null || list.isEmpty()) ? List.of() : Collections.unmodifiableList(list);
    }

    public void clear() {
        listeners.clear();
    }
}
