# Proposal

## Why

The culinary compendium (`croppy:recipes_menu`) and recipe detail inspection menu (`croppy:recipe_detail_menu`) currently obscure critical preparation details and break addon extensibility: recipes omit required station temperatures, manual-interaction steps and station icons discard custom `item-model` metadata, custom/addon recipe categories never appear in the compendium category bar, and player-facing labels leak raw internal IDs and enum names instead of localized, user-friendly display names. Fixing these presentation and registry gaps now ensures core and addon recipes (such as `croppy-cuisine`, `croppy-coffee`, and `croppy-brewery`) are clear, visually recognizable, and fully browsable before expanding the compendium with crafting and visual guide sections in a subsequent phase.

## What Changes

- **Thermal Requirement Extraction & Display**:
  - Introduce a pure-core thermal range extractor that inspects `ProcessDefinition.startConditions()` and `PhaseDefinition.condition()` AST nodes (e.g., `station.temperature >= 120`, `station.temperature >= 70 && station.temperature <= 85`), with optional fallback to thermal recipe properties when no expression bounds are present.
  - Display extracted temperature requirements in `RecipeDetailMenuController` on both the station card (`'S'`) and individual phase cards (`'1'`–`'7'`), as well as in the discovered recipe summary lore of `CompendiumMenuController`.
- **Full `ItemDefinition` Visual Fidelity (`item-model` / `custom_model_data`)**:
  - Construct `ItemStack` icons via `ItemFactory.createItemStack(...)` whenever an item key exists in `ItemRegistry` across `RecipeDetailMenuController.renderPhaseCard` (for `MANUAL_INTERACTION` `requiredItem`), `RecipeDetailMenuController.renderStationCard` (for `stationKey`), and `CompendiumMenuController.renderHintedCard` (when `hideResultItem` is `false`), preserving `item-model`, `customModelData`, and skull textures.
- **Hybrid Dynamic Category Bar & Pagination in Compendium**:
  - Replace the hardcoded 6-category header (`A B S K V P`) in `recipes_menu.yml` and `CompendiumMenuController` with dynamic category slots (`[ C C C C C C C ]`), horizontal category pagination (`catprev` / `catnext`), and PDC-backed category tab clicks (`CATEGORY_TAB_KEY`) mirroring `ItemCatalogController`.
  - Support a hybrid category registration model: explicit `RecipeCategoryRegistry` entries (programmatic or declarative) take precedence, while any unregistered `categoryKey` referenced by loaded recipes in `RecipeRegistry` is safely auto-synthesized into the category bar using the first matching recipe's result item as icon and resolving its localized name via `content.category.<value>.name`.
- **User-Friendly Display Names, Process Prompt Compatibility & Full i18n**:
  - Resolve phase titles via i18n override (`content.process.<process>.phase.<id>.name` / `content.phase.<id>.name`), falling back to `phase.properties().get("name")` and finally humanized Title Case instead of raw `phase.id()`.
  - Support `prompt_message` as a YAML alias for `prompt` in `YamlProcessLoader` and resolve `<i18n:...>` tags inside phase prompt messages.
  - Localize `PhaseType` (`TIMED`, `MANUAL_INTERACTION`, `ENVIRONMENTAL`), `FailurePolicy` (`CANCEL`, `SPOIL`, `BYPRODUCT`), `byproductItem` (via `resolveItemDisplayName`), recipe properties (`compendium.property.<key>` with Title Case fallback), station display names (`PaperMessageService.resolveStationDisplayName` consulting `content.station.<value>.name`), and all remaining hardcoded English strings in `RecipeDetailMenuController` and `CompendiumMenuController` across `en-US.yml` and `es-ES.yml`.

## Capabilities

### New Capabilities
- None (all changes refine existing capabilities without introducing a separate new capability boundary; Phase 2 will introduce crafting/guide browsing and the declarative glyph engine as dedicated capabilities).

### Modified Capabilities
- `culinary-compendium`: Enforce dynamic registry-driven category tabs with horizontal pagination and hybrid auto-discovery fallback for unregistered recipe categories, thermal requirement readouts on compendium and detail cards, `ItemDefinition` visual fidelity (`item-model`) on station/phase/hinted icons, and user-friendly localized rendering of phase names, types, failure policies, byproducts, stations, and recipe properties.
- `sequential-processes`: Accept `prompt_message` as an alias for `prompt` in `YamlProcessLoader` and provide pure-core extraction of operating thermal bounds from compiled process/phase condition expressions.
- `localization-system`: Add station and process-phase content display name resolution (`content.station.<val>.name`, phase display names, and localized enum/UI labels for compendium and recipe detail views).

## Impact

- **Affected modules**:
  - `croppy-api`: Additive pure-Java thermal range value record (if shared across module boundaries) and optional `RecipeCategory` ordering/priority helper (strictly backward-compatible).
  - `croppy-core`: `YamlProcessLoader` (`prompt_message` alias), new pure-core `ThermalRangeExtractor` over `ExpressionNode` ASTs, and unit tests.
  - `croppy-paper`: `CompendiumMenuController`, `RecipeDetailMenuController`, `PaperMenuListener`, `CroppyCommands`, `PaperMessageService`, `recipes_menu.yml`, `recipe_detail_menu.yml`, `locales/en-US.yml`, `locales/es-ES.yml`, and unit tests.
- **Backward compatibility**: Fully additive and backward-compatible with existing addon YAML recipes/processes (`Croppy-addons`) and existing custom `recipes_menu.yml` layouts (legacy static symbols can gracefully coexist or migrate cleanly).
- **Out of scope (deferred to Phase 2)**: Vanilla `CraftingRecipeRegistry` 3x3 browser, extensible tutorial/guide books, and declarative bitmap glyph font engine.
