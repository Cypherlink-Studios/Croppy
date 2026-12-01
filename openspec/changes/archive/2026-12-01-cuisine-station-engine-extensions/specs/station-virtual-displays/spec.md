# Spec Delta

## ADDED Requirements

### Requirement: Per-Slot Virtual Item Display Projection
When a station declares slot display offsets for a multi-slot configuration, the virtual display renderer SHALL spawn, position (rotated by station placement yaw), update, and destroy an independent virtual `ItemDisplay` entity for each occupied slot without server entity persistence.

#### Scenario: Render occupied slots at yaw-aligned spatial offsets
- **WHEN** a player is within the process item viewing threshold of a 4-slot station with items in slots 0 and 2
- **THEN** two virtual `ItemDisplay` entities are spawned at their configured slot offsets rotated by the station's horizontal yaw, while empty slots remain hidden

#### Scenario: Update individual slot display on item or state change
- **WHEN** slot 1 transitions from raw to cooked or flips orientation while slot 0 remains unchanged
- **THEN** only slot 1's virtual `ItemDisplay` metadata is updated for tracking players without disturbing other slots

#### Scenario: Destroy all per-slot displays on station break or unload
- **WHEN** a multi-slot station is broken, its chunk unloads, or a player leaves viewing range
- **THEN** destroy packets are sent for every spawned slot display entity ID and no orphaned entities remain
