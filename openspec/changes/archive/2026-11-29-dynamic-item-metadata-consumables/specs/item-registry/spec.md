# Spec Delta

## ADDED Requirements

### Requirement: Dynamic Consumable Properties via Metadata Contributors
The system SHALL allow registered `ItemMetadataContributor` implementations to optionally resolve `ConsumableProperties` for a `StoredItem`, applying native `FOOD`, `CONSUMABLE` (with empty vanilla consume-effects), `USE_REMAINDER`, and `USE_COOLDOWN` Data Components during item stack construction while overriding or supplementing static item definition defaults.

#### Scenario: Materialize dynamic consumable components for stateful StoredItem
- **WHEN** `ItemFactory` builds an `ItemStack` from a `StoredItem` whose base `ItemDefinition` omits `consumable` attributes, and a supporting `ItemMetadataContributor` returns `ConsumableProperties`
- **THEN** the constructed `ItemStack` receives native `FOOD`, `CONSUMABLE`, `USE_REMAINDER`, and `USE_COOLDOWN` Data Components derived from the contributor's `ConsumableProperties` and the `StoredItem` quality

#### Scenario: Empty container without contributor metadata remains non-consumable
- **WHEN** `ItemFactory` builds an `ItemStack` from an `ItemDefinition` or `StoredItem` with a non-consumable base material and no supporting contributor returns `ConsumableProperties`
- **THEN** the constructed `ItemStack` receives no `FOOD` or `CONSUMABLE` Data Components

#### Scenario: Preserve fallback to static ItemDefinition consumable properties
- **WHEN** `ItemFactory` builds an `ItemStack` from a `StoredItem` whose `ItemDefinition` declares static `ConsumableProperties` and no contributor returns an override
- **THEN** the constructed `ItemStack` retains the static `ItemDefinition` consumable Data Components scaled by `StoredItem` quality
