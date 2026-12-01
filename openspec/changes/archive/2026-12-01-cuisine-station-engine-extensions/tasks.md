# Tasks

## 1. Self-Heating Station Evaluation

- [x] 1.1 Update `PaperThermalEvaluator.updateThermalState()` to evaluate a station's own `HeatSourceComponent` when `properties.self_heat` is `"true"`, converging toward its active output temperature or cooling to ambient when inactive, and verify with a JUnit 5 unit test in `croppy-paper` (`.\gradlew.bat :croppy-paper:test`).
- [x] 1.2 Ensure `StationBlockListener` and `PaperStationTicker` support stations declaring both `self_heat` (`heat_source: true` + `thermal: true`), replenishing fuel from storage and marking displays dirty on temperature/zone transitions, verified via `.\gradlew.bat :croppy-paper:test`.

## 2. Multi-Slot Domain Component, Codec, and Addon Tick Hooks

- [x] 2.1 Add pure-domain `StationSlotState`, `MultiSlotComponent`, and `StationTickListener` contracts to `croppy-api` (plus `AddonContext.registerStationTickListener(...)` with lifecycle teardown tracking) and verify compilation via `.\gradlew.bat :croppy-api:build`.
- [x] 2.2 Implement `DefaultMultiSlotComponent` in `croppy-core`, extend `YamlStationLoader` to parse `multi_slot_count` / `slot_displays` spatial transforms, and add unit tests covering slot state mutations and YAML parsing (`.\gradlew.bat :croppy-core:test`).
- [x] 2.3 Upgrade `StationBinaryCodec` to `CURRENT_VERSION = 7` serializing/deserializing `MultiSlotComponent` slot items, progress, phases, and scalar attributes while keeping v6 legacy payload deserialization intact, verified by JUnit 5 round-trip and backward-compatibility tests (`.\gradlew.bat :croppy-core:test`).
- [x] 2.4 Wire `MultiSlotComponent` initialization/break drops in `StationBlockListener`, addon `StationTickListener` invocation in `PaperStationTicker`, and cleanup in `PaperAddonManager` on addon disable, verified via `.\gradlew.bat :croppy-paper:test`.

## 3. Per-Slot Virtual Display Projection

- [x] 3.1 Extend `StationVisualDefinition` (`croppy-api` / `croppy-core`) with optional `List<DisplayTransform> slotTransforms` and verify YAML loading via `YamlStationLoader` unit tests (`.\gradlew.bat :croppy-core:test`).
- [x] 3.2 Extend `PacketStationDisplay`, `PacketEventsStationRenderer`, and `StationViewerTracker` to spawn, yaw-rotate, selectively update, and destroy virtual `ItemDisplay` entities for each occupied slot in `MultiSlotComponent`, verified by unit/renderer tests and `.\gradlew.bat :croppy-paper:test`.

## 4. Explicit Recipe-Key Process Startup

- [x] 4.1 Add `ProcessEngine.tryStartProcess(StationInstance, Key recipeKey, EvaluationContext)` in `croppy-core` validating inputs and start conditions directly for the targeted recipe without cross-recipe ambiguity, verified with JUnit 5 unit tests covering matching, missing inputs, and failed conditions (`.\gradlew.bat :croppy-core:test`).
- [x] 4.2 Add explicit recipe selection dispatch support in `PaperMenuListener` (`SELECT_RECIPE` / `StationActionContributor` integration) so selection-enabled stations can present an input-filtered recipe GUI and initiate the chosen recipe into `AWAITING_INPUT`, verified via `.\gradlew.bat :croppy-paper:test`.

## 5. End-to-End Integration Verification

- [x] 5.1 Run full `.\gradlew.bat test` and `openspec validate --all` across `Croppy` confirming zero compilation errors, zero test failures, and valid OpenSpec deltas.
