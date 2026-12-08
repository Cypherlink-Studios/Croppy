# crop-commands Specification

## Purpose
Provides administrative commands, interactive inspection tools, debugging controls, hot-reload routines, and crop item distribution for Croppy.

## Requirements

### Requirement: Command Dispatch and Registration
The system SHALL register root command `/croppy` with subcommands using Incendo Cloud Paper 2.0 targeting `CommandSourceStack`, enforcing permission nodes for all administrative operations.

#### Scenario: Unauthorized player execution
- **WHEN** a player without permission `croppy.admin` runs `/croppy reload` or `/croppy inspect`
- **THEN** the system denies execution and sends an unauthorized error message.

#### Scenario: Command syntax feedback
- **WHEN** an administrator runs `/croppy` without subcommands or with invalid arguments
- **THEN** the system outputs command suggestions and usage help.

### Requirement: In-game Crop Inspection
The system SHALL provide an inspection command `/croppy inspect [x y z]` that displays real-time species, stage progress, environmental light, and water fluid levels formatted with localized MiniMessage templates, resolving targets by line of sight against virtual interaction entity hitboxes, physical crop blocks, and supporting soil.

#### Scenario: Inspect by line of sight
- **WHEN** an authorized player points at a registered crop block, its virtual interaction entity, or its supporting farmland within 5 blocks without solid block occlusion and runs `/croppy inspect`
- **THEN** the system resolves the targeted crop and displays its detailed status card localized to the player's client locale.

#### Scenario: Inspect by explicit coordinates
- **WHEN** an administrator runs `/croppy inspect <x> <y> <z>` targeting a registered crop block
- **THEN** the system displays the crop's species, current stage, progress percentage, ambient light level, and water fluid level in the sender's locale.

#### Scenario: Inspect non-crop block
- **WHEN** an administrator runs `/croppy inspect` pointing at a block or location with no registered crop instance or virtual interaction entity
- **THEN** the system sends a localized message stating that no active crop was found at that location.

#### Scenario: Inspect by line of sight on 3D crop interaction entity
- **WHEN** an authorized player points directly at an active 3D crop's virtual interaction entity within 5 blocks and runs `/croppy inspect`
- **THEN** the system resolves the targeted crop from the interaction entity bounding box and displays its detailed status card localized to the player's client locale.

### Requirement: Interactive Inspection Tool Item
The system SHALL support an interactive inspection tool item defined in the item registry with PersistentDataContainer key `croppy:item_id` set to `croppy:inspection_tool` backed by `minecraft:stick`, distributable via `/croppy item give` without relying on dedicated tool appearance keys in `config.yml`.

#### Scenario: Issue inspection tool
- **WHEN** an administrator runs `/croppy item give tools croppy:inspection_tool`
- **THEN** the system places the configured inspection tool item into the player's inventory backed by `minecraft:stick` with custom item model `croppy:inspection_tool`.

### Requirement: Interactive Inspection Tool Targeting
The system SHALL inspect registered crops when a player holding `croppy:inspection_tool` right-clicks a physical crop block, a virtual interaction entity, or supporting farmland via raytraced line-of-sight.

#### Scenario: Right-click crop with inspection tool
- **WHEN** a player holding the inspection tool right-clicks a registered crop block or aims at it within reach
- **THEN** the interaction is cancelled at lowest priority, preventing block placement or third-party wand actions, and the crop's real-time status card is displayed.

#### Scenario: Right-click non-crop block with tool
- **WHEN** a player holding the inspection tool right-clicks an unregistered block or air with no crop in line of sight
- **THEN** the interaction is cancelled and a notification indicates no crop exists at the targeted location.

#### Scenario: Right-click virtual interaction entity with inspection tool
- **WHEN** a player holding the inspection tool right-clicks a crop's virtual interaction entity
- **THEN** the interaction is intercepted, preventing crop harvesting or damage, and the crop's real-time status card is displayed.

#### Scenario: Right-click supporting farmland with inspection tool
- **WHEN** a player holding the inspection tool right-clicks farmland supporting an active crop
- **THEN** the interaction resolves the crop positioned immediately above the soil and displays its real-time status card.

### Requirement: Configuration Hot Reload
The system SHALL support reloading Croppy's own configuration settings (`growth`, `storage`, `locale`, and `logging` blocks in `config.yml`), YAML crop definitions, item definitions across all categories, stations, processes, menus, interactions, rules, crafting recipes, and localization resource files at runtime via `/croppy reload`, resetting temporary runtime debug channel overrides back to `config.yml` while leaving active addons and addon-owned registry entries untouched.

#### Scenario: Successful configuration reload
- **WHEN** an administrator runs `/croppy reload`
- **THEN** the system re-reads `config.yml`, reloads all Croppy core definitions from disk, atomically refreshes the localization message catalog, resets runtime debug channels to `config.yml`, preserves all enabled addons and their registered entries without disabling or re-enabling addons, logs a concise reload summary, and sends a localized confirmation message

#### Scenario: Addon entries preserved across core reload
- **WHEN** one or more addons are enabled and an administrator runs `/croppy reload`
- **THEN** all species, items, categories, recipes, crafting recipes, menus, stations, processes, and interactions registered by those addons remain active and registered without triggering addon `onDisable` or `onEnable`

#### Scenario: Failed reload due to syntax error
- **WHEN** an administrator runs `/croppy reload` with an invalid definition YAML file or corrupted locale file
- **THEN** the error is logged to console and an error notification is sent to the sender while preserving existing valid registrations and catalogs

### Requirement: Debug Growth State Manipulation
The system SHALL provide `/croppy setstage <stageIndex>` and `/croppy setprogress <progress>` resolving targets by line of sight against virtual interaction entity hitboxes, physical crop blocks, and supporting soil to modify targeted crop state and re-synchronize visual display blocks immediately.

#### Scenario: Set stage index
- **WHEN** an administrator looks at a crop's virtual interaction entity, physical block, or supporting soil and executes `/croppy setstage 2`
- **THEN** the crop's stage is updated to index 2, progress is reset to 0.0, the visual block appearance is synchronized, and a confirmation message is displayed.

#### Scenario: Set progress percentage
- **WHEN** an administrator looks at a crop's virtual interaction entity, physical block, or supporting soil and executes `/croppy setprogress 0.75`
- **THEN** the crop's progress is updated to 0.75 without changing the stage index, and a confirmation is displayed.

#### Scenario: Out of range stage index
- **WHEN** an administrator executes `/croppy setstage 99` where the species only defines 4 stages
- **THEN** the system rejects the modification and displays an invalid stage index error.

### Requirement: Centralized Item Give Command
The system SHALL provide `/croppy item give <category> <item_id> [quantity] [--target <player>] [--silent]` with dynamic Cloud 2.0 tab completion, granting custom items to the target player (defaulting to command sender).

#### Scenario: Give item to command sender by default
- **WHEN** an administrator player runs `/croppy item give watering_cans croppy:copper_watering_can`
- **THEN** 1 copper watering can is placed into the executing player's inventory and a success message is displayed.

#### Scenario: Give item with target and quantity flags
- **WHEN** an administrator runs `/croppy item give fertilizers croppy:speed_gro 5 --target Steve`
- **THEN** 5 Speed-Gro fertilizer items are added to Steve's inventory, dropping at feet if full, and confirmation is sent to the administrator.

#### Scenario: Give item silently
- **WHEN** an administrator executes `/croppy item give seeds croppy:wheat_seeds 1 --target Steve --silent`
- **THEN** the item is added to Steve's inventory without sending a notification message to Steve.

#### Scenario: Dynamic autocompletion for categories and items
- **WHEN** a user enters `/croppy item give ` and presses tab
- **THEN** the system suggests all registered categories, and after choosing a category, suggests only item IDs registered under that category.

### Requirement: Item Registry Listing Command
The system SHALL provide `/croppy item list [category]` to display registered item definitions and their categories.

#### Scenario: List all registered items
- **WHEN** an administrator runs `/croppy item list`
- **THEN** the system displays all registered items grouped by category with their formatted display names and keys.

#### Scenario: List items filtered by category
- **WHEN** an administrator runs `/croppy item list seeds`
- **THEN** the system displays only items registered under the `seeds` category.

### Requirement: Culinary Recipe Book Player Command
The system SHALL provide a command `/croppy recipes [action] [query]` allowing players to open their culinary compendium cookbook interface directly, with support for pagination, dynamic category filters, search queries, and inventory-ready filtering.

#### Scenario: Open recipe compendium via command
- **WHEN** a player executes `/croppy recipes`
- **THEN** the culinary compendium GUI opens for that player displaying their discovered recipes

#### Scenario: Console execution rejection
- **WHEN** `/croppy recipes` is executed from the server console
- **THEN** the system rejects execution indicating that only in-game players can view the recipe book

#### Scenario: Filter compendium by category argument
- **WHEN** a player executes `/croppy recipes <category_key>`
- **THEN** the compendium opens filtered to the specified category

#### Scenario: Search compendium by text query
- **WHEN** a player executes `/croppy recipes search <query>`
- **THEN** the compendium opens displaying dishes matching the search term

#### Scenario: Filter compendium by ready dishes
- **WHEN** a player executes `/croppy recipes ready`
- **THEN** the compendium opens showing only dishes the player has ingredients to cook

### Requirement: Recipe Knowledge Administrative Commands
The system SHALL provide administrative commands `/croppy recipe give <player> <recipe>` and `/croppy recipe revoke <player> <recipe>` supporting individual recipe keys, `@all`, and `@<categoryKey>` (including unqualified `@<category>` shorthand) to grant or revoke recipe knowledge with concise summary feedback on bulk operations.

#### Scenario: Admin grants recipe discovery
- **WHEN** an administrator runs `/croppy recipe give Steve croppy:tomato_soup`
- **THEN** recipe `croppy:tomato_soup` is marked as discovered for Steve and single-recipe confirmation messages are displayed to both the administrator and Steve

#### Scenario: Admin grants recipes by category selector
- **WHEN** an administrator runs `/croppy recipe give Steve @soups` or `/croppy recipe give Steve @croppy:soups`
- **THEN** all registered recipes in category `croppy:soups` are marked as discovered for Steve and concise summary messages reporting the granted count are sent to the administrator and Steve without per-recipe chat spam

#### Scenario: Admin grants all recipes via selector
- **WHEN** an administrator runs `/croppy recipe give Steve @all`
- **THEN** all registered recipes are marked as discovered for Steve and summary confirmation feedback is sent to both the administrator and Steve

#### Scenario: Admin revokes recipe discovery
- **WHEN** an administrator runs `/croppy recipe revoke Steve croppy:tomato_soup`
- **THEN** Steve's knowledge state for `croppy:tomato_soup` is reset to unknown and a confirmation message is displayed

#### Scenario: Admin revokes recipes by category or all selector
- **WHEN** an administrator runs `/croppy recipe revoke Steve @soups` or `/croppy recipe revoke Steve @all`
- **THEN** all matching recipe knowledge entries for Steve are reset to unknown and a single summary confirmation is sent to the administrator

### Requirement: Addon Lifecycle Administrative Commands
The system SHALL provide administrative commands under `/croppy addon <list|status|load|unload|enable|disable|reload> [target]` with dynamic tab completion, accepting `<addonId>` or `@all` on lifecycle subcommands and enforcing permission `croppy.admin.addon` for all operations.

#### Scenario: Listing discovered addons
- **WHEN** an administrator executes `/croppy addon list`
- **THEN** the system outputs a formatted table showing each addon's ID, version, type (Java/Content Pack), lifecycle state, and dependencies

#### Scenario: Displaying detailed addon status
- **WHEN** an administrator executes `/croppy addon status <addonId>`
- **THEN** the system displays the addon's namespace, authors, loaded classes count, registered registry keys, active listeners, and task statistics

#### Scenario: Enabling an addon in hot
- **WHEN** an administrator executes `/croppy addon enable <addonId>` or `/croppy addon enable @all`
- **THEN** the system enables any pending dependencies first, invokes lifecycle initialization, activates resources, and displays a localized confirmation

#### Scenario: Disabling an addon in hot
- **WHEN** an administrator executes `/croppy addon disable <addonId>` or `/croppy addon disable @all`
- **THEN** the system triggers the 5-phase decommissioning protocol for the target addon(s) and displays a confirmation message

#### Scenario: Unloading an addon in hot
- **WHEN** an administrator executes `/croppy addon unload <addonId>` or `/croppy addon unload @all`
- **THEN** the system disables the target addon(s) if enabled, closes classloaders, severs dependency graph links, and confirms complete unloading

#### Scenario: Hard-reloading an addon or all addons
- **WHEN** an administrator executes `/croppy addon reload <addonId>` or `/croppy addon reload @all`
- **THEN** the system performs a hard reload (unloading target addon(s) and active dependents, rediscovering from disk, and re-enabling in topological dependency order) and reports a localized confirmation summary

#### Scenario: Rejecting legacy unprefixed all literal
- **WHEN** an administrator runs `/croppy addon enable all` or `/croppy addon reload all` without `@` and no addon is named `all`
- **THEN** the system rejects the argument as an unknown addon instead of matching all addons

#### Scenario: Unauthorized addon command execution
- **WHEN** a user without permission `croppy.admin.addon` runs any `/croppy addon` subcommand
- **THEN** execution is rejected with an unauthorized error message

### Requirement: Resource Pack Management Commands
The system SHALL provide administrative commands under `/croppy pack` to build the unified resource pack from discovered addon assets and dispatch the pack to connected players, requiring permission node `croppy.admin.pack`.

#### Scenario: Building the unified resource pack
- **WHEN** an administrator runs `/croppy pack build`
- **THEN** the system triggers asynchronous compilation of the resource pack, writes `croppy-unified-pack.zip` to the exports directory, updates the active SHA-1 checksum in memory, and outputs compilation time, byte size, and asset count formatted with MiniMessage

#### Scenario: Dispatching resource pack to target player
- **WHEN** an administrator runs `/croppy pack send <player>` with a valid online player name
- **THEN** the system sends the active resource pack prompt to that player and notifies the command sender

#### Scenario: Dispatching resource pack to all players from console
- **WHEN** the server console runs `/croppy pack send` without specifying a player
- **THEN** the system dispatches the resource pack prompt to all online players and outputs confirmation to the console

#### Scenario: Unauthorized pack command execution
- **WHEN** a player lacking permission `croppy.admin.pack` executes `/croppy pack build` or `/croppy pack send`
- **THEN** the system denies execution and returns a localized unauthorized error message

### Requirement: Interactive Command Listing and Output Formatting
The system SHALL format all command list outputs (`/croppy item list`, `/croppy recipe list`, `/croppy addon list`) using unified list headers `<gold><bold>=== <Title> (<count>) ===</bold></gold>` and bulleted items ` <dark_gray>•</dark_gray> <yellow><key></yellow> - <info>`, embedding interactive MiniMessage hover tooltips and click actions on all registered identifiers.

#### Scenario: Interactive item list entry
- **WHEN** an administrator runs `/croppy item list`
- **THEN** each displayed item key includes a hover tooltip with item details and a click action that suggests the corresponding `/croppy item give` command.

#### Scenario: Interactive recipe list entry
- **WHEN** an administrator runs `/croppy recipe list`
- **THEN** each displayed recipe key includes a hover tooltip with station/category info and a click action suggesting the grant command.

#### Scenario: Interactive addon list entry
- **WHEN** an administrator runs `/croppy addon list`
- **THEN** each displayed addon ID includes a hover tooltip and a click action that executes `/croppy addon status <id>`.

### Requirement: Localized Command Execution Feedback
The system SHALL deliver all command execution feedback, success messages, administrative notifications, and errors (including addon lifecycle actions and recipe transfers) exclusively through `PaperMessageService` using catalog translation keys prepended with `general.prefix`.

#### Scenario: Localized addon lifecycle feedback
- **WHEN** an administrator executes `/croppy addon load`, `/croppy addon enable`, `/croppy addon disable`, or `/croppy addon unload`
- **THEN** the outcome is reported using localized translation keys with dynamic arguments and `general.prefix`.

#### Scenario: Localized recipe unlock notification
- **WHEN** an administrator unlocks a recipe for a target player via `/croppy recipe give`
- **THEN** the target player receives a localized notification prepended with `general.prefix` in their client locale.

### Requirement: Plugin Update Administrative Commands
The system SHALL provide administrative commands under `/croppy update <check | apply>` with Cloud 2.0 dispatch, requiring permission node `croppy.admin.update`.

#### Scenario: Check for updates via command
- **WHEN** an authorized administrator runs `/croppy update check`
- **THEN** the system triggers an asynchronous release check and displays real-time version status, target release channel, and a clickable update prompt if a newer version is available.

#### Scenario: Apply available update via command
- **WHEN** an authorized administrator runs `/croppy update apply` while a newer version exists
- **THEN** the system asynchronously downloads, validates the SHA-256 checksum, stages the JAR in `plugins/update/`, and outputs localized progress and restart instructions.

#### Scenario: Apply update when already on latest version
- **WHEN** an administrator runs `/croppy update apply` and the plugin is already at or ahead of the latest remote version
- **THEN** the system terminates the command immediately with a message stating that no update is required.

#### Scenario: Unauthorized player update command execution
- **WHEN** a player lacking permission `croppy.admin.update` runs `/croppy update check` or `/croppy update apply`
- **THEN** the system denies execution with a standard permission error message.

### Requirement: Interactive Item Catalog Command
The system SHALL provide an administrative command `/croppy items [action] [query]` to open the interactive item catalog GUI, with tab filtering and navigation controls, requiring permission node `croppy.admin.items`.

#### Scenario: Open default catalog
- **WHEN** an authorized player executes `/croppy items`
- **THEN** the system opens the interactive item catalog GUI displaying all registered items.

#### Scenario: Open catalog filtered by category
- **WHEN** an administrator runs `/croppy items <category>` with a valid category name
- **THEN** the catalog opens directly filtered to the specified category.

#### Scenario: Open catalog search prompt
- **WHEN** an administrator runs `/croppy items search [query]`
- **THEN** if a query is provided, the catalog opens filtered to matching items; otherwise, an interactive chat prompt is started to capture the search query.

#### Scenario: Catalog navigation subcommands
- **WHEN** an administrator executes `/croppy items next` or `/croppy items prev`
- **THEN** the system updates the player's active catalog session to the respective page and re-renders the menu view.

#### Scenario: Console execution rejection
- **WHEN** the server console executes `/croppy items`
- **THEN** execution is rejected with a message stating that the command can only be executed by players.

#### Scenario: Unauthorized player execution
- **WHEN** a player lacking permission `croppy.admin.items` runs `/croppy items`
- **THEN** execution is rejected with a standard localized permission error message.

### Requirement: Administrative Crop Care Commands
The system SHALL provide administrative commands `/croppy water` and `/croppy fertilize <fertilizer>` resolving targets by line of sight against virtual interaction entity hitboxes, physical crop blocks, and supporting soil to hydrate or fertilize targeted crops.

#### Scenario: Water crop via line of sight
- **WHEN** an administrator looks at a crop's virtual interaction entity, physical block, or supporting soil and executes `/croppy water`
- **THEN** the targeted crop is hydrated for the current day, supporting farmland moisture is set to maximum, hydration particles are spawned, and a confirmation message is displayed.

#### Scenario: Fertilize crop via line of sight
- **WHEN** an administrator looks at a crop's virtual interaction entity, physical block, or supporting soil and executes `/croppy fertilize <fertilizer>` with a valid fertilizer key
- **THEN** the targeted crop receives the fertilizer, fertilizer particles are spawned, and a confirmation message is displayed.

### Requirement: Runtime Debug Channel Management
The system SHALL provide `/croppy debug` administrative subcommands (`status`, `toggle <channel>`, `enable <channel>`, `disable <channel>`, `all`, `off`) restricted to permission `croppy.admin` to inspect and toggle active console debug channels at runtime without restarting the server.

#### Scenario: Querying active debug configuration
- **WHEN** an authorized administrator executes `/croppy debug status`
- **THEN** the system responds with a localized MiniMessage summary displaying the active base log level, visual style, and currently enabled debug channels with clickable toggle controls

#### Scenario: Toggling a specific debug channel
- **WHEN** an authorized administrator executes `/croppy debug toggle growth` or `/croppy debug enable packet`
- **THEN** the system updates the active runtime channel set immediately so matching `DEBUG`/`TRACE` logs emit to the server console only, and sends localized confirmation feedback to the sender

#### Scenario: Enabling or disabling all debug channels
- **WHEN** an authorized administrator executes `/croppy debug all` or `/croppy debug off`
- **THEN** the system enables or clears all runtime debug channel overrides immediately and notifies the sender with a localized confirmation

#### Scenario: Rejecting unknown debug channel name
- **WHEN** an administrator passes an unrecognized channel name to `/croppy debug toggle <channel>`
- **THEN** the system rejects the command and sends a localized invalid-channel error message listing valid channel identifiers

### Requirement: Extensible Command Target Selectors
The system SHALL support extensible `@`-prefixed target selectors on selector-enabled command arguments, evaluating registered selector rules in order before falling back to single-target resolution, and exposing dynamic autocompletion for both selector tokens and single identifiers.

#### Scenario: Resolving an all-targets selector
- **WHEN** an administrator executes a selector-enabled command with `@all`
- **THEN** the system resolves all eligible targets for that command domain and executes the operation across the resolved collection

#### Scenario: Rejecting an unknown or empty selector
- **WHEN** an administrator executes a selector-enabled command with an unrecognized `@`-prefixed token or a valid selector matching zero targets
- **THEN** the system rejects execution with a descriptive localized error rather than falling back to single-key parsing

#### Scenario: Tab-completing selector tokens and individual targets
- **WHEN** an administrator requests tab completion on a selector-enabled argument
- **THEN** the system suggests matching `@`-prefixed selectors alongside valid individual identifiers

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
