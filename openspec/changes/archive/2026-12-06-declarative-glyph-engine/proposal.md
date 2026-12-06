# Change Proposal: Declarative Glyph Engine

## Why

Croppy and its addons need a standardized, extensible way to embed custom bitmap images, diagrams, and icons directly inside MiniMessage-rendered surfaces (written book guide pages, GUI titles, item lore, action bars, and chat messages) across Minecraft 1.21.4 through 1.21.11 clients. Currently, Croppy only defines a static negative-space `default.json` font and lacks any registry, YAML loader, automated resource pack font compiler, or MiniMessage tag resolver for custom bitmap glyphs.

Without a declarative glyph engine, core plugins and addons cannot safely share Unicode Private Use Area (PUA) codepoints without colliding, cannot compile bitmap font definitions automatically during `/croppy pack build`, and cannot degrade gracefully for players who declined or have not loaded the companion resource pack.

## What Changes

- **Pure-Java Glyph Contracts (`croppy-api`)**:
  - Introduce immutable `GlyphDefinition` record (`Key key`, `Key texture`, `int height`, `int ascent`, `String fallback`), `GlyphRegistry` (`extends Registry<GlyphDefinition>, Service`) with deterministic PUA codepoint lookup, and `GlyphDisplayMode` (`AUTO`, `ALWAYS_GLYPH`, `ALWAYS_FALLBACK`).
  - Expose backwards-compatible default methods `AddonContext.getGlyphRegistry()` and `ResourcePackService.hasLoadedPack(UUID)`.
- **Deterministic Core Engine & Font Compiler (`croppy-core`)**:
  - Implement thread-safe `DefaultGlyphRegistry` assigning deterministic PUA codepoints starting at `U+E000` (sorted by `Key`, skipping reserved negative-space block `U+F800–U+F8FF` and pixel-shift block `U+F700–U+F7FF`).
  - Implement `YamlGlyphLoader` supporting both single-glyph and multi-glyph (`glyphs:`) YAML files under `glyphs/` with fail-fast validation (`height > 0`, `ascent <= height`, valid keys and texture keys).
  - Implement `GlyphFontCompiler` generating strict JSON `assets/croppy/font/glyphs.json` containing a binary power-of-two `space` provider (`±1` to `±128` px at `U+F700–U+F70F`) for horizontal shifts and one `bitmap` provider per registered glyph.
  - Add `AddonResourceCategory.GLYPHS` (`glyphs`) for granular addon extraction and disk-override discovery, and wire `DefaultGlyphRegistry` into `CroppyCore`.
- **Paper Platform Integration (`croppy-paper`)**:
  - Load core `glyphs/*.yml` on startup and core reload while preserving addon-owned glyphs.
  - Discover, track, and cleanly decommission addon `glyphs/*.yml` (supporting JAR bundles with disk-override precedence) via `PaperAddonManager`, `PaperAddonContext`, and `AddonDecommissioner`.
  - Integrate `GlyphFontCompiler` into `PaperResourcePackService.buildPackAsync()`, validate that every registered glyph's PNG texture exists in the compiled ZIP (logging clear warnings when missing), and track per-player resource pack load state (`PlayerResourcePackStatusEvent` + `PlayerQuitEvent`).
  - Add `resource-pack.glyph-mode` (`AUTO` default) to `config.yml` and `PluginConfig`.
  - Implement `GlyphTagResolver` supporting `<glyph:ns:id>`, `<glyph:id>`, and `<shift:N>` in `PaperMessageService` and `PaperMenuRenderer`, rendering isolated `WHITE`-colored glyph components (`font: croppy:glyphs`) when glyphs are active and MiniMessage `fallback` strings (with `<shift:N>` as no-op) otherwise.

## Capabilities

### New Capabilities
- `glyph-engine`: Declarative YAML bitmap glyph definitions, deterministic collision-free PUA codepoint allocation, strict JSON font compilation (`croppy:glyphs`), pixel-shift encoding, and fallback-aware MiniMessage tag resolution.

### Modified Capabilities
- `companion-resource-pack`: Compile registered bitmap glyphs and shift space providers into `assets/croppy/font/glyphs.json` during pack build, validate glyph PNG textures in the compiled ZIP, and track per-player pack load status.
- `addon-system`: Support declarative `glyphs/*.yml` discovery, `AddonResourceCategory.GLYPHS` extraction/disk overrides, `AddonContext.getGlyphRegistry()` tracking, core-reload preservation, and 5-phase decommissioning cleanup.
- `localization-system`: Resolve `<glyph:...>` and `<shift:N>` MiniMessage tags through `PaperMessageService` and `PaperMenuRenderer` using per-player resource pack state and `resource-pack.glyph-mode`.

## Impact

- **Affected modules**: `croppy-api`, `croppy-core`, `croppy-paper`.
- **Backwards compatibility**: All new `AddonContext` and `ResourcePackService` methods use `default` implementations so existing compiled addons remain binary-compatible.
- **Scope boundary (Out of Scope)**: No starter illustration PNGs, Compendium Hub menu, 3x3 crafting browser, or written-book guides are bundled in this change; those will be delivered in the follow-up Phase 2B change (`compendium-crafting-and-guides`) built on top of this engine.
