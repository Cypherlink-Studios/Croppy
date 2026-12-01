package dev.darkblade.croppy.platform.paper.station;

import dev.darkblade.croppy.api.expression.EvaluationContext;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.process.ProcessInstance;
import dev.darkblade.croppy.api.station.StationInstance;
import dev.darkblade.croppy.api.station.StationService;
import dev.darkblade.croppy.api.station.component.DisplayComponent;
import dev.darkblade.croppy.api.station.component.MultiSlotComponent;
import dev.darkblade.croppy.api.station.component.ProcessComponent;
import dev.darkblade.croppy.api.world.BlockPosition;
import dev.darkblade.croppy.core.CroppyCore;
import dev.darkblade.croppy.core.station.StationStateEvaluator;
import dev.darkblade.croppy.platform.paper.station.display.StationViewerTracker;
import org.bukkit.Bukkit;
import org.bukkit.World;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Paper implementation of {@link StationService} backed by {@link CroppyCore}.
 */
public final class PaperStationService implements StationService {

    private final CroppyCore core;

    public PaperStationService(CroppyCore core) {
        this.core = Objects.requireNonNull(core, "core cannot be null");
    }

    @Override
    public Optional<StationInstance> getStationAt(BlockPosition position) {
        if (position == null) {
            return Optional.empty();
        }
        return core.getStationManager().getStation(position);
    }

    @Override
    public boolean startProcess(StationInstance station, Key recipeKey, UUID playerId) {
        if (station == null || recipeKey == null) {
            return false;
        }
        ProcessInstance current = station.getComponent(ProcessComponent.class)
                .flatMap(ProcessComponent::getActiveProcess)
                .orElse(null);
        EvaluationContext ctx = StationStateEvaluator.buildContext(station, current);
        if (playerId != null) {
            ctx = ctx.with("player_uuid", playerId.toString());
        }
        boolean started = core.getProcessEngine().tryStartProcess(station, recipeKey, ctx);
        if (started) {
            markDisplayDirty(station);
        }
        return started;
    }

    @Override
    public boolean handleManualInteraction(StationInstance station, Key itemKey, int amount) {
        if (station == null || itemKey == null) {
            return false;
        }
        boolean advanced = core.getProcessEngine().handleManualInteraction(station, itemKey, amount);
        if (advanced) {
            markDisplayDirty(station);
        }
        return advanced;
    }

    @Override
    public void markDisplayDirty(StationInstance station) {
        if (station == null) {
            return;
        }
        station.getComponent(DisplayComponent.class).ifPresent(d -> d.setDirty(true));
        station.getComponent(MultiSlotComponent.class).ifPresent(m -> m.setDirty(true));

        if (Bukkit.getServer() != null) {
            World world = Bukkit.getWorld(station.getPosition().worldName());
            if (world != null) {
                ProcessInstance proc = station.getComponent(ProcessComponent.class)
                        .flatMap(ProcessComponent::getActiveProcess)
                        .orElse(null);
                // If CroppyPlugin registered a StationViewerTracker supplier/service, sync immediately on main thread
                Optional<StationViewerTracker> trackerOpt = core.getService(StationViewerTrackerService.class)
                        .map(StationViewerTrackerService::tracker);
                trackerOpt.ifPresent(tracker -> tracker.syncStation(station, world, proc));
            }
        }
    }

    /**
     * Lightweight {@link dev.darkblade.croppy.api.registry.Service} holder for immediate display sync.
     */
    public record StationViewerTrackerService(StationViewerTracker tracker)
            implements dev.darkblade.croppy.api.registry.Service {
        public StationViewerTrackerService {
            Objects.requireNonNull(tracker, "tracker cannot be null");
        }
    }
}
