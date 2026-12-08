# item-editor Specification

## Purpose
Provides an interactive in-game GUI item editor and programmatic edit session model allowing administrators to inspect, add, modify, delete, and synchronize metadata on both Croppy custom items and vanilla items using a safe working-copy workflow.

## ADDED Requirements

### Requirement: Working-Copy Item Edit Session Lifecycle
The system SHALL manage each active GUI editing workflow through an isolated working-copy `ItemEditSession` bound to the editing administrator, the target player, the target inventory slot, and a snapshot of the original `ItemStack`, supporting live preview, undo/reset to initial snapshot, discard, and explicit Save.

#### Scenario: Open editor with cloned working copy
- **WHEN** an administrator opens the item editor targeting a player's non-empty slot
- **THEN** the system clones the target item into an edit session and displays a live preview without modifying the target player's slot until Save is clicked

#### Scenario: Discard or undo unsaved edits
- **WHEN** an administrator modifies fields in the editor and clicks Undo or Cancel/Discard
- **THEN** Undo restores the working copy to the initial snapshot while keeping the editor open, and Cancel closes the editor without modifying the target player's inventory

#### Scenario: Save edits to target slot with conflict detection
- **WHEN** an administrator clicks Save and the target player is online with the original item still in the target slot
- **THEN** the edited working copy is written to the target player's slot and a localized confirmation message is sent

#### Scenario: Detect target slot modification conflict on Save
- **WHEN** an administrator clicks Save after the target player moved or replaced the item in the target slot while the editor was open
- **THEN** the system warns the administrator of the slot conflict and requires an explicit second confirmation click to overwrite, or allows cancelling without data loss

#### Scenario: Handle target player offline on Save
- **WHEN** an administrator clicks Save after the target player has disconnected
- **THEN** the system informs the administrator that the target player is offline and does not silently discard the working copy

### Requirement: Full-Spectrum Item Metadata Editing in GUI
The system SHALL provide a structured hub GUI and sub-editors allowing administrators to add, modify, and delete presentation, visual, stack, Croppy core, addon contributor, typed PDC, and vanilla metadata on the working copy, using click interactions and `ChatPromptService` text/numeric input prompts.

#### Scenario: Edit display name and lore lines
- **WHEN** an administrator selects Display Name or Lore Editor in the hub GUI
- **THEN** the administrator can set or clear the MiniMessage display name via chat prompt, and add, edit, reorder, or delete individual MiniMessage lore lines with immediate preview updates

#### Scenario: Edit visual and stack properties
- **WHEN** an administrator opens Visuals or Stack controls in the hub GUI
- **THEN** the administrator can modify material, native `item_model` key, `custom_model_data`, skull texture, `painting_variant`, stack amount, and `max_stack_size`

#### Scenario: Edit Croppy core state and trigger in-editor Sync/Update
- **WHEN** the edited item is a Croppy item and the administrator opens Croppy Core or clicks Sync/Update
- **THEN** the administrator can view or adjust `croppy:item_id`, `croppy:category`, `croppy:quality`, `croppy:durability`, and watering can state, or invoke state-preserving Sync/Update against the current `ItemDefinition` directly on the working copy

#### Scenario: Edit typed PDC entries directly
- **WHEN** an administrator opens the PDC Inspector sub-editor
- **THEN** the administrator can browse all PDC keys with their types and values, add new typed entries (`STRING`, `INTEGER`, `LONG`, `DOUBLE`, `FLOAT`, `BYTE`, `BOOLEAN`), modify existing values, or delete entries

#### Scenario: Edit vanilla metadata
- **WHEN** an administrator opens the Vanilla Meta sub-editor
- **THEN** the administrator can add, adjust level, or remove enchantments, edit vanilla durability damage, toggle `ItemFlag`s, and inspect or clear consumable data components

### Requirement: Declarative Addon Contributor Editing
The system SHALL dynamically render an Addon Data sub-editor whenever one or more registered `ItemMetadataContributor` implementations expose editable fields for the item's reconstructed `StoredItem`, delegating edits back to the contributor and re-rendering the working copy.

#### Scenario: Edit addon-provided field from GUI
- **WHEN** an administrator edits a Croppy item whose supporting `ItemMetadataContributor` declares editable fields (such as integer, double, boolean, enum, or string properties)
- **THEN** the Addon Data sub-editor displays each field with its current value and bounds, applies validated edits through the contributor, and refreshes the working copy's PDC, lore, model, and preview

### Requirement: Vanilla Item Editing Support
The system SHALL allow opening the item editor on non-Croppy (vanilla) non-air items, enabling presentation, visual, stack, typed PDC, and vanilla metadata editing while disabling Croppy-only definition synchronization when no `croppy:item_id` is present.

#### Scenario: Open editor on a vanilla item
- **WHEN** an administrator runs `/croppy item edit` targeting a slot containing a vanilla `minecraft:diamond_sword`
- **THEN** the editor opens normally with Display Name, Lore, Visuals, Stack, PDC Inspector, and Vanilla Meta enabled, while Sync/Update indicates the item is not bound to a Croppy `ItemDefinition`
