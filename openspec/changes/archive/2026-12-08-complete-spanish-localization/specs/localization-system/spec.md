# localization-system Delta Specification

## ADDED Requirements

### Requirement: Rule Action Message Localization
The system SHALL resolve explicit `<i18n:...>` references in declarative rule `SEND_MESSAGE` action payloads against the target player's locale and the rule's namespace before rendering MiniMessage components.

#### Scenario: Rule message rendered in player's Spanish locale
- **WHEN** a player with client locale `es-ES` triggers a station rule whose `SEND_MESSAGE` payload contains `<i18n:rule.thermal_burn.message>`
- **THEN** the player receives the localized Spanish message rendered as a MiniMessage component without raw `<i18n:...>` tokens.

#### Scenario: Rule message fallback for literal text
- **WHEN** a rule's `SEND_MESSAGE` payload contains plain MiniMessage text without `<i18n:...>` references
- **THEN** the system renders the literal MiniMessage text unchanged.

### Requirement: Viewer-Localized Thermal Zone Display Labels
The system SHALL resolve visual thermal zone placeholders (`{thermal.zone}` in station holograms and `{station.thermal_zone}` in station menus) to localized display labels per viewing player's locale while keeping raw enum values available for condition expressions.

#### Scenario: Spanish viewer sees localized thermal zone in station hologram
- **WHEN** a player with client locale `es-ES` views a heated station hologram displaying `{thermal.zone}`
- **THEN** the hologram displays the Spanish thermal zone label from the locale catalog instead of the raw English enum name.

#### Scenario: Rule and state conditions still evaluate raw thermal zone tokens
- **WHEN** a station state or rule expression compares the thermal zone against canonical enum names such as `BOILING` or `HOT`
- **THEN** condition evaluation uses the canonical enum identifier regardless of any player's client locale.

### Requirement: Localized Station Experimentation, Item Catalog, and Fallback Station Status UI
The system SHALL localize all player-facing experimentation feedback messages (including the referenced recipe display name), item catalog category names and active-filter lore, and default/fallback station GUI status indicators per player locale.

#### Scenario: Experimentation feedback in Spanish
- **WHEN** a Spanish-locale player attempts station experimentation with empty inputs, an unknown combination, an unlearnable recipe, or an already-known recipe
- **THEN** the system sends the corresponding localized Spanish feedback message, including the localized recipe name when applicable.

#### Scenario: Item catalog category tabs and filter hints in Spanish
- **WHEN** a Spanish-locale player opens the item catalog menu
- **THEN** category tab names, active filter labels, click hints, navigation buttons, and overview lore render in Spanish.

#### Scenario: Core declarative menus and process phases in Spanish
- **WHEN** a Spanish-locale player opens the default station menu, item catalog, culinary compendium, or recipe detail menu for core recipes
- **THEN** all menu button labels, lore lines, core station holograms, and core process phase names render in Spanish.

### Requirement: Translatable Painting Variant Titles and Authors
The system SHALL register custom painting variants with client-translatable title and author components (`painting.<namespace>.<value>.title` and `.author`) preserving fallback text and leading style, and SHALL compile `content.painting.<value>.title` and `.author` locale entries into the companion resource pack language bundles.

#### Scenario: Spanish client views custom painting tooltip with companion pack
- **WHEN** a player with client locale `es-ES` and the companion resource pack enabled inspects a custom painting variant
- **THEN** the client displays the Spanish painting title and author from the compiled resource pack language file.

#### Scenario: Client without companion pack sees styled fallback
- **WHEN** a player without the companion resource pack inspects a custom painting variant
- **THEN** the client displays the variant's styled fallback title and author without raw translation keys.

### Requirement: Native Adventure Translatable Components for Vanilla Ingredients
The system SHALL render vanilla Minecraft item and block display names in compendium menus (recipe cards, recipe detail ingredients/tools/byproducts, and 3x3 crafting grid ingredients) as Adventure `TranslatableComponent`s referencing the material's native translation key (`item.minecraft.*` / `block.minecraft.*`) with a humanized fallback, allowing Minecraft clients to localize vanilla items natively without duplicating vanilla translation tables.

#### Scenario: Vanilla ingredient rendered as native translatable component
- **WHEN** a compendium menu renders a vanilla ingredient such as `minecraft:egg` or `minecraft:oak_planks`
- **THEN** the display name component is a `TranslatableComponent` with key `item.minecraft.egg` or `block.minecraft.oak_planks` and a humanized plain-text fallback so the client translates it into the player's language automatically.
