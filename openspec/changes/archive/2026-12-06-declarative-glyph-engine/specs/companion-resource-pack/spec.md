## ADDED Requirements

### Requirement: Glyph Font Compilation and Texture Validation
The companion resource pack build pipeline (`/croppy pack build` and startup builds) SHALL compile active core and addon `GlyphRegistry` definitions into `assets/croppy/font/glyphs.json` via `GlyphFontCompiler`, merge the generated font into the unified pack ZIP, and emit diagnostic warnings naming the glyph key and expected texture path whenever a registered glyph's PNG texture is missing from the compiled ZIP.

#### Scenario: Compiling glyph font into unified pack ZIP
- **WHEN** `GlyphRegistry` contains registered glyphs and `PaperResourcePackService.buildPackAsync()` executes
- **THEN** the compiled pack ZIP contains valid strict JSON at `assets/croppy/font/glyphs.json` declaring the `space` shift provider and every registered glyph's `bitmap` provider

#### Scenario: Warning on missing glyph PNG texture during pack build
- **WHEN** `GlyphRegistry` contains `croppy:guide/missing` pointing to texture `croppy:gui/guides/missing` and `assets/croppy/textures/gui/guides/missing.png` is absent from the merged ZIP
- **THEN** the resource pack service logs a clear diagnostic warning naming `croppy:guide/missing` and `assets/croppy/textures/gui/guides/missing.png` without aborting pack compilation

### Requirement: Per-Player Resource Pack Load Status Tracking
The resource pack service SHALL track which online players have successfully loaded the companion resource pack via `PlayerResourcePackStatusEvent` and expose `ResourcePackService.hasLoadedPack(UUID)`, clearing player state on decline, download failure, or disconnect.

#### Scenario: Recording successful resource pack load
- **WHEN** a player fires `PlayerResourcePackStatusEvent` with status `SUCCESSFULLY_LOADED`
- **THEN** `ResourcePackService.hasLoadedPack(player.getUniqueId())` returns `true`

#### Scenario: Clearing resource pack state on decline, failure, or quit
- **WHEN** a player declines or fails to load the resource pack, or disconnects (`PlayerQuitEvent`)
- **THEN** `ResourcePackService.hasLoadedPack(player.getUniqueId())` returns `false` and no stale UUID entries are retained
