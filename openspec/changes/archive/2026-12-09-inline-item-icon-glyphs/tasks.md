# Tasks

## 1. Item Icon Glyph Generator & Resource Pack Wiring

- [x] 1.1 Implement `ItemIconGlyphGenerator` in `croppy-paper` using `PreviewIconResolver` to emit one 16×16 PNG per registered `ItemRegistry` item (2D sprite or 3D isometric Blockbench render) under `assets/croppy/textures/font/item_icon/<ns>/<id>.png` and register both `item_icon/*` (`height: 10`, `ascent: 8`) and `item_icon_lg/*` (`height: 16`, `ascent: 12`) glyphs in `GlyphRegistry` (clearing stale generated entries on rebuild).
- [x] 1.2 Wire `ItemIconGlyphGenerator` into `PaperResourcePackService.buildPackAsync()` sharing a single `PreviewIconResolver` instance with `CraftingPreviewGlyphGenerator` right before `GlyphFontCompiler.compile(...)`.

## 2. Semantic `<icon:...>` Tag & Unit Tests

- [x] 2.1 Extend `GlyphTagResolver` with `<icon:ns:id>`, `<icon:id>`, `<icon:ns:id:lg>`, and `<icon:id:lg>` supporting `NamedTextColor.WHITE` isolation in `croppy:glyphs` font and clean empty degradation when disabled or unknown.
- [x] 2.2 Add `ItemIconGlyphGeneratorTest` verifying 2D and 3D isometric PNG generation, shared PNG across inline & `:lg` glyphs, stale cleanup on rebuild, `GlyphFontCompiler` output, and `<icon:...>` MiniMessage tag rendering in active, `:lg`, fallback, and unknown-key modes.

## 3. End-to-End Verification

- [x] 3.1 Run `.\gradlew.bat test` and `openspec validate --all`, confirming 0 test failures and passing OpenSpec validation.
