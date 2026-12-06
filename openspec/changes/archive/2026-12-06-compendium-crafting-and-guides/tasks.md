# Tasks: Compendium Hub, 3x3 Crafting Browser, and Extensible Hybrid Guides

## 1. Guide Domain Contracts & Core Engine (`croppy-api`, `croppy-core`)
- [x] 1.1 Create `GuideDefinition` record (`Key key`, `Key category`, `String title`, `String subtitle`, `String author`, `Key icon`, `int order`, `List<String> pages`) and `GuideRegistry` (`extends Registry<GuideDefinition>, Service`) in `croppy-api`, plus backwards-compatible `AddonContext.getGuideRegistry()` and `GuideDefinitionTest`.
- [x] 1.2 Implement `DefaultGuideRegistry` (sorted by `order` ascending, then `Key`) and `YamlGuideLoader` (single-guide and multi-guide `guides:` YAML support with `<i18n:...>` preservation and fail-fast validation) in `croppy-core`.
- [x] 1.3 Add `AddonResourceCategory.GUIDES` (`"guides"`, default `false`), register `DefaultGuideRegistry` in `CroppyCore`, and add unit tests (`DefaultGuideRegistryTest`, `YamlGuideLoaderTest`, update `AddonExtractionPolicyTest`).

## 2. Core & Addon Guide Lifecycle (`croppy-paper`)
- [x] 2.1 Add `addons.extraction.guides: false` to `config.yml`, wire core `guides/*.yml` & `glyphs/guides.yml` extraction/loading and addon-preserving core reload in `CroppyPlugin`.
- [x] 2.2 Wire addon `guides/*.yml` discovery (directory + JAR with disk-override precedence), tracked `AddonContext.getGuideRegistry()` proxy, `AddonOwnedRegistry.GUIDE`, and Phase 4 cleanup in `PaperAddonManager`, `PaperAddonContext`, and `AddonDecommissioner`.

## 3. Compendium Hub & 3x3 Crafting Browser (`croppy-paper`)
- [x] 3.1 Author declarative menu YAML files `menus/compendium_hub_menu.yml`, `menus/crafting_menu.yml`, `menus/crafting_detail_menu.yml`, `menus/guide_menu.yml`, and add the Back-to-Hub button (`H`) to `menus/recipes_menu.yml` (registering extraction in `CroppyPlugin.setupMenuDefinitions()`).
- [x] 3.2 Implement `CompendiumHubController` rendering live localized summary counts on the 3 Hub cards (Culinary Recipes, 3x3 Crafting, Guides & Tutorials) with custom `ItemFactory` icons.
- [x] 3.3 Implement `CraftingMenuController` (always-visible `CraftingRecipeRegistry` browser with dynamic category tabs, pagination, search, custom models) and `CraftingDetailMenuController` (3x3 Shaped/Shapeless grid, vanilla `#tag` visual resolution, inventory availability checks, sub-ingredient drill-down, and per-player Back return stack).
- [x] 3.4 Add cross-linking in `RecipeDetailMenuController` (Station card `S` and Ingredient cards `I` link to `CraftingDetailMenuController` when craftable) and route all new menu clicks in `PaperMenuListener`.

## 4. Hybrid Guide Index, Written Book Renderer & Commands (`croppy-paper`)
- [x] 4.1 Implement `GuideBookRenderer` building native Adventure `Book` (`player.openBook(Book)`) with per-player `<i18n:...>` resolution, `<glyph:...>` / `<shift:N>` rendering via `PaperMessageService`, and clickable command links.
- [x] 4.2 Implement `GuideMenuController` (categorized chapter index GUI with pagination, custom icons, and click-to-open-book routing).
- [x] 4.3 Register `/croppy compendium`, `/croppy crafting [action] [query]`, and `/croppy guide [action] [id]` (with tab-completion suggestions) in `CroppyCommands`, and wire all controllers in `CroppyPlugin`.

## 5. Starter Core Guides, Guide Glyphs & Localization (`croppy-paper`)
- [x] 5.1 Bundle `glyphs/guides.yml` reusing existing core pixel-art PNG textures (`recipe_book`, `inspection_tool`, `thermometer`, `wooden_can`, `growth_fertilizer`, `tomato_soup`, `burnt_food`, `plate_clean`) and 4 starter guide YAML files (`getting_started.yml`, `farming_basics.yml`, `stations_and_heat.yml`, `cooking_and_discovery.yml`).
- [x] 5.2 Add complete `en-US.yml` and `es-ES.yml` localization keys for Compendium Hub, 3x3 Crafting Browser/Detail, Guide Index, and all 4 starter guide chapters.

## 6. Verification & Tests
- [x] 6.1 Write JUnit 5 tests in `croppy-paper` covering `CompendiumHubController`, `CraftingMenuController` & `CraftingDetailMenuController` (shaped/shapeless/tag resolution/return stack), `GuideBookRenderer` (pack-loaded vs fallback book pages), `GuideMenuController`, addon guide lifecycle, and starter guide/glyph texture integrity.
- [x] 6.2 Run `.\gradlew.bat test` and `openspec validate --all`, verifying 0 failures across all modules and specs.
