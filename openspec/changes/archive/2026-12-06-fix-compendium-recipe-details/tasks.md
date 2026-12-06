# Tasks

## 1. Pure-Core Thermal Extraction & Process YAML Compatibility

- [x] 1.1 Create immutable `ThermalRange` record in `croppy-api` (`dev.darkblade.croppy.api.process.ThermalRange`) with min/max bounds, inclusivity flags, intersection merge, and human-readable formatting (`>= 120°C`, `70°C - 85°C`, `<= 40°C`, `= 100°C`), and verify with `croppy-api` JUnit 5 tests (`.\gradlew.bat :croppy-api:test`).
- [x] 1.2 Implement `ThermalRangeExtractor` in `croppy-core` (`dev.darkblade.croppy.core.process.ThermalRangeExtractor`) inspecting `ExpressionNode` ASTs (`station.temperature` and `thermal.temp`) for single expressions and combined `ProcessDefinition` start + phase conditions, and verify lower-bound, upper-bound, bounded range, inverted operand, `AND` merge, and non-thermal cases pass in `ThermalRangeExtractorTest` (`.\gradlew.bat :croppy-core:test`).
- [x] 1.3 Update `YamlProcessLoader.parsePhase` in `croppy-core` to accept `prompt_message` as a fallback alias when `prompt` is absent, and verify both `prompt`, `prompt_message`, and precedence behavior in `YamlProcessLoaderTest` (`.\gradlew.bat :croppy-core:test`).

## 2. Localization Service & Resource Bundles

- [x] 2.1 Add `resolveStationDisplayName(...)`, `resolvePhaseDisplayName(...)`, and humanized fallback utilities (`humanizeKey`) to `PaperMessageService` (preserving MiniMessage styling and `<i18n:...>` resolution for `content.station.<val>.name`, `content.process.<proc>.phase.<id>.name`, and unregistered category fallbacks), and verify with `PaperMessageServiceTest` (`.\gradlew.bat :croppy-paper:test --tests "*PaperMessageServiceTest"`).
- [x] 2.2 Add all compendium and recipe-detail localization keys (temperature readouts, station proximity/usage, inventory readiness, step titles, `PhaseType` names, `FailurePolicy` names, byproduct/pause hints, filter toggle labels, category tab prompts, and recipe property labels/values) to both `croppy-paper/src/main/resources/locales/en-US.yml` and `es-ES.yml`, and verify locale structural validation passes (`.\gradlew.bat :croppy-paper:test --tests "*Locale*"`).

## 3. Recipe Detail Menu Presentation & Item Model Fidelity

- [x] 3.1 Update `RecipeDetailMenuController.renderStationCard` to build the station icon via `ItemFactory.createItemStack(...)` when `stationKey` is registered in `ItemRegistry` (preserving `item-model`, `customModelData`, and skull textures), display the localized station name, localize proximity/description lines, and display the extracted operating temperature requirement (from `ThermalRangeExtractor` with fallback to thermal recipe properties); verify in `RecipeDetailMenuControllerTest`.
- [x] 3.2 Update `RecipeDetailMenuController.renderPhaseCard` to accept the parent process key/definition, build `MANUAL_INTERACTION` required-item icons via `ItemFactory.createItemStack(...)` when present in `ItemRegistry`, resolve user-friendly localized phase titles (`content.process.*.phase.*.name` -> `phase.properties().get("name")` -> humanized `phase.id()`), resolve `<i18n:...>` in `promptMessage`, localize `PhaseType`, `FailurePolicy`, and `byproductItem` display names, and display per-phase thermal bounds from `ThermalRangeExtractor`; verify in `RecipeDetailMenuControllerTest`.
- [x] 3.3 Update `RecipeDetailMenuController.buildResultLore` and `renderIngredientCard` to localize hardcoded inventory labels and format `recipe.properties()` with localized labels/values (falling back to humanized Title Case instead of raw snake_case keys); verify in `RecipeDetailMenuControllerTest` (`.\gradlew.bat :croppy-paper:test --tests "*RecipeDetailMenuControllerTest"`).

## 4. Hybrid Dynamic Category Bar & Compendium Polish

- [x] 4.1 Update `CompendiumMenuController` to compute hybrid available categories (explicit `RecipeCategoryRegistry` entries plus auto-discovered fallback `RecipeCategory` tabs synthesized from `RecipeRegistry` using the first matching recipe's result item as icon), render dynamic `'C'` category tabs with `ItemFactory` model fidelity and `CATEGORY_TAB_KEY` PDC metadata, implement `nextCategoryPage` / `prevCategoryPage`, preserve `categoryPage` in `CompendiumSession.withCategory`, retain legacy `A/B/S/K/V/P` highlighting fallback when `'C'` slots are absent, and include extracted thermal bounds, localized station names, and `ItemFactory` model fidelity on `renderHintedCard` when `!hideResultItem()`; verify in `CompendiumMenuControllerTest`.
- [x] 4.2 Update `croppy-paper/src/main/resources/menus/recipes_menu.yml` row 0 to `"[ C C C C C C C ]"` with `catprev`/`catnext` navigation buttons, wire `CATEGORY_TAB_KEY` clicks in `PaperMenuListener.handleSpecialMenuClick`, and add `catnext` / `catprev` plus auto-discovered category suggestions/resolution in `CroppyCommands`; verify in `CompendiumMenuControllerTest` and `PaperMenuIntegrationTest` (`.\gradlew.bat :croppy-paper:test --tests "*Menu*"`).

## 5. End-to-End Verification

- [x] 5.1 Run full Gradle test suite (`.\gradlew.bat test`) and OpenSpec validation (`openspec validate --all`) to confirm zero test failures, zero module boundary violations, and valid OpenSpec delta specs.
