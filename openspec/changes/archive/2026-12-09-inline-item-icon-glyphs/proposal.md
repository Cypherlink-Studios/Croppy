# Proposal

## Why

`PreviewIconResolver` and `ModelIsometricRenderer` can now synthesize crisp 16×16 icons for both flat 2D items and 3D Blockbench models (stations, cookware, vessels) across Croppy Core and all installed addons. Exposing these auto-generated icons as a free-use `<icon:...>` MiniMessage tag allows menus, chat messages, actionbars, station holograms, and guide pages to embed any item or 3D station icon inline without manually declaring `glyphs/*.yml` entries for every asset.

## What Changes

- Add **`ItemIconGlyphGenerator`** inside the companion resource pack compilation pipeline (`PaperResourcePackService`) sharing the same `PreviewIconResolver` instance as `CraftingPreviewGlyphGenerator`:
  - Iterates every registered item in `ItemRegistry` (core + addons), resolves its 16×16 PNG (2D sprite or 3D isometric Blockbench render), writes `assets/croppy/textures/font/item_icon/<ns>/<id>.png`, and registers two lightweight `GlyphDefinition`s pointing to that single PNG:
    - Inline size (`<ns>:item_icon/<id>`, `height: 10`, `ascent: 8`) aligned with standard 8px Minecraft text in menus, lore, chat, actionbars, and holograms.
    - Large size (`<ns>:item_icon_lg/<id>`, `height: 16`, `ascent: 12`) for Written Book headers and featured callouts.
  - Clears stale `item_icon/*` and `item_icon_lg/*` glyphs before regenerating on reload.
- Extend **`GlyphTagResolver`** with a semantic `<icon:...>` MiniMessage tag supporting `<icon:ns:id>`, `<icon:id>`, `<icon:ns:id:lg>`, and `<icon:id:lg>`, isolated with `NamedTextColor.WHITE` in `croppy:glyphs` font and degrading cleanly to empty text when glyphs are disabled or the key is unknown.
- Add JUnit 5 unit tests covering PNG synthesis for 2D items and 3D isometric stations, font compilation, reload cleanup, and `<icon:...>` tag resolution in active, large, fallback, and unknown-key modes.

## Capabilities

### New Capabilities
<!-- None; extends existing glyph-engine and companion-resource-pack capabilities. -->

### Modified Capabilities
- `glyph-engine`: Add semantic `<icon:...>` MiniMessage tag resolution supporting inline (`10px`) and large (`16px` `:lg`) auto-generated item/station icons with `WHITE` isolation and clean fallback degradation.
- `companion-resource-pack`: Add automatic `ItemIconGlyphGenerator` synthesis of 2D and 3D isometric item/station icon glyphs for all registered core and addon items during resource pack compilation.

## Impact

- `croppy-paper/src/main/java/dev/darkblade/croppy/platform/paper/resourcepack/ItemIconGlyphGenerator.java`: New generator class reusing `PreviewIconResolver` and `ModelIsometricRenderer`.
- `croppy-paper/src/main/java/dev/darkblade/croppy/platform/paper/resourcepack/PaperResourcePackService.java`: Share `PreviewIconResolver` across `CraftingPreviewGlyphGenerator` and `ItemIconGlyphGenerator` before `GlyphFontCompiler`.
- `croppy-paper/src/main/java/dev/darkblade/croppy/platform/paper/glyph/GlyphTagResolver.java`: Add `<icon:...>` tag resolution.
- `croppy-paper/src/test/java/dev/darkblade/croppy/platform/paper/resourcepack/ItemIconGlyphGeneratorTest.java`: Unit test suite.
