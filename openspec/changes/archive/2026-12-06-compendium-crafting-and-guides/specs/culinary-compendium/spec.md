## ADDED Requirements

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
