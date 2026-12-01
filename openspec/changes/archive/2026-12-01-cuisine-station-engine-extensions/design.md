# Design

## Context

Croppy's station engine currently assumes one `ThermalComponent` heated from `y - 1`, one active `ProcessInstance` per `StationInstance`, one `PROCESS_ITEM` virtual display entity in `PacketStationDisplay`, and unambiguous first-match recipe selection in `ProcessEngine.tryStartProcess()`. See `proposal.md` for why upcoming culinary expansions (`croppy-cuisine`) need self-heating stations, simultaneous multi-slot processing, and explicit recipe-key startup.

Constraints:
- `croppy-api` must remain pure Java 21 with zero external dependencies.
- `croppy-core` must remain free of Bukkit/Paper/PacketEvents/Kyori imports.
- `StationBinaryCodec` must remain backward-compatible with existing version 6 station payloads on disk/PDC/SQLite.
- Virtual PacketEvents rendering and Bukkit world/block reads must execute on the server main thread.

## Goals / Non-Goals

**Goals:**
- Allow any station with `properties.self_heat: "true"` and both `HeatSourceComponent` + `ThermalComponent` to heat from its own firebox cleanly.
- Provide a domain-level `MultiSlotComponent` (`croppy-api` / `croppy-core`) with binary persistence and multi-slot virtual `ItemDisplay` rendering in `croppy-paper` (`PacketStationDisplay` / `PacketEventsStationRenderer` / `StationViewerTracker`).
- Provide scoped `AddonContext` station tick hooks so addons can implement domain-specific multi-slot rules (e.g., grill flipping, doneness curves) without polluting core with recipe-specific logic.
- Support explicit recipe-key initiation in `ProcessEngine` and an input-filtered recipe selector flow in the station GUI.

**Non-Goals:**
- Implementing Argentine Asado recipes, Parrilla flipping, or Cutting Board content inside `Croppy` core (those belong in `croppy-cuisine`).
- Breaking existing single-slot stations (`skillet`, `cooking_pot`, `stove`) or requiring YAML changes on existing workstations.

## Decisions

### 1. Self-Heating Evaluation via `properties.self_heat`
- **Decision**: Extend `PaperThermalEvaluator.updateThermalState()` to check if the station defines `self_heat` (`Boolean.parseBoolean(station.getDefinition().properties().getOrDefault("self_heat", "false"))`) and owns a `HeatSourceComponent`. When true, evaluate `HeatSourceResult` directly from the station's own `HeatSourceComponent` (`isActive()` / `getOutputTemperature()`) instead of querying `posBelow` (`y - 1`).
- **Alternative considered**: Creating a separate `SelfHeatedThermalComponent`. Rejected because reusing `HeatSourceComponent` + `ThermalComponent` keeps `heat.*` and `thermal.*` placeholders, `stove`-style fuel replenishment, `croppy:thermometer`, and `StationStateEvaluator` expressions working out of the box.

### 2. Pure-Domain `MultiSlotComponent` + Addon `StationTickListener` Hook
- **Decision**: Add `StationSlotState` (immutable/thread-safe slot container holding `int slotIndex`, `Optional<StoredItem> item`, `long elapsedTicks`, `String phase`, `TypedVariableStore` or scalar attribute map) and `MultiSlotComponent` in `croppy-api`, implemented by `DefaultMultiSlotComponent` in `croppy-core` (`slots` configured via `StationDefinition.properties` such as `multi_slot_count` and `slot_displays` spatial transforms in `StationVisualDefinition`). Expose `AddonContext.registerStationTickListener(Key stationKey, StationTickListener listener)` so addons can tick custom slot mechanics (flipping, doneness, burning) with automatic cleanup on addon disable.
- **Alternative considered**: Running full multi-process FSMs inside `ProcessEngine` for every slot simultaneously. Rejected as overly rigid for mechanics like continuous grill doneness + flip windows, whereas a structured `MultiSlotComponent` + `StationTickListener` keeps persistence, display sync, and break-drops in core while letting addons own bespoke culinary physics.

### 3. `StationBinaryCodec` v7 Upgrade with v6 Fallback
- **Decision**: Bump `StationBinaryCodec.CURRENT_VERSION` from `6` to `7`. After the existing v6 `VariableStore` payload, write a boolean `hasMultiSlot` and serialize slot count, per-slot `StoredItem`, elapsed ticks, phase string, and scalar attributes. When reading `version <= 6`, skip the multi-slot trailer so existing worlds load seamlessly.
- **Alternative considered**: Storing multi-slot data only in addon SQLite tables. Rejected because keeping slot items inside `StationBinaryCodec` guarantees chunk load/unload atomicity and clean item drops on `StationBlockListener.onBlockBreak`.

### 4. Dynamic Per-Slot Virtual Displays in `PacketStationDisplay`
- **Decision**: Extend `StationVisualDefinition` with an optional `List<DisplayTransform> slotTransforms` (`slot_displays` in `YamlStationLoader`). `PacketStationDisplay` lazily allocates deterministic virtual entity IDs/UUIDs per slot index, and `PacketEventsStationRenderer` / `StationViewerTracker` spawn/update/destroy only occupied slot `ItemDisplay`s rotated around the station center by `station.getYaw()`.
- **Alternative considered**: Spawning real Bukkit `ItemDisplay` entities. Rejected because Croppy's `station-virtual-displays` architecture explicitly forbids persistent world display entities to prevent entity leaks and chunk bloat.

### 5. Explicit Recipe Selection in `ProcessEngine` & Station Menu
- **Decision**: Add `ProcessEngine.tryStartProcess(StationInstance station, Key recipeKey, EvaluationContext context)` which validates that the station's `StorageComponent` satisfies the specific `RecipeDefinition` inputs and `start_conditions`, consumes inputs, and initializes `ProcessInstance` directly. Pair this with a menu action (`SELECT_RECIPE` / `StationActionContributor` dispatch) so multi-output stations (like a cutting board) open an input-filtered recipe selector GUI and lock the chosen recipe into its initial `AWAITING_INPUT` phase.
- **Alternative considered**: Requiring a separate station item or input item per cut. Rejected because the player experience explicitly calls for placing raw meat on the board and choosing the desired cut in GUI before cutting with a knife.

## Risks / Trade-offs

- **[Packet overhead with 4+ slot displays per station]** → Only spawn/update `ItemDisplay` packets for occupied slots whose item/transform changed (`slotDirty` tracking) within the existing 24-block `PROCESS_ITEM` LoD radius.
- **[Fuel storage vs cooking slots collision on self-heating stations]** → Dedicated firebox fuel slot handling on `self_heat` stations reads fuel from `StorageComponent` inputs (or fuel-filtered slots) while grill food items reside in `MultiSlotComponent`, keeping fuel and food cleanly separated.
- **[Codec version bump regression]** → Add JUnit 5 round-trip tests in `croppy-core` verifying both v6 legacy deserialization and v7 `MultiSlotComponent` serialization/deserialization.
