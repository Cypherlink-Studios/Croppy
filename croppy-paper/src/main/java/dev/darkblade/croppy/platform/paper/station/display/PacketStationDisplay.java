package dev.darkblade.croppy.platform.paper.station.display;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.station.StationInstance;
import dev.darkblade.croppy.api.world.BlockPosition;
import net.kyori.adventure.text.Component;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * State container managing virtual entity IDs and player tracking sets for a station's visual tiers.
 */
public final class PacketStationDisplay {

    private final BlockPosition position;
    private final StationInstance station;

    private final int baseModelId;
    private final UUID baseModelUuid;

    private final int processItemId;
    private final UUID processItemUuid;

    private final int textDisplayId;
    private final UUID textDisplayUuid;

    private final int interactionId;
    private final UUID interactionUuid;

    private final Map<VisualTier, Set<UUID>> tierViewers = new ConcurrentHashMap<>();
    private final Map<Integer, Integer> slotEntityIds = new ConcurrentHashMap<>();
    private final Map<Integer, UUID> slotEntityUuids = new ConcurrentHashMap<>();
    private final Map<Integer, Set<UUID>> slotViewers = new ConcurrentHashMap<>();
    private volatile net.kyori.adventure.text.Component lastRenderedText;
    private final Map<LocaleRef, Component> lastRenderedByLocale = new ConcurrentHashMap<>();
    private final Map<UUID, String> lastActionBarByPlayer = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastActionBarTimeByPlayer = new ConcurrentHashMap<>();
    private volatile Integer lastBrightnessOverride;

    private volatile Double cachedHeadroom;
    private volatile boolean actionFallbackActive;
    private volatile dev.darkblade.croppy.api.station.visual.DisplayTransform effectiveTextTransform;
    private volatile String compactFormat;
    private volatile Map<String, Object> fallbackParams;
    private volatile String lastActionBarText;
    private volatile long lastActionBarTime;

    public PacketStationDisplay(StationInstance station) {
        this.station = Objects.requireNonNull(station, "station cannot be null");
        this.position = station.getPosition();

        this.baseModelId = VirtualEntityIdGenerator.nextEntityId();
        this.baseModelUuid = UUID.randomUUID();

        this.processItemId = VirtualEntityIdGenerator.nextEntityId();
        this.processItemUuid = UUID.randomUUID();

        this.textDisplayId = VirtualEntityIdGenerator.nextEntityId();
        this.textDisplayUuid = UUID.randomUUID();

        this.interactionId = VirtualEntityIdGenerator.nextEntityId();
        this.interactionUuid = UUID.randomUUID();

        for (VisualTier tier : VisualTier.values()) {
            tierViewers.put(tier, ConcurrentHashMap.newKeySet());
        }
    }

    public BlockPosition getPosition() {
        return position;
    }

    public StationInstance getStation() {
        return station;
    }

    public int getEntityId(VisualTier tier) {
        return switch (tier) {
            case BASE_MODEL -> baseModelId;
            case PROCESS_ITEM -> processItemId;
            case TEXT_DISPLAY -> textDisplayId;
            case INTERACTION -> interactionId;
        };
    }

    public UUID getEntityUuid(VisualTier tier) {
        return switch (tier) {
            case BASE_MODEL -> baseModelUuid;
            case PROCESS_ITEM -> processItemUuid;
            case TEXT_DISPLAY -> textDisplayUuid;
            case INTERACTION -> interactionUuid;
        };
    }

    public int getInteractionId() {
        return interactionId;
    }

    public UUID getInteractionUuid() {
        return interactionUuid;
    }

    public int[] getAllEntityIds() {
        if (slotEntityIds.isEmpty()) {
            return new int[]{baseModelId, processItemId, textDisplayId, interactionId};
        }
        int[] ids = new int[4 + slotEntityIds.size()];
        ids[0] = baseModelId;
        ids[1] = processItemId;
        ids[2] = textDisplayId;
        ids[3] = interactionId;
        int idx = 4;
        for (Integer slotEntityId : slotEntityIds.values()) {
            ids[idx++] = slotEntityId;
        }
        return ids;
    }

    public int getOrCreateSlotEntityId(int slotIndex) {
        return slotEntityIds.computeIfAbsent(slotIndex, idx -> VirtualEntityIdGenerator.nextEntityId());
    }

    public UUID getSlotEntityUuid(int slotIndex) {
        return slotEntityUuids.computeIfAbsent(slotIndex, idx -> UUID.randomUUID());
    }

    public boolean addSlotViewer(int slotIndex, UUID playerId) {
        return slotViewers.computeIfAbsent(slotIndex, idx -> ConcurrentHashMap.newKeySet()).add(playerId);
    }

    public boolean removeSlotViewer(int slotIndex, UUID playerId) {
        Set<UUID> viewers = slotViewers.get(slotIndex);
        return viewers != null && viewers.remove(playerId);
    }

    public boolean isViewingSlot(int slotIndex, UUID playerId) {
        Set<UUID> viewers = slotViewers.get(slotIndex);
        return viewers != null && viewers.contains(playerId);
    }

    public boolean addViewer(VisualTier tier, UUID playerId) {
        return tierViewers.get(tier).add(playerId);
    }

    public boolean removeViewer(VisualTier tier, UUID playerId) {
        return tierViewers.get(tier).remove(playerId);
    }

    public boolean isViewing(VisualTier tier, UUID playerId) {
        return tierViewers.get(tier).contains(playerId);
    }

    public Set<UUID> getViewers(VisualTier tier) {
        return Collections.unmodifiableSet(tierViewers.get(tier));
    }

    public Set<UUID> getAllViewers() {
        Set<UUID> all = new HashSet<>();
        for (Set<UUID> viewers : tierViewers.values()) {
            all.addAll(viewers);
        }
        for (Set<UUID> viewers : slotViewers.values()) {
            all.addAll(viewers);
        }
        return all;
    }

    public void removePlayerFromAll(UUID playerId) {
        for (Set<UUID> viewers : tierViewers.values()) {
            viewers.remove(playerId);
        }
        for (Set<UUID> viewers : slotViewers.values()) {
            viewers.remove(playerId);
        }
        lastActionBarByPlayer.remove(playerId);
        lastActionBarTimeByPlayer.remove(playerId);
    }

    public void clearAllViewers() {
        for (Set<UUID> viewers : tierViewers.values()) {
            viewers.clear();
        }
        for (Set<UUID> viewers : slotViewers.values()) {
            viewers.clear();
        }
        this.lastRenderedText = null;
        this.lastRenderedByLocale.clear();
        this.lastActionBarByPlayer.clear();
        this.lastActionBarTimeByPlayer.clear();
        this.lastBrightnessOverride = null;
    }

    public void invalidateHologramCache() {
        this.lastRenderedText = null;
        this.lastRenderedByLocale.clear();
        this.lastActionBarByPlayer.clear();
        this.lastActionBarTimeByPlayer.clear();
    }

    public Component getLastRenderedText(LocaleRef locale) {
        return locale != null ? lastRenderedByLocale.get(locale) : lastRenderedText;
    }

    public void setLastRenderedText(LocaleRef locale, Component rendered) {
        if (locale == null) {
            this.lastRenderedText = rendered;
        } else if (rendered == null) {
            lastRenderedByLocale.remove(locale);
        } else {
            lastRenderedByLocale.put(locale, rendered);
        }
    }

    public String getLastActionBarText(UUID playerId) {
        return playerId != null ? lastActionBarByPlayer.get(playerId) : lastActionBarText;
    }

    public void setLastActionBarText(UUID playerId, String text) {
        if (playerId == null) {
            this.lastActionBarText = text;
        } else if (text == null) {
            lastActionBarByPlayer.remove(playerId);
        } else {
            lastActionBarByPlayer.put(playerId, text);
        }
    }

    public long getLastActionBarTime(UUID playerId) {
        return playerId != null ? lastActionBarTimeByPlayer.getOrDefault(playerId, 0L) : lastActionBarTime;
    }

    public void setLastActionBarTime(UUID playerId, long timestamp) {
        if (playerId == null) {
            this.lastActionBarTime = timestamp;
        } else {
            lastActionBarTimeByPlayer.put(playerId, timestamp);
        }
    }

    public Integer getLastBrightnessOverride() {
        return lastBrightnessOverride;
    }

    public void setLastBrightnessOverride(Integer lastBrightnessOverride) {
        this.lastBrightnessOverride = lastBrightnessOverride;
    }

    public net.kyori.adventure.text.Component getLastRenderedText() {
        return lastRenderedText;
    }

    public void setLastRenderedText(net.kyori.adventure.text.Component lastRenderedText) {
        this.lastRenderedText = lastRenderedText;
    }

    public Double getCachedHeadroom() {
        return cachedHeadroom;
    }

    public void setCachedHeadroom(Double cachedHeadroom) {
        this.cachedHeadroom = cachedHeadroom;
    }

    public void invalidateHeadroom() {
        this.cachedHeadroom = null;
    }

    public boolean isActionFallbackActive() {
        return actionFallbackActive;
    }

    public void setActionFallbackActive(boolean actionFallbackActive) {
        this.actionFallbackActive = actionFallbackActive;
    }

    public dev.darkblade.croppy.api.station.visual.DisplayTransform getEffectiveTextTransform() {
        return effectiveTextTransform;
    }

    public void setEffectiveTextTransform(dev.darkblade.croppy.api.station.visual.DisplayTransform effectiveTextTransform) {
        this.effectiveTextTransform = effectiveTextTransform;
    }

    public String getCompactFormat() {
        return compactFormat;
    }

    public void setCompactFormat(String compactFormat) {
        this.compactFormat = compactFormat;
    }

    public Map<String, Object> getFallbackParams() {
        return fallbackParams;
    }

    public void setFallbackParams(Map<String, Object> fallbackParams) {
        this.fallbackParams = fallbackParams;
    }

    public String getLastActionBarText() {
        return lastActionBarText;
    }

    public void setLastActionBarText(String lastActionBarText) {
        this.lastActionBarText = lastActionBarText;
    }

    public long getLastActionBarTime() {
        return lastActionBarTime;
    }

    public void setLastActionBarTime(long lastActionBarTime) {
        this.lastActionBarTime = lastActionBarTime;
    }
}
