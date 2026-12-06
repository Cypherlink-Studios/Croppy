# Design: Fix Culinary Compendium & Recipe Detail Presentation

## Context

See [proposal.md](proposal.md) for the problem statement and motivation.

Currently:
- `croppy:recipes_menu` (`recipes_menu.yml`) and `CompendiumMenuController` hardcode 6 static category symbols (`A`, `B`, `S`, `K`, `V`, `P`) even though `CompendiumSession` already tracks `categoryPage` and `ItemCatalogController` (`items_menu.yml`) already uses dynamic `'C'` slots + `'['`/`']'` pagination + PDC `CATEGORY_TAB_KEY`.
- Addons in `Croppy-addons` (`croppy-cuisine`, `croppy-coffee`, `croppy-brewery`) and even core (`croppy:fried` in `fried_egg.yml`) assign recipes to custom `categoryKey`s and localize `content.category.<value>.name`, but do not register explicit `RecipeCategory` instances in `RecipeCategoryRegistry`.
- `RecipeDetailMenuController` creates raw `new ItemStack(material)` for stations (`'S'`) and `MANUAL_INTERACTION` phases (`'1'`–`'7'`) instead of calling `ItemFactory.createItemStack(...)`, stripping `item_model` and `custom_model_data`.
- `YamlProcessLoader` compiles `start_conditions` and `phase.condition` into `ExpressionNode` ASTs without storing condition strings in `phase.properties()`, causing `RecipeDetailMenuController` to omit all thermal requirements; it also reads `prompt` but ignores `prompt_message`.
- `RecipeDetailMenuController` and `CompendiumMenuController` emit raw `phase.id()`, raw `PhaseType`/`FailurePolicy` enums, raw `byproductItem.value()`, raw `recipe.properties()` keys, unlocalized station names, and hardcoded English UI strings.

Strict hexagonal boundaries (`AGENTS.md`):
- `croppy-api`: pure Java 21 records and ports with zero external dependencies.
- `croppy-core`: pure Java 21 domain logic (AST inspection, YAML parsing, registries) with zero Bukkit/Kyori imports.
- `croppy-paper`: Bukkit `ItemStack`/PDC rendering, Adventure MiniMessage & i18n lookup, Cloud 2 commands, and inventory click handling.

## Goals / Non-Goals

**Goals:**
- Extract operating temperature constraints deterministically from compiled process/phase condition ASTs in `croppy-core` and render them cleanly in both `RecipeDetailMenuController` and `CompendiumMenuController`.
- Preserve full `ItemDefinition` visual metadata (`item_model`, `custom_model_data`, skull textures) on station icons, manual-interaction phase icons, category tab icons, and revealed hinted recipe cards.
- Implement dynamic category tabs with horizontal pagination in `CompendiumMenuController` + `recipes_menu.yml` using a **hybrid** category source (explicit `RecipeCategoryRegistry` entries + safe auto-discovery fallback from `RecipeRegistry`).
- Replace all leaked internal IDs, raw enum names, and hardcoded English strings in compendium/detail menus with localized, user-friendly Adventure components.

**Non-Goals:**
- Introducing vanilla `CraftingRecipeRegistry` 3x3 recipe browsing in the compendium (deferred to Phase 2).
- Introducing the extensible tutorial/guide book system or declarative bitmap glyph engine (deferred to Phase 2).
- Changing `ProcessEngine` runtime execution or station thermal physics.
- Breaking existing custom `recipes_menu.yml` files or addon Java/YAML contracts.

## Decisions

### 1. Pure-Core Thermal Bounds Extraction (`ThermalRange` + `ThermalRangeExtractor`)
* **Decision**: Add an immutable `ThermalRange` record in `croppy-api` (`dev.darkblade.croppy.api.process.ThermalRange(Double minTemp, boolean minInclusive, Double maxTemp, boolean maxInclusive)` with factory/merge/formatting helpers) and a pure-core `ThermalRangeExtractor` utility in `croppy-core` (`dev.darkblade.croppy.core.process.ThermalRangeExtractor`) that walks `ExpressionNode` trees (`LogicalNode`, `ComparisonNode`, `VariableNode`, `LiteralNode`, `UnaryNode`).
* **Traversal rules**:
  - Recognize temperature variable names: `station.temperature` and `thermal.temp` (case-insensitive).
  - Support both `<var> <op> <number>` and inverted `<number> <op> <var>` comparisons (`>=`, `>`, `<=`, `<`, `==`).
  - Recursively combine `LogicalNode` with `AND` by taking the tighter intersection (`max` of lower bounds, `min` of upper bounds). For `OR` or negated `NOT` branches where no single convex range is guaranteed, conservatively skip or avoid fabricating bounds.
  - Provide `extract(Expression)` for a single phase/start condition and `extractProcessRange(ProcessDefinition)` combining `startConditions()` and all `phases().condition()`.
  - If `extractProcessRange(process)` is empty, `RecipeDetailMenuController` / `CompendiumMenuController` may optionally inspect known thermal `recipe.properties()` keys (`simmer_temperature`, `target_temperature`, `extraction_temperature`, `steaming_temperature`, `drying_temperature`, `germination_temp`) as an informational target temperature fallback.
* **Rationale**: Directly reflects the authoritative runtime gate evaluated by `ProcessEngine` without requiring any YAML schema migration across `Croppy` or `Croppy-addons`.
* **Alternatives Considered**:
  - *Storing raw condition string in `phase.properties()`*: Exposes ugly expression syntax (`station.temperature >= 70 && station.temperature <= 85`) to players and breaks localization.
  - *Requiring explicit `min_temp` / `max_temp` YAML fields*: Would require editing 30+ process files across core and addons and duplicate the actual `condition` expression.

### 2. Visual Fidelity Helper via `ItemFactory`
* **Decision**: Standardize icon creation across `RecipeDetailMenuController` (`renderStationCard`, `renderPhaseCard`) and `CompendiumMenuController` (`renderHintedCard`, `renderCategoryTab`) through a shared helper pattern:
  1. Look up `Key` in `itemFactory.getItemRegistry().get(key)`.
  2. If present, build `ItemStack` via `itemFactory.createItemStack(defOpt.get(), amount)` (which applies `itemModel`, `customModelData`, skull profile, and base material).
  3. Otherwise fall back to `new ItemStack(resolveMaterial(key), amount)` (with context-appropriate default material like `CRAFTING_TABLE` for stations or `BOOK` for categories).
  4. Apply GUI-specific `displayName`, `lore`, and PDC tags onto the resulting `ItemMeta` without clearing `itemModel` or `customModelData`.
* **Rationale**: Guarantees 1.21.4+ `item-model` and `custom-model-data` assets always render identically to in-world items everywhere in the compendium.
* **Alternatives Considered**:
  - *Copying only `itemModel` manually onto `new ItemStack(mat)`*: Duplicates `ItemFactory.applyToMeta` logic and misses `customModelData` and custom player skull textures.

### 3. Hybrid Dynamic Category Discovery & Paginated Category Bar
* **Decision**:
  - Update bundled `recipes_menu.yml` row 0 to `"[ C C C C C C C ]"` with `[` (`croppy recipes catprev`), `]` (`croppy recipes catnext`), and `C` dynamic category tab slots—matching `items_menu.yml`.
  - Add `CATEGORY_TAB_KEY = new NamespacedKey("croppy", "recipe_category_tab")` to `CompendiumMenuController`, and handle clicks on `CATEGORY_TAB_KEY` in `PaperMenuListener.handleSpecialMenuClick` (calling `compendiumController.setCategory(player, Key.parse(catKeyStr))`).
  - Add `nextCategoryPage(Player)` and `prevCategoryPage(Player)` to `CompendiumMenuController` and wire `catnext` / `catprev` in `CroppyCommands.openRecipes` (and update `CompendiumSession.withCategory` to preserve `categoryPage` so clicking a tab on page 2 doesn't snap the header back to page 1!).
  - **Hybrid Category Resolution** (`CompendiumMenuController.resolveAvailableCategories()`):
    1. Start with all categories explicitly registered in `RecipeCategoryRegistry` (if present).
    2. Scan `recipeRegistry.values()` for any `recipe.categoryKey()` not already present in the map.
    3. For each unregistered `categoryKey`, synthesize a fallback `RecipeCategory(categoryKey, humanizeKey(categoryKey.value()), firstMatchingRecipe.resultItemKey())`.
    4. Sort deterministically: `croppy:all` first, then core `croppy:*` built-ins in canonical order, then remaining categories sorted by namespace and key value.
    5. Optionally hide empty built-in categories? No—keep all explicitly registered categories visible (consistent with `ItemCatalogController`) plus any non-empty auto-discovered categories from loaded recipes.
  - **Backward Compatibility for Custom Layouts**: If a server's existing `recipes_menu.yml` on disk still uses legacy `A/B/S/K/V/P` symbols and has no `'C'` slots, keep `highlightActiveCategory` as a legacy fallback when `categorySlotIndexes.isEmpty()` so existing customized menus do not break.
  - Also update `CroppyCommands.suggestCompendiumActions` and category argument resolution to include auto-discovered recipe categories from `recipeRegistry` alongside `recipeCategoryRegistry`.
* **Rationale**: Immediately surfaces every addon category (`croppy_cuisine:*`, `croppy_coffee:*`, `croppy:brewing`, `croppy:fried`) without requiring immediate code changes in `Croppy-addons`, while still giving addons full control over icons and display names whenever they explicitly register a `RecipeCategory`.
* **Alternatives Considered**:
  - *Strict explicit-only registration*: Would leave all current `Croppy-addons` categories hidden until every addon is updated and re-released.
  - *Removing `RecipeCategoryRegistry`*: Breaks existing API contract and loses explicit icon/display name metadata.

### 4. User-Friendly Display Name & i18n Resolution Pipeline
* **Decision**:
  - **Stations**: Add `PaperMessageService.resolveStationDisplayName(Audience, Key, StationRegistry)` (and overload taking `StationDefinition`), checking `content.station.<val>.name` (plus legacy fallback) via `I18nReferenceResolver`, falling back to `StationDefinition.displayName()`, and finally humanized Title Case of `stationKey.value()`. Use this in both `CompendiumMenuController` and `RecipeDetailMenuController`.
  - **Process Phases**:
    1. In `YamlProcessLoader.parsePhase`, accept `prompt_message` as fallback when `prompt` is absent (`String prompt = getString(map, "prompt"); if (prompt == null) prompt = getString(map, "prompt_message");`).
    2. In `RecipeDetailMenuController.renderPhaseCard`, accept the parent `ProcessDefinition` (or process `Key`) alongside `PhaseDefinition`.
    3. Add `PaperMessageService.resolvePhaseDisplayName(Audience, Key processKey, PhaseDefinition phase)`:
       - Check implicit i18n override `content.process.<process_val>.phase.<phase_id>.name` in `processKey.namespace()`.
       - Otherwise resolve `phase.properties().get("name")` via `resolveInline(...)` (supporting `<i18n:...>` tags and MiniMessage).
       - Otherwise humanize `phase.id()` (replace `_`/`-` with spaces and Title Case).
    4. Resolve `phase.promptMessage()` via `messageService.resolveInline(player, processKey.namespace(), phase.promptMessage())` before MiniMessage deserialization.
  - **Enums & Byproducts**:
    - Map `PhaseType` to locale keys `compendium.detail.phase-type.timed`, `compendium.detail.phase-type.manual-interaction`, `compendium.detail.phase-type.environmental`.
    - Map `FailurePolicy` to locale keys `compendium.detail.failure-policy.cancel`, `compendium.detail.failure-policy.spoil`, `compendium.detail.failure-policy.byproduct`.
    - Render `phase.byproductItem()` using `resolveItemDisplayName(player, phase.byproductItem())` instead of `phase.byproductItem().value()`.
  - **Recipe Properties**:
    - In `buildResultLore`, format each entry in `recipe.properties()` by looking up optional label `compendium.property.<key>` (falling back to humanized Title Case of `<key>`), and optional value translation `compendium.property-value.<key>.<val>` (e.g., `difficulty.easy` -> `Easy` / `Fácil`). For numeric temperature properties (`*_temperature` / `*_temp`), append `°C` cleanly if no unit is present.
  - **Category Fallback & Menu Chrome**:
    - Humanize unregistered category keys without locale overrides (`street_food` -> `Street Food`) when no override exists, while preserving existing exact behavior where expected by specs/tests.
    - Move all remaining hardcoded English strings in `RecipeDetailMenuController` and `CompendiumMenuController` into `locales/en-US.yml` and `locales/es-ES.yml` under `compendium.gui.*` and `compendium.detail.*`.
* **Rationale**: Eliminates all raw internal identifiers from player-facing GUIs and brings `RecipeDetailMenuController` into full parity with `localization-system`.

## Risks / Trade-offs

- **[Risk] Existing servers with older `menus/recipes_menu.yml` on disk won't automatically get `[ C C C C C C C ]` slots** → *Mitigation*: Retain legacy `A/B/S/K/V/P` highlight fallback when `'C'` slots are absent, and document updating `recipes_menu.yml` in release notes.
- **[Risk] Existing unit tests in `RecipeDetailMenuControllerTest` and `CompendiumMenuControllerTest` assert legacy fallback strings (e.g., `Category: street_food` or 6 static tabs)** → *Mitigation*: Review and update affected assertions deliberately in the test suite alongside new unit tests covering thermal extraction, `item-model`, dynamic/hybrid categories, and localized phase rendering.
- **[Risk] Complex non-linear or disjunctive (`||`) expressions in custom addon processes cannot always be represented as a single `[min, max]` interval** → *Mitigation*: `ThermalRangeExtractor` handles conjunctions (`&&`) accurately and gracefully returns `Optional.empty()` for ambiguous disjunctive expressions rather than displaying misleading bounds.

## Migration Plan

1. All API/core additions (`ThermalRange`, `ThermalRangeExtractor`, `prompt_message` alias) are strictly backward-compatible.
2. Bundled `recipes_menu.yml`, `en-US.yml`, and `es-ES.yml` are updated; existing `CompendiumMenuController` gracefully supports both new `[ C C C C C C C ]` and legacy `A/B/S/K/V/P` layouts.
3. Verify with `.\gradlew.bat test` and `openspec validate --all`.
