# Proposal

## Why

All crafting stations configured with `hide_base_block: true` mask their physical base block on the client as `minecraft:barrier` (an unbreakable 1×1×1 solid block in Survival mode), so Survival players rely exclusively on hitting the virtual `Interaction` entity to interact with or dismantle the station. Today, stations with hitboxes smaller than or flush with the 1×1×1 barrier (such as `croppy:skillet` at height `0.30`) expose unbreakable barrier faces, and `PacketEventsStationRenderer` always spawns the `Interaction` entity at `pos.y()`, leaving the bottom (`-Y`) face flush with the barrier on every station.

## What Changes

- Enforce a minimum barrier-clearance envelope in the virtual station rendering pipeline whenever `hide_base_block: true`:
  - Expand/clamp the effective `Interaction` bounding box to at least `1.0625 × 1.0625` (0.5 Minecraft pixel = `0.03125` blocks protruding on every face: `-X`, `+X`, `-Y`, `+Y`, `-Z`, `+Z`).
  - Offset the `Interaction` entity's spawn Y coordinate to `pos.y() - 0.03125` when `hide_base_block: true` so the bottom (`-Y`) face also clears the barrier block.
  - Fall back to the default `1.0625 × 1.0625` barrier-clearance hitbox when `hide_base_block: true` and no explicit `visual.interaction` box is declared.
  - Apply the same minimum clamping on dynamic state hitbox updates (`updateInteractionHitboxMetadata`).
- Update the built-in Croppy station definitions (`cooking_pot.yml`, `skillet.yml`, `stove.yml`) so their declared `visual.interaction` boxes meet the `1.0625 × 1.0625` standard (preserving taller state overrides like `cooking_pot` boiling at `width: 1.0625, height: 1.1`).
- Add unit and resource consistency tests covering barrier hitbox clamping, `-Y` spawn offset, missing-hitbox fallback, and built-in station YAML definitions.

## Capabilities

### New Capabilities

<!-- None -->

### Modified Capabilities

- `station-virtual-displays`: Add requirement ensuring virtual `Interaction` hitboxes for stations with `hide_base_block: true` always clear all six faces of the client-masked `minecraft:barrier` block by at least 0.5 pixel (`0.03125` blocks) per face, including `-Y` spawn anchoring and fallback provisioning when no explicit hitbox is configured.

## Impact

- `croppy-paper`: `PacketEventsStationRenderer`, `StationViewerTracker`, and corresponding unit tests (`StationViewerTrackerTest`, renderer tests, and station resource consistency tests).
- `croppy-paper/src/main/resources/stations/`: `cooking_pot.yml`, `skillet.yml`, `stove.yml`.
- No breaking changes to `croppy-api` or `croppy-core` contracts; existing addons automatically inherit the engine-level barrier-clearance floor on all stations with `hide_base_block: true`.
