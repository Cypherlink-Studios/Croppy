# Design

## Context

See `proposal.md` for motivation. In `croppy-paper`, virtual `Interaction` entities for crafting stations are spawned by `PacketEventsStationRenderer.spawnInteraction(...)` at `(pos.x() + 0.5, pos.y(), pos.z() + 0.5)` with metadata dimensions taken directly from `StationInteractionBox` (or state-specific hitbox overrides) evaluated in `StationViewerTracker.syncStation(...)`. When `hide_base_block: true`, `StationBlockListener`, `StationViewerTracker`, and `StationVirtualInteractionPacketListener` mask the physical block on the client as `minecraft:barrier` (1×1×1 solid block `[x, x+1] × [y, y+1] × [z, z+1]`).

Because Minecraft's client raycast tests blocks before clipping entity hits to the block hit distance, any face of the `Interaction` entity that lies inside or flush with the `1×1×1` barrier causes clicks on that face to hit the unbreakable barrier instead of sending `INTERACT_ENTITY`.

## Goals / Non-Goals

**Goals:**
- Guarantee that every station with `hide_base_block: true` (built-in or from any addon) clears all 6 faces of the masked 1×1×1 barrier block by at least `0.03125` blocks (0.5 Minecraft pixel).
- Preserve exact custom dimensions and `pos.y()` anchoring for stations with `hide_base_block: false`.
- Keep `croppy-api` and `croppy-core` binary-compatible with zero breaking API changes.
- Align built-in station YAMLs (`cooking_pot.yml`, `skillet.yml`, `stove.yml`) with the `1.0625 × 1.0625` clearance standard and verify via automated tests.

**Non-Goals:**
- Changing the physical base block masking mechanism away from `minecraft:barrier`.
- Modifying crop virtual displays (`VirtualBlockDisplay`) or non-station decorative entities.
- Changing station visual 3D model scales or transforms.

## Decisions

### Decision 1: Symmetric 0.5-pixel (`0.03125` block) per-face clearance envelope
- **Choice**: Define constants in the Paper station display layer:
  - `BARRIER_CLEARANCE_MARGIN = 0.03125f` (0.5 Minecraft pixel = `0.5 / 16`)
  - `MIN_BARRIER_INTERACTION_SIZE = 1.0f + 2.0f * BARRIER_CLEARANCE_MARGIN` (`1.0625f`)
  - When `hideBaseBlock` is `true`:
    - `spawnPos = new Vector3d(pos.x() + 0.5, pos.y() - BARRIER_CLEARANCE_MARGIN, pos.z() + 0.5)`
    - `effectiveWidth = Math.max(box.width(), MIN_BARRIER_INTERACTION_SIZE)`
    - `effectiveHeight = Math.max(box.height(), MIN_BARRIER_INTERACTION_SIZE)`
- **Rationale**: Horizontally, `Interaction` entities are centered at `pos.x + 0.5, pos.z + 0.5`, so `width = 1.0625` yields `[x - 0.03125, x + 1.03125]` and `[z - 0.03125, z + 1.03125]`. Vertically, `Interaction` entities extend upward from `spawnY` to `spawnY + height`, so shifting `spawnY` to `pos.y - 0.03125` with `height = 1.0625` yields `[y - 0.03125, y + 1.03125]`. Every face protrudes symmetrically by 0.5 pixel.
- **Alternatives considered**:
  - *1.0 pixel per face (`1.125`, `margin = 0.0625`)*: Doubles overlap between adjacent stations placed side-by-side (`0.125` blocks shared seam) and increases accidental clicks on neighboring blocks.
  - *YAML-only fix without `-Y` offset*: Leaves the `-Y` bottom face permanently flush with the barrier and fails to protect third-party addons that misconfigure smaller hitboxes.

### Decision 2: Backward-compatible renderer overloads and tracker-level resolution
- **Choice**:
  - In `StationViewerTracker`, compute the effective `StationInteractionBox` via a dedicated helper `resolveEffectiveInteractionBox(StationInteractionBox configuredBox, boolean hideBaseBlock)`:
    - If `!hideBaseBlock`, return `configuredBox` unchanged (may be `null`).
    - If `hideBaseBlock` and `configuredBox == null`, return `new StationInteractionBox(1.0625f, 1.0625f)`.
    - If `hideBaseBlock` and `configuredBox != null`, return clamped `new StationInteractionBox(Math.max(configuredBox.width(), 1.0625f), Math.max(configuredBox.height(), 1.0625f))`.
  - In `PacketEventsStationRenderer`, add a `spawnInteraction(Player, PacketStationDisplay, StationInteractionBox, double yOffset)` overload (keeping the existing 3-arg method delegating with `yOffset = 0.0` for backward compatibility with existing tests/callers). When `hideBaseBlock` is `true`, `StationViewerTracker` passes `-0.03125` as `yOffset`.
- **Rationale**: Keeps `StationInteractionBox` in `croppy-api` untouched, preserves existing method signatures, makes `StationViewerTrackerTest` and `PacketEventsStationRenderer` unit-testable in isolation, and guarantees both `spawnInteraction` and `updateInteractionHitboxMetadata` always receive clamped dimensions.

### Decision 3: Align built-in YAML definitions and enforce via resource test
- **Choice**: Update `cooking_pot.yml` (`1.0625 × 1.0625`, boiling state `width: 1.0625, height: 1.1`), `skillet.yml` (`1.0625 × 1.0625`), and `stove.yml` (`1.0625 × 1.0625`), and add a JUnit 5 test asserting all bundled stations with `hide_base_block: true` declare `width >= 1.0625` and `height >= 1.0625`.
- **Rationale**: Even though the engine clamps at runtime, keeping the YAML source of truth consistent avoids confusion for contributors inspecting station configs.

## Risks / Trade-offs

- **[Adjacent station seam overlap]** Two stations placed directly next to each other overlap by `0.0625` blocks (1 pixel) at their shared face. → Acceptable and standard for barrier-backed virtual stations; 0.5 px per face minimizes this compared to 1 px per face.
- **[Low-profile stations like `skillet`]** Because the underlying client block is a full 1×1×1 `minecraft:barrier`, the interaction hitbox covers the full 1.0625-tall barrier volume rather than only the 0.30-tall skillet mesh. → Intentional and required; leaving the upper 0.70 of the barrier uncovered makes clicking from above hit the unbreakable barrier.
- **[Existing unit tests asserting exact unhidden hitbox values]** Existing `StationViewerTrackerTest` cases that test `hide_base_block: false` must remain unaffected, while any test case with `hide_base_block: true` and small boxes must be checked/updated for the new clamping behavior. → Verified by keeping clamping strictly gated on `hideBaseBlock == true` and running `./gradlew.bat test`.
