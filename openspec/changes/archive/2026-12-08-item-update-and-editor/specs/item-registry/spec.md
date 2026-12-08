# item-registry Delta Specification

## ADDED Requirements

### Requirement: Typed Persistent Data Tag Support in ItemMetadataContributor
The system SHALL extend `ItemMetadataContributor` in `croppy-api` with pure-Java typed PDC value contracts (`PdcTagValue` supporting `STRING`, `INTEGER`, `LONG`, `DOUBLE`, `FLOAT`, `BYTE`, and `BOOLEAN`) and optional default methods for typed deserialization and serialization, maintaining full backwards compatibility with existing string-based contributors.

#### Scenario: Deserialize integer and string PDC tags in ItemFactory
- **WHEN** `ItemFactory` reconstructs a `StoredItem` from an `ItemStack` containing both `STRING` and `INTEGER` PDC tags
- **THEN** contributors receive all typed tags via the typed deserialization hook while legacy contributors overriding only `deserializeMetadata(Key, Map<String, String>)` continue receiving string tags unchanged

#### Scenario: Serialize typed PDC tags onto ItemStack
- **WHEN** a contributor returns typed PDC entries (such as `INTEGER` for `croppy:water_uses` or `croppy:durability`)
- **THEN** `ItemFactory` writes each tag using its matching Bukkit `PersistentDataType` instead of coercing it to `STRING`

### Requirement: Declarative Editable Field Hooks on ItemMetadataContributor
The system SHALL provide optional default methods on `ItemMetadataContributor` (`getEditableFields(StoredItem)` and `applyFieldEdit(StoredItem, String, Object)`) using pure-Java `EditableItemField` descriptors in `croppy-api` so addons and core contributors can expose editable runtime properties without depending on Bukkit or Paper.

#### Scenario: Backwards compatibility for contributors without editable fields
- **WHEN** an existing `ItemMetadataContributor` does not override `getEditableFields`
- **THEN** it returns an empty list by default and continues functioning identically during item creation and update

#### Scenario: Contributor declares and applies an editable field
- **WHEN** a contributor returns an `EditableItemField` (e.g., an integer field with min/max bounds) and `applyFieldEdit` is invoked with a valid value
- **THEN** the contributor returns the updated `StoredItem` reflecting the new property value

### Requirement: Built-In Core Contributors for Stateful Items
The system SHALL register built-in `ItemMetadataContributor` implementations for Croppy watering cans (`croppy:watering_can_tier`, `croppy:water_uses`, `croppy:water_level`, dynamic water lore) and custom PDC durability (`croppy:durability`) so their runtime state is preserved during item updates and editable through the unified contributor pipeline.

#### Scenario: Watering can round-trips through StoredItem without losing water uses
- **WHEN** a watering can with remaining water uses is converted via `toStoredItem` and rebuilt via `createBukkitItem`
- **THEN** its tier, remaining water uses, and formatted water-level lore are preserved accurately

#### Scenario: Custom durability round-trips through StoredItem
- **WHEN** a Croppy item carrying `croppy:durability` (INTEGER) is converted via `toStoredItem` and rebuilt via `createBukkitItem`
- **THEN** its `croppy:durability` integer tag is preserved with its exact remaining value
