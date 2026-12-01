package dev.darkblade.croppy.api.station;

/**
 * Callback executed on the main server thread during station ticking for stations matching
 * the registered station key.
 */
@FunctionalInterface
public interface StationTickListener {

    /**
     * Invoked each station tick cycle for a loaded station instance.
     *
     * @param station    active station instance
     * @param deltaTicks elapsed server ticks since previous invocation
     */
    void onTick(StationInstance station, long deltaTicks);
}
