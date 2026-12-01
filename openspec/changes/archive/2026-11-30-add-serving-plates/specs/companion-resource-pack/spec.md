# Spec Delta

## ADDED Requirements

### Requirement: Serving Plate Item and 3D Display Assets
The companion resource pack SHALL include 2D inventory item assets and 3D DecorAte display assets for `croppy:plate_clean` and v4 `croppy:plate_dirty` under `assets/croppy/` with atlas-compliant texture paths and strict JSON compliance across Minecraft 1.21.4 through 1.21.11.

#### Scenario: Resolving 2D plate item models in inventory
- **WHEN** a client renders `croppy:plate_clean` or `croppy:plate_dirty` in an inventory or hand
- **THEN** `assets/croppy/items/plate_clean.json` and `assets/croppy/items/plate_dirty.json` resolve to `assets/croppy/models/item/plate_*.json` and 16x16 `assets/croppy/textures/item/plate_*.png` (using the v4 `plate_dirty` texture)

#### Scenario: Resolving 3D plate display models for DecorAte
- **WHEN** a client renders `croppy:display/plate_clean` or `croppy:display/plate_dirty` on a world surface
- **THEN** `assets/croppy/items/display/plate_*.json` resolve to `assets/croppy/models/display/plate_*.json` (using the v4 38-element `plate_dirty` geometry with `display.fixed.translation: [0, 8, 0]`) and 64x64 `assets/croppy/textures/item/display/plate_*.png`
