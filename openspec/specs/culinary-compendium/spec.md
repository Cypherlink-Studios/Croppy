# culinary-compendium Specification

## Purpose

Governs the player-facing cookbook interface, dynamic pagination, category filtering, search, and state-aware visual representations of culinary recipes.

## Requirements

### Requirement: Menu Engine Recipe Catalog Integration
The system SHALL render the culinary compendium via `menu-system` YAML configuration mapping dynamic recipe display slots (`R`), pagination navigation, dynamic category tab slots (`C`) populated from registered and auto-discovered recipe categories, horizontal category pagination controls (`[` and `]`), and active tab highlights to inventory GUI components.

#### Scenario: Open compendium menu
- **WHEN** a player executes the recipe book command or clicks a station compendium button
- **THEN** the configured `recipes_menu.yml` opens displaying the first page of accessible recipes and dynamically populated category tabs in the header bar

#### Scenario: Pagination navigation
- **WHEN** a player clicks the next page action button
- **THEN** the inventory view updates to display the subsequent page of recipe entries

#### Scenario: Category filtering
- **WHEN** a player clicks any category filter tab (built-in, explicitly registered by an addon, or auto-discovered from loaded recipes)
- **THEN** the recipe entries are filtered to match the selected category and the recipe page resets to 1 while preserving the active category page

#### Scenario: Active category visual indicator
- **WHEN** a player filters the compendium by a specific category
- **THEN** the active category tab icon renders with an enchantment glint and a localized active indicator lore line

#### Scenario: Category horizontal pagination
- **WHEN** available recipe categories exceed the number of category tab slots (`C`) in the menu header
- **THEN** category navigation controls (`catprev` / `catnext`) allow switching between category tab pages without losing active search or ready-to-cook filters

#### Scenario: Custom item model on category tab icon
- **WHEN** a recipe category's icon key references a registered custom item definition with an `item_model` or `custom_model_data`
- **THEN** the rendered category tab item stack preserves that item definition's visual model metadata

### Requirement: State-Aware Recipe Presentation
The system SHALL dynamically render recipe item representations according to the player's knowledge state (`DISCOVERED`, `HINTED`, or `UNKNOWN`), resolving localized item names, localized workstation names, registered or fallback recipe category display names, hint descriptions, extracted operating thermal boundaries, and total cooking durations as parsed Adventure components without exposing literal MiniMessage tags, and preserving custom item model metadata on displayed item stacks.

#### Scenario: Render discovered recipe
- **WHEN** rendering a recipe the player has discovered whose bound process defines operating temperature conditions
- **THEN** the item icon preserves the result item's custom model metadata and displays localized display names for ingredients, localized station name, extracted operating thermal range, duration in seconds, and cooking steps prompt

#### Scenario: Render discovered recipe category with MiniMessage styling
- **WHEN** rendering a `DISCOVERED` recipe card whose category is registered with MiniMessage formatting tags (such as `<aqua>Soups & Stews</aqua>`)
- **THEN** the category lore line renders the parsed styled text without literal MiniMessage tags in the plain text output

#### Scenario: Render hinted recipe
- **WHEN** rendering a recipe in the `HINTED` state
- **THEN** the item icon displays the recipe's configured hint presentation displaying partial clues and mysterious lore

#### Scenario: Render hinted recipe with revealed item model
- **WHEN** rendering a recipe in the `HINTED` state with `hideResultItem` set to `false` and a result item registered with a custom `item_model`
- **THEN** the hinted card renders using the result item definition's visual model metadata alongside partial clues and mysterious lore

#### Scenario: Render hinted recipe category and hint description with MiniMessage styling
- **WHEN** rendering a `HINTED` recipe card or delivering culinary hint feedback containing MiniMessage tags in the category display name or hint description
- **THEN** both the category name and hint description render as parsed styled text without literal MiniMessage tags

#### Scenario: Render unknown recipe
- **WHEN** rendering an unknown recipe on a server with `compendium.show-unknown-recipes` enabled
- **THEN** a placeholder question-mark icon displays with hidden details indicating an undiscovered preparation

#### Scenario: Render unknown recipe category with MiniMessage styling
- **WHEN** rendering an `UNKNOWN` recipe card whose category is registered with MiniMessage formatting tags
- **THEN** the category lore line resolves the registered category display name and renders it as parsed styled text without literal MiniMessage tags

#### Scenario: Fallback for unregistered recipe category key
- **WHEN** rendering a recipe card whose category key is not present in the category registry and has no locale override
- **THEN** the category lore line safely falls back to a humanized display label derived from the category key's value segment without failing

#### Scenario: Render unknown recipe with visibility disabled
- **WHEN** rendering the compendium on a server with `compendium.show-unknown-recipes` disabled
- **THEN** undiscovered recipes are omitted entirely from the compendium pages

### Requirement: Inventory Resource Availability Indicator
The system SHALL indicate in the compendium recipe lore whether the viewing player currently possesses the required input items and is standing within proximity of a compatible station.

#### Scenario: Ingredients present in player inventory
- **WHEN** a player views a discovered recipe and has all required ingredients in their inventory
- **THEN** the lore displays the inputs highlighted in green with satisfied checkmarks

#### Scenario: Ingredients missing from player inventory
- **WHEN** a player views a discovered recipe and lacks one or more required ingredients
- **THEN** the missing inputs are highlighted in red indicating missing components

#### Scenario: Compatible station nearby
- **WHEN** a player views a recipe and is standing within 5 blocks of a compatible workstation
- **THEN** the lore displays the station requirement highlighted in green with a nearby indicator

#### Scenario: Compatible station not nearby
- **WHEN** a player views a recipe and is not within 5 blocks of a compatible workstation
- **THEN** the lore displays the station requirement indicating no nearby apparatus was detected

### Requirement: Recipe Detail Inspection Interface
The system SHALL open an interactive recipe detail inspection menu when a player clicks an unlocked recipe card in the compendium grid, rendering localized result yields, categories, properties, workstation proximity and operating temperatures, custom item models for stations and manual-interaction tools, and localized user-friendly cooking phase details.

#### Scenario: Open recipe inspection detail view
- **WHEN** a player clicks a discovered recipe item in the compendium grid
- **THEN** the system opens the recipe detail inspection menu displaying the result card, station card, ingredient cards, and sequential timeline of process phases

#### Scenario: Render station card with thermal requirement and item model
- **WHEN** rendering the station card (`S`) for a recipe whose station exists in `ItemRegistry` with an `item_model` and whose bound process specifies temperature conditions (such as `station.temperature >= 120` or `station.temperature >= 70 && station.temperature <= 85`)
- **THEN** the station card uses the station item's custom `item_model`, displays the localized station name, indicates proximity status in the player's locale, and displays the required operating temperature range (e.g., `>= 120°C` or `70°C - 85°C`)

#### Scenario: Render manual interaction phase with required item model and prompt
- **WHEN** rendering a `MANUAL_INTERACTION` phase card whose `requiredItem` is registered in `ItemRegistry` with an `item_model` (such as `croppy_cuisine:kitchen_knife`) and defines a prompt message
- **THEN** the phase card item stack preserves the required item's `item_model` and `custom_model_data`, displays the localized required tool name, and renders the resolved prompt message

#### Scenario: Render user-friendly phase title, type, failure policy, and byproduct
- **WHEN** rendering a phase card for a process phase defining a human-readable `name` (or locale override), a `PhaseType`, a `FailurePolicy`, and a `byproductItem`
- **THEN** the card title uses the localized or configured phase display name (or humanized Title Case fallback) instead of raw `phase.id()`, phase type and failure policy render as localized human-friendly labels instead of raw enum constants, and the byproduct renders using its resolved item display name instead of its raw key value

#### Scenario: Render phase thermal condition readout
- **WHEN** rendering a phase card whose condition expression constrains station temperature
- **THEN** the phase lore displays the formatted thermal requirement for that step without relying on raw expression text in `phase.properties()`

#### Scenario: Render detail result card category and yields
- **WHEN** rendering the result card in the recipe detail inspection menu for a recipe with a registered MiniMessage-styled category
- **THEN** the result card lore renders the localized yield and category lines with parsed category formatting and no literal MiniMessage tags

#### Scenario: Render recipe properties with user-friendly labels
- **WHEN** rendering the result card in the recipe detail inspection menu for a recipe declaring optional properties
- **THEN** the result card lore formats recipe properties using localized property labels (or humanized Title Case fallback) rather than raw snake_case keys

#### Scenario: Back navigation from detail view
- **WHEN** a player clicks the back button in the recipe detail inspection menu
- **THEN** the system reopens the compendium at the player's previous category, category page, and recipe page index

#### Scenario: Click unknown recipe card
- **WHEN** a player clicks an unknown or hinted recipe card in the compendium grid
- **THEN** the interaction is cancelled without opening the detail view

### Requirement: Compendium Query and Inventory Filtering
The system SHALL support searching recipes by text query matching dish names, result items, and ingredients, as well as filtering to display only recipes ready for immediate crafting based on player inventory contents.

#### Scenario: Search recipes by query
- **WHEN** a player executes `/croppy recipes search <query>`
- **THEN** the compendium displays all discovered recipes matching the search term across name, result item, or ingredients

#### Scenario: Filter recipes ready to cook
- **WHEN** a player toggles the ready-to-cook filter
- **THEN** the compendium displays only discovered recipes for which the player possesses all required ingredient quantities

### Requirement: Recipe Category Registry Port
The system SHALL provide a decoupled `RecipeCategoryRegistry` port in `croppy-api` implemented by `DefaultRecipeCategoryRegistry` in `croppy-core`, enabling explicit programmatic or addon registration of custom recipe categories with custom icons and localized display names, and supporting hybrid auto-discovery fallback in the compendium for unregistered categories referenced by loaded recipes.

#### Scenario: Lookup registered recipe category
- **WHEN** querying the category registry with a registered category key
- **THEN** the system returns the corresponding `RecipeCategory` instance with its icon key and display name

#### Scenario: Register custom addon category
- **WHEN** an addon registers a custom recipe category via `AddonContext`
- **THEN** the category is added to `RecipeCategoryRegistry`, appears dynamically in the compendium category bar, and is available for filtering and command completion

#### Scenario: Auto-discover unregistered recipe category referenced by recipes
- **WHEN** one or more loaded recipes reference a `categoryKey` (such as `croppy_cuisine:butchery` or `croppy:fried`) that was not explicitly registered in `RecipeCategoryRegistry`
- **THEN** the compendium synthesizes a fallback category tab for that key using the first matching recipe's result item as its icon and resolving its localized display name from `content.category.<value>.name` (or humanized fallback), while any explicit `RecipeCategoryRegistry` entry for the same key takes precedence

### Requirement: Unified Compendium Hub Navigation
The system SHALL provide a 3-row Compendium Hub menu (`croppy:compendium_hub_menu`) opened via `/croppy compendium` presenting three primary navigation cards (Culinary Recipes, 3x3 Crafting, and Guides & Tutorials) with live localized counts, while keeping `/croppy recipes` as a direct shortcut to Culinary Recipes and adding a Back-to-Hub button to each section menu.

#### Scenario: Opening the Compendium Hub
- **WHEN** a player executes `/croppy compendium`
- **THEN** `croppy:compendium_hub_menu` opens displaying the Culinary Recipes card (with discovered/total count), 3x3 Crafting card (with registered crafting recipe count), and Guides & Tutorials card (with registered guide count)

#### Scenario: Navigating from Hub to any section and back
- **WHEN** a player clicks the Culinary Recipes, 3x3 Crafting, or Guides card in the Hub and later clicks the Back-to-Hub button inside that section
- **THEN** the player transitions into the target section menu and returns cleanly to `croppy:compendium_hub_menu`

#### Scenario: Preserving direct /croppy recipes shortcut
- **WHEN** a player executes `/croppy recipes` without arguments
- **THEN** `croppy:recipes_menu` opens directly as before

### Requirement: Cross-Linking from Recipe Details to 3x3 Crafting Preview
The system SHALL link craftable workstation cards (`S`) and craftable ingredient cards (`I`) inside `croppy:recipe_detail_menu` to their corresponding 3x3 crafting recipe preview (`croppy:crafting_detail_menu`), preserving a per-player return target so clicking Back returns directly to the inspected culinary recipe detail view.

#### Scenario: Opening station 3x3 crafting recipe from recipe detail view
- **WHEN** a player viewing a recipe cooked in `croppy:cooking_pot` clicks the Station card (`S`) in `croppy:recipe_detail_menu` and `CraftingRecipeRegistry` contains a recipe producing `croppy:cooking_pot`
- **THEN** `croppy:crafting_detail_menu` opens showing the 3x3 crafting pattern for `croppy:cooking_pot`, and clicking Back returns to the original `croppy:recipe_detail_menu`

#### Scenario: Displaying click prompt only for craftable cards
- **WHEN** rendering a station or ingredient card in `croppy:recipe_detail_menu`
- **THEN** a localized click-to-view-crafting hint appears only when a matching recipe exists in `CraftingRecipeRegistry`
