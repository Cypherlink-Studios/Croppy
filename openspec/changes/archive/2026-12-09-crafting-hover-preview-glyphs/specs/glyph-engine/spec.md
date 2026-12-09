## ADDED Requirements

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
