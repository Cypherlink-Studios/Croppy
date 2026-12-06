## ADDED Requirements

### Requirement: Always-Visible 3x3 Crafting Recipe Browser
The system SHALL provide a 6-row Crafting Recipe browser (`croppy:crafting_menu`) opened from the Compendium Hub or `/croppy crafting [action] [query]` displaying all registered core and addon `CraftingRecipe` entries with dynamic category tabs, pagination, search filtering, custom `ItemFactory` result models, and a Back-to-Hub button.

#### Scenario: Browsing all registered crafting recipes
- **WHEN** a player opens `/croppy crafting`
- **THEN** `croppy:crafting_menu` displays all registered core and addon crafting recipes regardless of recipe book unlock state, showing each result item's custom model, quantity, and shaped/shapeless type

#### Scenario: Filtering crafting recipes by category and search query
- **WHEN** a player selects a crafting category tab or runs `/croppy crafting search pot`
- **THEN** the grid filters to matching recipes across display names, result keys, and ingredients

### Requirement: Visual 3x3 Crafting Detail Preview and Sub-Ingredient Drill-Down
The system SHALL provide a 5-row crafting detail menu (`croppy:crafting_detail_menu`) rendering the 3x3 crafting matrix for `SHAPED` recipes and sequential slots with a shapeless indicator for `SHAPELESS` recipes, resolving vanilla `#tag` ingredients to representative visual icons with readable labels, indicating inventory availability, and supporting recursive drill-down into craftable sub-ingredients with step-by-step Back navigation.

#### Scenario: Rendering a shaped 3x3 crafting recipe with vanilla tag ingredient
- **WHEN** a player inspects `croppy:wooden_can` (which uses `#minecraft:planks` and `minecraft:bucket`)
- **THEN** slots `1..9` display the exact shaped positions with a readable representative planks icon for `#minecraft:planks`, the result slot displays `croppy:wooden_can` with its custom `item_model`, and the type badge indicates Shaped crafting

#### Scenario: Rendering a shapeless crafting recipe
- **WHEN** a player inspects a `SHAPELESS` crafting recipe
- **THEN** its ingredients populate slots sequentially starting at slot `1` and the type indicator badge clearly labels the recipe as Shapeless

#### Scenario: Drilling down into a craftable sub-ingredient and navigating back
- **WHEN** a player inspecting `croppy:copper_can` clicks the `croppy:wooden_can` ingredient slot in the 3x3 grid and then clicks Back
- **THEN** the detail view transitions to `croppy:wooden_can`'s 3x3 recipe, and clicking Back returns to `croppy:copper_can`
