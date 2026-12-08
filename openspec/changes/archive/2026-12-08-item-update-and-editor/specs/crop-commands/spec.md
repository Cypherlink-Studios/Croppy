# crop-commands Delta Specification

## ADDED Requirements

### Requirement: Item Synchronization Administrative Command
The system SHALL provide `/croppy item update <target> <itemSelector> [--silent]` enforcing permission `croppy.admin.item.update` (granted by `croppy.admin`), scanning the full inventory (hotbar, storage, offhand, armor) of all resolved online players and updating matching Croppy items against their current `ItemDefinition` while preserving runtime state.

#### Scenario: Update specific item across all online players
- **WHEN** an administrator runs `/croppy item update @a croppy:tomato` or `/croppy item update @all croppy:tomato`
- **THEN** all `croppy:tomato` stacks across every online player's full inventory are synchronized with the current `ItemDefinition`, and concise localized summary feedback is sent to the administrator and affected players

#### Scenario: Update all Croppy items in a player's inventory silently
- **WHEN** an administrator runs `/croppy item update Steve @all --silent`
- **THEN** every registered Croppy item in Steve's full inventory (hotbar, storage, offhand, armor) is updated while preserving runtime state, the administrator receives a summary, and Steve receives no chat notification

#### Scenario: Update items by category, namespace, or held hand selector
- **WHEN** an administrator runs `/croppy item update @s @hand`, `/croppy item update @s @beverages`, or `/croppy item update @s @brewery`
- **THEN** the command updates only the main-hand Croppy item, Croppy items in category `beverages`, or Croppy items in namespace `brewery`, respectively

#### Scenario: Standard Minecraft player target selectors supported
- **WHEN** an administrator runs `/croppy item update` with `@a`, `@p`, `@s`, `@r`, `@all`, or an online player name
- **THEN** the system resolves the matching online player(s) with Cloud 2.0 tab completion and rejects unknown or offline player targets with a localized error

### Requirement: Interactive Item Editor Administrative Command
The system SHALL provide `/croppy item edit <target> [inv_slot]` enforcing permission `croppy.admin.item.edit` (granted by `croppy.admin`), opening the interactive GUI item editor for the executing administrator targeting a single online player's specified inventory slot (defaulting to main hand).

#### Scenario: Edit own main-hand item
- **WHEN** an in-game administrator runs `/croppy item edit @s`
- **THEN** the GUI item editor opens targeting the administrator's currently held main-hand item

#### Scenario: Edit another player's specific inventory slot
- **WHEN** an in-game administrator runs `/croppy item edit Steve offhand` or `/croppy item edit Steve 0`
- **THEN** the GUI item editor opens targeting Steve's offhand or slot 0 item respectively

#### Scenario: Reject console execution or empty target slot
- **WHEN** `/croppy item edit` is executed from the console, resolves to a non-existent/offline player, or targets an empty (air) slot
- **THEN** the system rejects execution and sends a clear localized error message without opening a GUI
