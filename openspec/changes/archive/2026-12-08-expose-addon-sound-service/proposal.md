# Proposal

## Why

Croppy v0.23.0 introduced `SoundService` and exposed `AddonContext.getSoundRegistry()` for declarative addon sound definitions, but `AddonContext` does not yet expose `SoundService` itself. As a result, Java-based addon controllers (such as `CuttingBoardController`, `ParrillaController`, and `BreweryCommand` in `Croppy-addons`) cannot dispatch sounds through Croppy's per-player resource pack fallback and `SoundPlaybackMode` pipeline and must fall back to raw Bukkit `playSound` calls.

## What Changes

- Add `default Optional<SoundService> getSoundService()` to `AddonContext` in `croppy-api`, matching the existing `getStationService()` pattern.
- Implement `getSoundService()` in `PaperAddonContext` in `croppy-paper` to return the active `SoundService` registered on `CroppyCore` / `CroppyPlugin` (or `Optional.empty()` when unavailable).
- Add unit tests verifying that `AddonContext.getSoundService()` defaults to `Optional.empty()` and returns the active `SoundService` when wired in `PaperAddonContext`.

## Capabilities

### New Capabilities

### Modified Capabilities
- `addon-system`: Expose `SoundService` on `AddonContext` via `getSoundService()` so Java addons can dispatch logical and raw sound effects through Croppy's fallback-aware sound engine.

## Impact

- `croppy-api`: `dev.darkblade.croppy.api.addon.AddonContext`
- `croppy-paper`: `dev.darkblade.croppy.platform.paper.addon.PaperAddonContext` (and `PaperAddonManager` / `CroppyPlugin` wiring if `SoundService` is not yet passed to `PaperAddonContext`)
- Downstream addons (`Croppy-addons`) can migrate Java-side `playSound` calls to `SoundService` once released.
