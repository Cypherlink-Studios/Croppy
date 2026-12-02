# item-registry Delta Specification

## ADDED Requirements

### Requirement: Custom Painting Variant Item Binding
The system SHALL support an optional `painting-variant` (or `painting_variant`) namespaced key on `ItemDefinition` (`items/*.yml`) and persist it onto constructed `minecraft:painting` `ItemStack` instances via PDC metadata (`croppy:painting_variant`), allowing custom items, catalogs, and crafting recipes to produce placeable custom paintings across Minecraft 1.21.4 through 1.21.11.

#### Scenario: Parsing and building an item bound to a custom painting variant
- **WHEN** an item definition specifies `material: "PAINTING"` and `painting-variant: "winery:vineyard_harvest"`
- **THEN** `ItemFactory` constructs a `minecraft:painting` stack carrying `croppy:painting_variant = "winery:vineyard_harvest"` in its `PersistentDataContainer` alongside its display name, lore, and optional `item-model`

#### Scenario: Backward compatibility for items without painting variant
- **WHEN** an item definition omits `painting-variant`
- **THEN** `ItemDefinition.getPaintingVariant()` returns `Optional.empty()` and `ItemFactory` attaches no `croppy:painting_variant` PDC entry
