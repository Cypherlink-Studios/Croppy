## ADDED Requirements

### Requirement: Declarative Glyph and Pixel Shift Tag Rendering
The localization and menu rendering pipeline (`PaperMessageService` and `PaperMenuRenderer`) SHALL resolve `<glyph:ns:id>`, `<glyph:id>`, and `<shift:N>` tags during MiniMessage deserialization using the viewer's resource pack status and configured `resource-pack.glyph-mode`, without allowing untrusted dynamic arguments to inject glyph tags.

#### Scenario: Rendering glyph tags in localized messages per audience
- **WHEN** `PaperMessageService.render(audience, key, resolvers)` renders a localized template containing `<glyph:croppy:guide/watering>` for a player who has loaded the companion pack in `AUTO` mode
- **THEN** the rendered component embeds the `croppy:glyphs` font PUA glyph colored `NamedTextColor.WHITE`, whereas an audience without the pack (such as console or a player who declined) receives the glyph's `fallback` component

#### Scenario: Rendering glyph and shift tags in declarative menu titles and slot templates
- **WHEN** `PaperMenuRenderer` renders a menu title or item display name/lore containing `<shift:-8><glyph:croppy:menu_overlay>` for a viewing player
- **THEN** the renderer evaluates the viewing player's glyph eligibility and resolves both `<shift:...>` and `<glyph:...>` tags cleanly without tinting or italicizing the glyph

#### Scenario: Preventing glyph tag injection via untrusted dynamic placeholders
- **WHEN** an untrusted dynamic string argument containing `<glyph:croppy:guide/watering>` is passed via `Placeholder.unparsed(...)`
- **THEN** MiniMessage renders the literal string safely without resolving the injected glyph tag
