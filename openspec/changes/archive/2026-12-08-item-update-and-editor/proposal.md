# Proposal

## Why

When Croppy item definitions change across plugin updates, addon releases, or YAML edits (material, display name, lore, `item_model`, consumable properties, localization, or static PDC metadata), existing items already in player inventories remain stale. Recreating those items manually destroys accumulated runtime state such as crop quality, beverage aging/batch provenance (e.g., Brewery batches), watering can water levels, custom durability, vanilla enchantments, or third-party plugin PDC tags. Administrators also lack an in-game way to inspect, modify, or fix individual item properties without external NBT tools.

## What Changes

- Introduce a **state-preserving item update engine** (`ItemUpdateService` + Paper implementation) that rebuilds existing Croppy `ItemStack`s from their current `ItemDefinition` while preserving runtime Croppy/addon state, vanilla enchantments and damage, and foreign third-party PDC entries with their original types.
- Extend `ItemMetadataContributor` in `croppy-api` with **typed PDC tag support** (`PdcTagValue`) and optional **declarative editable field descriptors** (`EditableItemField` + `applyFieldEdit`) while remaining 100% backwards-compatible with existing addon contributors.
- Register built-in core metadata contributors for stateful Croppy items (**watering cans** and **custom PDC durability**) so they participate uniformly in both item updates and editing.
- Add an **interactive GUI Item Editor** (`ItemEditorMenuController` + `ItemEditSession`) using a working-copy model (live preview, Save with slot-conflict detection, Undo, Cancel, and one-click Sync/Update against `ItemDefinition`) supporting both Croppy items and vanilla items.
- Add administrative commands under `/croppy item`:
  - `/croppy item update <target> <itemSelector> [--silent]` supporting Minecraft player selectors (`@a`, `@p`, `@s`, `@r`), `@all`, and online player names; item selectors (`namespace:id`, `@all`, `@hand`, `@<category>`, `@<namespace>`); and full player inventory scanning (hotbar, storage, offhand, armor).
  - `/croppy item edit <target> [inv_slot]` supporting single-player targets (`<playername>`, `@s`, `@p`, `@r`) and optional slot specification (defaulting to main hand; accepting `0..40` or slot aliases).
- Add granular permission nodes `croppy.admin.item.update` and `croppy.admin.item.edit` (children of `croppy.admin`) and localized MiniMessage templates for all command feedback and GUI labels.

## Capabilities

### New Capabilities
- `item-update`: State-preserving item synchronization engine and public API that updates existing Croppy items against current `ItemDefinition`s while retaining runtime state, contributor data, vanilla enchantments/damage, and foreign PDC tags.
- `item-editor`: Working-copy interactive GUI item editor and edit session API enabling administrators to add, modify, delete, and sync presentation, visuals, Croppy core state, addon contributor fields, typed PDC tags, and vanilla metadata on both Croppy and vanilla items.

### Modified Capabilities
- `item-registry`: Extend `ItemMetadataContributor` with typed PDC metadata support and optional declarative editable field hooks, and unify built-in stateful items (watering cans and custom durability) under the contributor SPI.
- `crop-commands`: Add `/croppy item update <target> <itemSelector> [--silent]` and `/croppy item edit <target> [inv_slot]` commands with player/item target selectors, slot resolution, and localized summary feedback.

## Impact

- **`croppy-api`**: New pure-Java value records and ports (`PdcTagValue`, `PdcTagType`, `EditableItemField`, `EditableFieldType`, `ItemUpdateOptions`, `ItemUpdateResult`, `ItemUpdateService`) and default methods on `ItemMetadataContributor`. Zero external dependencies preserved.
- **`croppy-core`**: Pure-Java metadata contributor implementations (or helpers) for custom durability and watering can state serialization/editing, plus unit tests.
- **`croppy-paper`**:
  - `ItemFactory` extended to read/write typed PDC tags for contributors and expose item update/reconstruction primitives.
  - New `PaperItemUpdateService`, `ItemEditSession`, `ItemEditorMenuController`, player/item selector parsers in `CroppyTargetSelectors`, and command handlers in `CroppyCommands`.
  - `ChatPromptService` extended with generic text/number prompt support for editor inputs.
  - `plugin.yml` updated with `croppy.admin.item.update` and `croppy.admin.item.edit` permissions; `en-US.yml` / `es-ES.yml` updated with localization keys.
- **Addons (e.g., `Croppy-addons` Brewery)**: Backwards-compatible out of the box for `/croppy item update`; addons can optionally override `getEditableFields` / `applyFieldEdit` in a follow-up to expose domain-specific fields (such as beverage aging/maturity) in the GUI editor.
- **Out of Scope (Phase 1)**: Updating items stored inside world containers, crafting stations, or offline player inventories.
