# Design

## Context

See [proposal.md](proposal.md) for motivation. `CroppyPlugin` already registers `SoundService.class` on `CroppyCore` via `core.registerService(SoundService.class, this.soundService)`, and `PaperAddonContext` already delegates service lookups to `core.getService(...)` (as done in `getDatabaseService()`). However, `AddonContext` does not yet declare `getSoundService()`.

## Goals / Non-Goals

**Goals:**
- Expose `SoundService` to Java addons through `AddonContext.getSoundService()` without breaking existing `AddonContext` implementations or test stubs.
- Reuse the existing `SoundService` instance registered in `CroppyCore`.

**Non-Goals:**
- Modifying `SoundService` methods, `SoundRegistry`, or `SoundPlaybackMode` behavior.
- Migrating `Croppy-addons` Java controllers in this repository (that happens in `Croppy-addons` after a Croppy release).

## Decisions

1. **Return `Optional<SoundService>` with a default `Optional.empty()` implementation on `AddonContext`**
   - *Rationale*: Matches `getStationService()` and `getDatabaseService()` on `AddonContext`, preserves backwards compatibility for existing `AddonContext` test implementations (e.g., `TestAddonContext` in `Croppy-addons`), and avoids returning `null`.
   - *Alternative considered*: Returning nullable `SoundService` like `getPlayerEffectService()`, or exposing a generic `getService(Class<T>)` method on `AddonContext`. Rejected `null` return for null-safety conventions, and rejected generic `getService(Class<T>)` to keep the addon surface explicitly curated.

2. **Delegate `PaperAddonContext.getSoundService()` to `core.getService(SoundService.class)`**
   - *Rationale*: `CroppyPlugin` already registers `SoundService` on `CroppyCore` during startup, so no new constructor parameter or lifecycle wiring is needed in `PaperAddonContext` or `PaperAddonManager`.

## Risks / Trade-offs

- **Addon availability timing** → `SoundService` is registered in `CroppyPlugin` before addons are enabled, so `core.getService(SoundService.class)` is present during `onEnable`; returning `Optional.empty()` when `core == null` (e.g., isolated unit tests) keeps calls safe.
