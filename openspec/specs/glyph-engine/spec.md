# glyph-engine Specification

## Purpose

Provides a declarative, addon-extensible bitmap glyph and pixel-shift engine that maps YAML-defined textures to collision-free Unicode Private Use Area (PUA) codepoints, compiles strict JSON Minecraft font definitions (`croppy:glyphs`), and resolves `<glyph:...>` and `<shift:N>` MiniMessage tags with per-player resource pack fallback.

## Requirements

### Requirement: Declarative Glyph Definition and YAML Loading
The system SHALL parse declarative glyph definitions from `glyphs/*.yml` (and nested YAML files) supporting both single-glyph documents and multi-glyph `glyphs:` maps, normalizing texture keys and validating all parameters fail-fast (`height` in `[1, 256]`, `ascent <= height`, and valid namespaced keys).

#### Scenario: Loading a multi-glyph YAML file
- **WHEN** `YamlGlyphLoader` parses a YAML file declaring multiple entries under `glyphs:` with `texture`, `height`, `ascent`, and `fallback`
- **THEN** the loader returns a `GlyphDefinition` for each entry with the default namespace applied to unnamespaced IDs and any trailing `.png` suffix stripped from texture keys

#### Scenario: Rejecting invalid ascent exceeding height
- **WHEN** a glyph YAML definition declares `height: 16` and `ascent: 20`
- **THEN** `GlyphDefinition` / `YamlGlyphLoader` rejects the entry with an `IllegalArgumentException` detailing the `ascent <= height` constraint so invalid Minecraft font JSON is never emitted

#### Scenario: Rejecting non-positive or oversized height
- **WHEN** a glyph YAML definition declares `height: 0` or `height: 512`
- **THEN** `GlyphDefinition` rejects the entry with an `IllegalArgumentException`

### Requirement: Deterministic Collision-Free PUA Codepoint Allocation
The system SHALL maintain a thread-safe `GlyphRegistry` that assigns deterministic Unicode PUA codepoints starting at `U+E000` in lexicographical `Key` order while skipping reserved shift ranges (`U+F700`–`U+F7FF` and `U+F800`–`U+F8FF`), preventing codepoint collisions across core and independent addons.

#### Scenario: Assigning deterministic codepoints across registration orders
- **WHEN** two registries register the same set of glyphs (`alpha:icon`, `croppy:diagram`, `winery:barrel`) in different insertion orders
- **THEN** both registries assign identical PUA codepoints (`U+E000`, `U+E001`, `U+E002`) sorted lexicographically by `Key`

#### Scenario: Skipping reserved space-font codepoint ranges
- **WHEN** codepoint allocation advances past `U+F6FF`
- **THEN** the registry skips `U+F700`–`U+F8FF` cleanly without colliding with `assets/croppy/font/glyphs.json` shift characters or `assets/croppy/font/default.json` negative-space characters

#### Scenario: Recomputing codepoints safely after unregistration
- **WHEN** a glyph is unregistered from `DefaultGlyphRegistry`
- **THEN** `getCodepoint(key)` returns `Optional.empty()` for the removed glyph and remains thread-safe for concurrent readers

### Requirement: Strict JSON Font Compilation and Pixel Shift Encoding
The system SHALL compile registered glyphs into strict UTF-8 JSON at `assets/croppy/font/glyphs.json` containing a binary power-of-two `space` provider (`U+F700`–`U+F70F` for `±1` through `±128` px) followed by one `bitmap` provider per registered glyph, and SHALL provide a deterministic pixel-shift encoder for arbitrary integer offsets.

#### Scenario: Compiling font JSON with space and bitmap providers
- **WHEN** `GlyphFontCompiler` compiles a registry containing `croppy:guide/watering` (`texture: croppy:gui/guides/watering`, `height: 48`, `ascent: 40`)
- **THEN** the compiler writes valid strict JSON to `assets/croppy/font/glyphs.json` containing the `space` provider (`U+F700`–`U+F70F`) and a `bitmap` provider with `"file": "croppy:gui/guides/watering.png"`, `"height": 48`, `"ascent": 40`, and its escaped single-character PUA codepoint

#### Scenario: Compiling font JSON when zero custom bitmap glyphs are registered
- **WHEN** `GlyphFontCompiler` compiles an empty `GlyphRegistry`
- **THEN** the compiler still writes a valid `assets/croppy/font/glyphs.json` containing the `space` provider so `<shift:N>` tags remain functional

#### Scenario: Encoding positive, negative, and zero pixel shifts
- **WHEN** `GlyphFontCompiler.encodeShift(int pixels)` is invoked with `24`, `-13`, and `0`
- **THEN** `24` encodes to the characters for `+16` and `+8`, `-13` encodes to `-8`, `-4`, and `-1`, and `0` returns an empty string

### Requirement: Configurable Glyph Display Modes and Isolated MiniMessage Tag Resolution
The system SHALL provide a configurable `resource-pack.glyph-mode` setting (`AUTO`, `ALWAYS_GLYPH`, `ALWAYS_FALLBACK`) and a `GlyphTagResolver` supporting `<glyph:ns:id>`, `<glyph:id>`, and `<shift:N>` tags with `NamedTextColor.WHITE` isolation and safe fallback rendering.

#### Scenario: Rendering an active bitmap glyph without color tinting or leakage
- **WHEN** MiniMessage renders `<gray>Before <glyph:croppy:guide/watering> After</gray>` with glyphs enabled
- **THEN** the resolved glyph component uses font `croppy:glyphs`, color `NamedTextColor.WHITE`, and the assigned PUA character, while `Before ` and ` After` retain `<gray>` styling

#### Scenario: Falling back when a player has not loaded the resource pack in AUTO mode
- **WHEN** `resource-pack.glyph-mode` is `AUTO` and a player whose pack status is not loaded views text containing `<glyph:croppy:guide/watering>` and `<shift:16>`
- **THEN** `<glyph:croppy:guide/watering>` renders the glyph's MiniMessage `fallback` text and `<shift:16>` renders as an empty component

#### Scenario: Forcing glyphs for externally hosted packs in ALWAYS_GLYPH mode
- **WHEN** `resource-pack.glyph-mode` is `ALWAYS_GLYPH`
- **THEN** `<glyph:...>` and `<shift:N>` resolve to font `croppy:glyphs` components regardless of Paper's `PlayerResourcePackStatusEvent` state

#### Scenario: Handling unregistered glyph keys gracefully
- **WHEN** a template references `<glyph:croppy:nonexistent>`
- **THEN** `GlyphTagResolver` returns an empty component without throwing exceptions or breaking surrounding MiniMessage tags

### Requirement: Semantic Crafting Preview Hover Tag Resolution
`GlyphTagResolver` SHALL support a `<craft_preview:ns:id>` (and unnamespaced `<craft_preview:id>`) MiniMessage tag that resolves the auto-registered `<ns>:craft_preview/<id>` bitmap glyph with calibrated vertical padding lines when glyphs are enabled, and renders a clean single-line fallback component with zero empty padding lines when glyphs are disabled.

#### Scenario: Rendering crafting preview tag inside a hover tooltip with glyphs enabled
- **WHEN** MiniMessage renders `<hover:show_text:'<gold>Rustic Stove</gold>\n<craft_preview:croppy:stove>'>` with glyphs enabled and `croppy:craft_preview/stove` registered in `GlyphRegistry`
- **THEN** `<craft_preview:croppy:stove>` resolves to a `NamedTextColor.WHITE` `croppy:glyphs` PUA glyph component accompanied by the calibrated newline padding required to prevent Minecraft tooltip clipping

#### Scenario: Degrading crafting preview tag cleanly without the resource pack
- **WHEN** `resource-pack.glyph-mode` is `AUTO` and a player without the companion resource pack views `<craft_preview:croppy:stove>` inside a hover tooltip
- **THEN** the tag renders only the glyph's single-line MiniMessage fallback text without emitting blank vertical padding lines

#### Scenario: Handling unknown crafting preview recipe gracefully
- **WHEN** a template references `<craft_preview:croppy:nonexistent>` and no matching preview glyph is registered
- **THEN** `GlyphTagResolver` renders a safe fallback or empty component without throwing exceptions or breaking the surrounding hover tag

### Requirement: Free-Use Inline and Large Item Icon Tag Resolution
`GlyphTagResolver` SHALL support `<icon:ns:id>`, `<icon:id>`, `<icon:ns:id:lg>`, and `<icon:id:lg>` MiniMessage tags that resolve auto-generated item and 3D station icon glyphs (`<ns>:item_icon/<id>` or `<ns>:item_icon_lg/<id>`) as `NamedTextColor.WHITE` components in font `croppy:glyphs` when glyphs are enabled, and degrade cleanly to empty components when glyphs are disabled or unregistered.

#### Scenario: Rendering an inline 3D station icon in menus or chat with glyphs enabled
- **WHEN** MiniMessage renders `<gold><icon:croppy:cooking_pot> Cooking Pot</gold>` with glyphs enabled and `croppy:item_icon/cooking_pot` registered
- **THEN** `<icon:croppy:cooking_pot>` resolves to a `NamedTextColor.WHITE` `croppy:glyphs` PUA component while ` Cooking Pot` retains `<gold>` styling

#### Scenario: Rendering a large 16px icon variant via :lg suffix
- **WHEN** MiniMessage renders `<icon:croppy:stove:lg>` with glyphs enabled and `croppy:item_icon_lg/stove` registered
- **THEN** `<icon:croppy:stove:lg>` resolves to the PUA codepoint assigned to `croppy:item_icon_lg/stove`

#### Scenario: Degrading cleanly without the resource pack or for unknown keys
- **WHEN** a player without the resource pack views `<icon:croppy:stove>` in `AUTO` mode, or a template references `<icon:croppy:nonexistent>`
- **THEN** the tag resolves to an empty component without throwing exceptions or leaving broken characters
