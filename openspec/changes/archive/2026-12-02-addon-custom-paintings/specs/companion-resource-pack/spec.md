# companion-resource-pack Delta Specification

## ADDED Requirements

### Requirement: Custom Painting Texture Merging and Validation
The companion resource pack pipeline SHALL merge painting textures located at `assets/<namespace>/textures/painting/<asset_id>.png` from host and addon asset sources into the compiled unified pack, and SHALL emit diagnostic warnings during pack compilation when a registered custom painting variant's `assetId` lacks a corresponding texture file in the merged pack.

#### Scenario: Merging addon painting textures into unified pack
- **WHEN** an enabled addon provides `assets/winery/textures/painting/vineyard_harvest.png` and `/croppy pack build` (or startup pack build) executes
- **THEN** the compiled pack ZIP contains `assets/winery/textures/painting/vineyard_harvest.png` matching the painting variant's `assetId` (`winery:vineyard_harvest`)

#### Scenario: Reporting missing painting texture during pack build
- **WHEN** `PaintingRegistry` contains a registered painting with `assetId: "winery:missing_art"` and neither the base pack nor any enabled addon provides `assets/winery/textures/painting/missing_art.png`
- **THEN** the resource pack service logs a clear diagnostic warning naming the painting key and expected texture path without aborting pack compilation
