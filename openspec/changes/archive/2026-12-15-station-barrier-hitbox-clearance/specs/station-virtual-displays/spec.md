## ADDED Requirements

### Requirement: Barrier-Masked Station Interaction Hitbox Clearance
When a crafting station enables `hide_base_block: true`, the system SHALL ensure its virtual `Interaction` entity's bounding box protrudes by at least `0.03125` blocks (0.5 Minecraft pixel) beyond all six faces of the client-masked 1×1×1 `minecraft:barrier` block so players in Survival mode can reliably interact with and dismantle the station from any angle.

#### Scenario: Clamp undersized interaction hitbox on barrier-masked station spawn
- **WHEN** a station with `hide_base_block: true` declares an interaction box smaller than `1.0625` in width or height (for example `width: 0.6, height: 0.8`)
- **THEN** the virtual `Interaction` entity is spawned with effective width `max(width, 1.0625)` and effective height `max(height, 1.0625)` anchored at `(pos.x + 0.5, pos.y - 0.03125, pos.z + 0.5)`

#### Scenario: Preserve oversized dimensions while anchoring bottom face below barrier
- **WHEN** a station with `hide_base_block: true` transitions to a state with a hitbox larger than `1.0625` (for example `width: 1.0625, height: 1.1`)
- **THEN** the virtual `Interaction` entity preserves the larger configured dimension while maintaining minimum clearance of `0.03125` blocks on all six faces of the masked block

#### Scenario: Provide default clearance hitbox when interaction box is omitted
- **WHEN** a station declares `hide_base_block: true` without an explicit `visual.interaction` box
- **THEN** the system spawns a default virtual `Interaction` entity with `width: 1.0625`, `height: 1.0625`, anchored at `(pos.x + 0.5, pos.y - 0.03125, pos.z + 0.5)`

#### Scenario: Keep exact configured hitbox and block-base anchor when base block is not hidden
- **WHEN** a station sets `hide_base_block: false` and declares a custom interaction box (for example `width: 0.8, height: 0.5`)
- **THEN** the virtual `Interaction` entity is spawned at `(pos.x + 0.5, pos.y, pos.z + 0.5)` with its exact configured `width` and `height` without barrier clamping

#### Scenario: Apply barrier clearance floor on dynamic state hitbox updates
- **WHEN** a station with `hide_base_block: true` changes active state and updates its interaction hitbox metadata
- **THEN** the updated metadata enforces `effectiveWidth >= 1.0625` and `effectiveHeight >= 1.0625`
