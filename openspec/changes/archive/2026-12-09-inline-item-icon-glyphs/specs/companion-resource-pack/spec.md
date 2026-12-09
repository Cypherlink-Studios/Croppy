## ADDED Requirements

### Requirement: Automatic Inline Item and 3D Station Icon Glyph Generation
During companion resource pack assembly, `ItemIconGlyphGenerator` SHALL resolve a 16×16 PNG (flat 2D sprite or 3D isometric Blockbench render via `PreviewIconResolver`) for every registered item in `ItemRegistry` across core and addons, emit `assets/croppy/textures/font/item_icon/<ns>/<id>.png`, and register both inline (`height: 10`, `ascent: 8`) and large (`height: 16`, `ascent: 12`) `GlyphDefinition`s into `GlyphRegistry` prior to `GlyphFontCompiler`.

#### Scenario: Generating inline and large icon glyphs for 2D items and 3D stations
- **WHEN** `ItemIconGlyphGenerator` runs against an `ItemRegistry` containing a 2D item (`croppy:wooden_can`) and a 3D Blockbench station (`croppy:cooking_pot`)
- **THEN** one 16×16 PNG per item is written under `assets/croppy/textures/font/item_icon/croppy/`, both `item_icon/*` and `item_icon_lg/*` glyphs register in `GlyphRegistry` referencing that shared PNG, and `GlyphFontCompiler` includes them in `assets/croppy/font/glyphs.json`

#### Scenario: Clearing stale auto-generated item icons on rebuild
- **WHEN** `ItemIconGlyphGenerator` runs again after an item is removed from `ItemRegistry`
- **THEN** stale `item_icon/*` and `item_icon_lg/*` entries are unregistered before current items are registered
