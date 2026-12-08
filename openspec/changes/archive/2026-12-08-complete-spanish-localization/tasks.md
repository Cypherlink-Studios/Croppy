# Tasks

## 1. Declarative Menus, Station Holograms & Core Process Phases

- [x] 1.1 Add `menu.default_station.*`, `menu.items_menu.*`, `menu.recipes_menu.*`, and `menu.recipe_detail_menu.*` keys to `croppy-paper/src/main/resources/locales/en-US.yml` and `es-ES.yml`, and replace all literal English names/lore in `default_station.yml`, `items_menu.yml`, `recipes_menu.yml`, and `recipe_detail_menu.yml` with `<i18n:...>` tags; verify locale parity tests pass.
- [x] 1.2 Add `content.station.cooking_pot.hologram`, `content.station.skillet.hologram`, and `thermal.zone.*` keys (`cold`, `warm`, `hot`, `searing`, `boiling`, and any remaining `ThermalZone` enum values) to `en-US.yml` and `es-ES.yml`; verify with locale validation tests.
- [x] 1.3 Add `content.process.fried_egg_cook.phase.sizzle.name`, `content.process.tomato_soup_cook.phase.simmer.name`, and `content.process.vegetable_stew_cook.phase.slow_stew.name` to `en-US.yml` and `es-ES.yml`; verify with locale validation tests.

## 2. Rule `SEND_MESSAGE` & Thermal Zone Display Localization

- [x] 2.1 Update `StationInteractListener` so rule `SEND_MESSAGE` actions resolve `<i18n:...>` via `PaperMessageService.resolveInline(...)` for the triggering player's locale and rule namespace, migrate `rules/thermal_burn.yml` to `<i18n:rule.thermal_burn.message>` (with `en-US.yml` and `es-ES.yml` entries), and add unit tests verifying both `<i18n:...>` resolution and literal fallback.
- [x] 2.2 Update `StationViewerTracker` and `PaperMenuTicker` / `PaperMenuRenderer` to localize visual `{thermal.zone}` and `{station.thermal_zone}` display placeholders per viewer locale while keeping raw `ThermalZone` enum values intact for condition evaluation, and add unit tests verifying Spanish display output and unaffected condition matching.

## 3. Hardcoded Java Feedback & UI Localization

- [x] 3.1 Inject `PaperMessageService` into `StationExperimentationHandler`, add `discovery.experiment.*` keys to `en-US.yml` and `es-ES.yml`, localize the 4 experimentation messages plus the referenced recipe display name, and add unit tests verifying Spanish feedback rendering.
- [x] 3.2 Update `ItemCatalogController` to localize item category tab display names and active/inactive filter lore (`catalog.filter-active`, `catalog.filter-click`, plus `content.item_category.*` keys in `en-US.yml` and `es-ES.yml`), and add unit tests verifying localized category tab rendering.
- [x] 3.3 Inject `PaperMessageService` into `StationGuiListener` to localize fallback status indicator labels (`station.gui.status-active`, `station.gui.status-idle` in `en-US.yml` and `es-ES.yml`), and add unit tests verifying localized status indicator generation.
- [x] 3.4 Add `PaperMessageService.resolveVanillaItemName(Key)` returning `Component.translatable(material.translationKey(), fallback)`, wire it into `CompendiumMenuController`, `RecipeDetailMenuController`, and `CraftingDetailMenuController` (preserving plain-text search matching), and add unit tests verifying `item.minecraft.*` and `block.minecraft.*` translatable components.

## 4. Bootstrap Painting Variant Localization

- [x] 4.1 Update `CroppyBootstrap` to register `PaintingVariant` title and author using `Component.translatable("painting.<ns>.<val>.title", ...)` and `.author` preserving plain-text fallbacks and leading styles, and add unit tests for translatable component construction.
- [x] 4.2 Update `PaperResourcePackService` lang compilation to emit `painting.<ns>.<val>.title` and `.author` entries into `assets/croppy/lang/<locale>.json` from `content.painting.<val>.title`/`.author` keys across core and addon namespaces, and add unit tests verifying compiled `es_es.json` output.

## 5. Full Integration & Verification Gate

- [x] 5.1 Run `.\gradlew.bat test` and `openspec validate --all` in `Croppy` and verify 0 failures, 100% `en-US.yml` / `es-ES.yml` key parity, and no remaining untracked hardcoded player-facing English strings in the modified files.
