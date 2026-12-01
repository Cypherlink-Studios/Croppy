# Proposal

## Why

Upcoming first-party culinary expansions (starting with `croppy-cuisine` and its 1x1 Argentine Parrilla and Cutting Board workstations) require three reusable workstation capabilities that Croppy's core engine does not yet support: self-heating stations with an integrated firebox, independent multi-slot simultaneous cooking on a single block, and explicit GUI recipe selection before entering a manual-tool `AWAITING_INPUT` phase. Implementing these primitives in Croppy core avoids duplicating thermal, packet-display, and persistence machinery inside individual addons.

## What Changes

- **Self-Heating Stations (`self_heat`)**: Extend `PaperThermalEvaluator` and station configuration (`properties.self_heat: "true"`) so stations carrying both `HeatSourceComponent` and `ThermalComponent` converge toward their own active heat source output temperature (cooling to ambient when unlit or out of fuel) without requiring a separate heat block at `y - 1`.
- **Multi-Slot Station Processing & Persistence**: Introduce a pure-domain `MultiSlotComponent` (`croppy-api` / `croppy-core`) supporting `N` independent cooking/processing slots per station—each tracking its own `StoredItem`, active `ProcessInstance` (or elapsed ticks/phase), and per-slot typed variables (such as `flipped`, `doneness`, or `side`)—persisted via `StationBinaryCodec` and exposed to addons via `AddonContext` / station tick hooks.
- **Per-Slot Virtual Display Rendering**: Extend `StationVisualDefinition`, `PacketStationDisplay`, `PacketEventsStationRenderer`, and `StationViewerTracker` so multi-slot stations spawn, transform (aligned with station yaw), update, and clean up independent client-side virtual `ItemDisplay` entities at configured slot offsets.
- **Explicit Recipe Selection for Stations**: Extend `ProcessEngine` (`tryStartProcess` with an explicit recipe key), `MenuActionType` / `PaperMenuListener` (selecting a matching recipe from an input-filtered GUI), and `StationInteractListener` so stations where one input maps to multiple outputs (such as a cutting board) let the player select the target recipe before transitioning into an `AWAITING_INPUT` manual interaction phase.

## Capabilities

### New Capabilities
*(None — this change extends existing core workstation, thermal, process, and display capabilities.)*

### Modified Capabilities
- `culinary-thermal-system`: Support `self_heat` stations whose `ThermalComponent` evaluates and converges toward the station's own `HeatSourceComponent`.
- `crafting-stations`: Support multi-slot independent slot storage/state (`MultiSlotComponent`), binary persistence across chunk lifecycles, explicit recipe-key startup, and addon station tick/interaction hooks.
- `sequential-processes`: Support starting a process from an explicitly selected `RecipeDefinition` key while preserving auto-matching when no recipe key is specified.
- `station-virtual-displays`: Support rendering and LoD-culled synchronization of multiple per-slot virtual `ItemDisplay` entities positioned by configured slot spatial offsets and station placement yaw.

## Impact

- **`croppy-api`**: New `MultiSlotComponent` / `StationSlotState` interfaces or records under `dev.darkblade.croppy.api.station.component`, `StationVisualDefinition` slot display transform list, and optional `StationTickListener` registration on `AddonContext`.
- **`croppy-core`**: `DefaultMultiSlotComponent`, `YamlStationLoader` parsing for `self_heat` and `slot_displays`, `StationBinaryCodec` version bump (preserving backward compatibility for v6 payloads), and `ProcessEngine.tryStartProcess(..., Key recipeKey, ...)`.
- **`croppy-paper`**: `PaperThermalEvaluator` `self_heat` branch, `StationBlockListener` component attachment, `PaperStationTicker` multi-slot ticking & addon tick dispatch, `PacketStationDisplay` / `PacketEventsStationRenderer` / `StationViewerTracker` multi-slot display lifecycle, and `PaperMenuListener` explicit recipe selection action.
- **Cross-Repo Coordination**: Unblocks `add-cuisine-asado-addon` (`croppy-cuisine`) in `Croppy-addons`.
