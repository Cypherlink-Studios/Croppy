## ADDED Requirements

### Requirement: Per-Item Vanilla Interaction Overrides in Item Definitions
The system SHALL support an optional `vanilla-interactions` (or `vanilla_interactions`) mapping in `items/*.yml` and store it as an immutable `Map<VanillaInteractionType, Boolean>` on `ItemDefinition`, preserving backward-compatible constructors that default to an empty map.

#### Scenario: Parse valid vanilla-interactions overrides from item YAML
- **WHEN** an item YAML file defines `vanilla-interactions` with valid category keys (such as `block-place: false` or `block_entity_interact: false`)
- **THEN** `YamlItemLoader` parses the entries into `ItemDefinition#vanillaInteractionOverrides()` mapped to their corresponding `VanillaInteractionType` enum values

#### Scenario: Omitted vanilla-interactions defaults to empty overrides
- **WHEN** an item YAML file omits `vanilla-interactions`
- **THEN** `ItemDefinition#vanillaInteractionOverrides()` returns an empty immutable map

#### Scenario: Unknown vanilla-interactions key logs a warning without failing item load
- **WHEN** an item YAML file contains an unrecognized key under `vanilla-interactions`
- **THEN** `YamlItemLoader` logs a descriptive warning and ignores the unknown entry while loading the remaining valid entries

### Requirement: Undeclared Consumable Component Stripping on Custom Item Construction
The system SHALL strip native vanilla `FOOD` and `CONSUMABLE` Data Components when constructing or updating a custom `ItemStack` in `ItemFactory` if the item has neither static `ConsumableProperties` nor dynamic contributor consumable properties AND `block-undeclared-consume` resolves to `true` for that item.

#### Scenario: Non-consumable item backed by vanilla food strips FOOD and CONSUMABLE components
- **WHEN** `ItemFactory` constructs `brewery:grape` (`minecraft:sweet_berries`) which declares no `food`, `consumable`, or `effects` section, and `block-undeclared-consume` resolves to `true`
- **THEN** the resulting `ItemStack` has its native `FOOD` and `CONSUMABLE` Data Components removed so players cannot initiate the vanilla eating animation

#### Scenario: Declared consumable item retains its configured FOOD and CONSUMABLE components
- **WHEN** `ItemFactory` constructs `croppy_cuisine:garlic` (`minecraft:potato`) which declares a `food:` section, or an item with dynamic contributor consumable properties
- **THEN** `ItemFactory` applies the declared `FOOD` and `CONSUMABLE` Data Components normally and does not strip them

#### Scenario: Undeclared consumable stripping is skipped when overridden to false
- **WHEN** `block-undeclared-consume` resolves to `false` for an item without `ConsumableProperties` (via `config.yml` or item YAML override)
- **THEN** `ItemFactory` leaves the base material's native `FOOD` and `CONSUMABLE` Data Components intact
