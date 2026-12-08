# Proposal

## Why

An audit of `Croppy` revealed that while `en-US.yml` and `es-ES.yml` currently maintain 100% key parity, significant player-facing text still renders in English for Spanish-locale players because it bypasses the localization pipeline—spanning declarative menus, station holograms, process phase labels, rule action messages, hardcoded Java feedback, and bootstrap painting variants. Completing Spanish localization coverage across these remaining gaps eliminates mixed-language UI and chat experiences for non-English servers and players.

## What Changes

- **Declarative Menus**: Replace literal English names and lore in `default_station.yml`, `items_menu.yml`, `recipes_menu.yml`, and `recipe_detail_menu.yml` with `<i18n:...>` references backed by `en-US.yml` and `es-ES.yml`.
- **Station Holograms & Thermal Zone Display**: Add `content.station.cooking_pot.hologram` and `content.station.skillet.hologram` locale entries, and localize visual `{thermal.zone}` / `{station.thermal_zone}` display tokens per viewer while preserving raw enum tokens for condition evaluation.
- **Core Process Phases**: Add `content.process.<id>.phase.<phase_id>.name` entries for `fried_egg_cook`, `tomato_soup_cook`, and `vegetable_stew_cook`.
- **Rule Action `SEND_MESSAGE` Localization**: Resolve inline `<i18n:...>` tags via `PaperMessageService` inside `StationInteractListener`'s `SEND_MESSAGE` rule action executor and migrate `rules/thermal_burn.yml` to use `<i18n:...>`.
- **Hardcoded Java Feedback & UI Labels**: Route `StationExperimentationHandler` (4 experimentation messages + localized recipe name), `ItemCatalogController` (filter lore + localized item category display names), and `StationGuiListener` (status indicator labels) through `PaperMessageService`.
- **Bootstrap Painting Variant Localization**: Emit `Component.translatable("painting.<namespace>.<value>.title")` and `.author` with styled plain-text fallbacks in `CroppyBootstrap`, and compile `content.painting.<value>.title`/`.author` locale entries into the companion resource pack `lang/*.json`.
- **Locale Parity**: Add all newly introduced keys to both `en-US.yml` and `es-ES.yml` with 100% parity and verified automated locale tests.

## Capabilities

### New Capabilities

_(None — all new requirements extend the existing localization system.)_

### Modified Capabilities

- `localization-system`: Extend localization coverage to rule `SEND_MESSAGE` inline `<i18n:...>` resolution, viewer-localized thermal zone labels in station holograms and menus, `StationExperimentationHandler` / `ItemCatalogController` / `StationGuiListener` messaging, core menu/station/process locale bundles, and translatable `PaintingVariant` title/author compilation in the companion resource pack.

## Impact

- **Affected modules**: `croppy-paper` (listeners, discovery handler, menu controllers, station display/ticker, bootstrap painting registration, resource pack lang compiler, YAML resources, and `locales/{en-US,es-ES}.yml`).
- **API & Core**: No breaking changes to `croppy-api` or `croppy-core`; hexagonal boundaries remain untouched.
- **Coordinated downstream change**: Paired with `complete-spanish-localization` in `Croppy-addons` to cover addon process phases, addon Java messages, and painting locale bundles.
