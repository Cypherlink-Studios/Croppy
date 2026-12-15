# Tasks

## 1. Virtual Interaction Barrier Clearance Engine

- [x] 1.1 Add `BARRIER_CLEARANCE_MARGIN = 0.03125f` and `MIN_BARRIER_INTERACTION_SIZE = 1.0625f` constants and a `spawnInteraction(Player, PacketStationDisplay, StationInteractionBox, double yOffset)` overload in `PacketEventsStationRenderer` (anchoring `spawnPos.y` at `pos.y() + yOffset` while keeping the 3-arg overload delegating with `yOffset = 0.0`), and verify with unit tests that the spawned entity Y coordinate reflects `yOffset` and metadata carries the provided width/height.
- [x] 1.2 Update `StationViewerTracker` to resolve the effective interaction box via a dedicated helper when `hide_base_block: true` (clamping width and height to `>= 1.0625f`, falling back to `1.0625f × 1.0625f` if `interactionBox` is omitted, and passing `-0.03125` as `yOffset` to `spawnInteraction`, while keeping exact dimensions and `0.0` offset when `hide_base_block: false`), applying the same clamping on `updateInteractionHitboxMetadata` state transitions, and verify with `StationViewerTrackerTest` covering undersized clamping, oversized preservation, omitted-box fallback, dynamic state updates, and `hide_base_block: false` pass-through.

## 2. Built-in Croppy Station YAML Alignment

- [x] 2.1 Update `croppy-paper/src/main/resources/stations/cooking_pot.yml`, `skillet.yml`, and `stove.yml` so `visual.interaction` declares `width: 1.0625` and `height: 1.0625` (and `cooking_pot.yml` `boiling` state hitbox declares `width: 1.0625`, `height: 1.1`), and add/extend a JUnit 5 station resource consistency test verifying every bundled station with `hide_base_block: true` declares `width >= 1.0625` and `height >= 1.0625` at base and state levels.

## 3. Full Verification Gate

- [x] 3.1 Run `.\gradlew.bat test` and `openspec validate --all` in `Croppy` and verify zero test failures and clean spec validation.
