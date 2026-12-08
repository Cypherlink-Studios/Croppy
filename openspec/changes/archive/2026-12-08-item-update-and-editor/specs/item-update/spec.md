# item-update Specification

## Purpose
Provides a state-preserving item synchronization engine and public API that updates existing Croppy item stacks against their current `ItemDefinition` while retaining accumulated runtime state, metadata contributor state, vanilla enchantments/damage, and foreign third-party PersistentDataContainer (PDC) entries.

## ADDED Requirements

### Requirement: State-Preserving Item Stack Synchronization
The system SHALL synchronize an existing Croppy item stack against its currently registered `ItemDefinition`, updating base material, display name, lore, `item_model`, `custom_model_data`, skull texture, `painting_variant`, consumable data components, max stack size, and static YAML PDC entries while preserving runtime state.

#### Scenario: Update item whose YAML definition changed
- **WHEN** an existing Croppy item stack in a player's inventory is updated after its `ItemDefinition` changed display name, lore, `item_model`, or consumable properties
- **THEN** the updated stack reflects the latest definition attributes and preserves the original stack amount

#### Scenario: Update item whose base material changed
- **WHEN** an existing Croppy item stack is updated after its `ItemDefinition` changed `material` (for example from `minecraft:paper` to `minecraft:apple`)
- **THEN** the system constructs a stack of the new material with the updated definition metadata while preserving runtime Croppy state, contributor metadata, compatible enchantments, and foreign PDC entries

#### Scenario: Preserve Croppy quality grade during update
- **WHEN** an existing Croppy item stack carrying `croppy:quality` (e.g., quality 3) is updated
- **THEN** the updated stack retains `croppy:quality = 3` and recomputes quality-scaled consumable data components and auto-lore when enabled

### Requirement: Contributor Runtime State Preservation
The system SHALL extract and re-apply all runtime metadata managed by registered `ItemMetadataContributor` implementations during an item update so dynamic properties (such as beverage aging, batch provenance, volume, seal state, watering can uses, and custom durability) survive synchronization and re-render with current localization and presentation rules.

#### Scenario: Preserve Brewery beverage aging and batch metadata on update
- **WHEN** a packaged beverage bottle carrying `brewery:batch_id` and related contributor tags is updated
- **THEN** the contributor deserializes the batch metadata, re-serializes its PDC tags onto the updated stack, and re-renders the current display name, aging/ABV/sweetness lore, `item_model`, dynamic consumable properties, and `max_stack_size`

#### Scenario: Preserve watering can water level and custom durability on update
- **WHEN** a partially used watering can or a tool with custom `croppy:durability` is updated
- **THEN** the updated stack retains the exact remaining water uses or custom durability value and renders updated visuals consistent with the current definition

### Requirement: Vanilla and Third-Party Metadata Preservation
The system SHALL preserve vanilla enchantments, vanilla item damage (when applicable to the target material), and foreign third-party PDC entries (keys outside Croppy-managed static YAML keys and contributor-managed keys) with their original data types during an item update, while overwriting display name and lore from the current definition and dynamic contributors.

#### Scenario: Preserve vanilla enchantments and damage during update
- **WHEN** a Croppy tool with vanilla enchantments and partial vanilla durability damage is updated
- **THEN** the updated stack retains its enchantments and damage value while refreshing its definition display name, lore, and model

#### Scenario: Preserve foreign third-party plugin PDC tags with original types
- **WHEN** a Croppy item carrying a third-party plugin PDC tag (such as `otherplugin:soulbound` as BYTE or `otherplugin:shop_id` as INTEGER) is updated
- **THEN** the updated stack preserves `otherplugin:soulbound` and `otherplugin:shop_id` verbatim with their original types and values

#### Scenario: Overwrite stale display name and lore from definition
- **WHEN** a Croppy item has outdated display name or lore lines (including prior anvil renames) and is updated
- **THEN** the updated stack replaces display name and lore with the current `ItemDefinition` values plus any dynamic contributor overrides and lore

### Requirement: Orphaned and Non-Croppy Item Safety
The system SHALL skip vanilla (non-Croppy) items and orphaned Croppy items whose `croppy:item_id` is no longer present in `ItemRegistry` without modifying or destroying them, reporting skipped counts in the update result.

#### Scenario: Skip unregistered Croppy item safely
- **WHEN** a bulk update encounters an item with `croppy:item_id` pointing to an unregistered key (e.g., from an unloaded addon)
- **THEN** the item stack is left untouched in its slot and counted as skipped/unregistered in the update summary

### Requirement: Public Item Update Service API
The system SHALL expose a platform-agnostic `ItemUpdateService` port and immutable result summary records (`ItemUpdateResult`, `ItemUpdateStatus`) so internal commands and external addons can trigger state-preserving updates programmatically and inspect per-item outcomes.

#### Scenario: Programmatic update returns structured outcome
- **WHEN** a caller invokes the item update service on a stack or player inventory
- **THEN** the service returns a structured result indicating how many stacks were scanned, updated, unchanged, or skipped (with reasons)
