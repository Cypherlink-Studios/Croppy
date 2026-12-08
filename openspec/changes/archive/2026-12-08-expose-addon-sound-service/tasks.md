# Tasks

## 1. API Contract (`croppy-api`)

- [x] 1.1 Add `default Optional<SoundService> getSoundService()` returning `Optional.empty()` to `AddonContext` in `croppy-api`, with Javadoc matching `getStationService()`, and verify `:croppy-api:compileJava` succeeds.

## 2. Paper Adapter & Tests (`croppy-paper`)

- [x] 2.1 Implement `getSoundService()` in `PaperAddonContext` delegating to `core.getService(SoundService.class)` (returning `Optional.empty()` when `core == null`) and add unit tests covering both the default `AddonContext` fallback and `PaperAddonContext` delegation; verify `./gradlew.bat test` passes with zero failures.
