## ADDED Requirements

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
