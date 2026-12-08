# Design

## Context

See `proposal.md` for motivation and scope. `Croppy` already has a complete `PaperMessageService` pipeline (`resolveInline`, `resolveContentText`, `render`, `sendPrefixed`, `sendActionBar`) and 100% parity between `en-US.yml` and `es-ES.yml`. The remaining English strings fall into two categories:
1. Declarative YAML assets (`menus/`, `stations/`, `processes/`, `rules/`) that still use literal English instead of `<i18n:...>` or `content.*` overrides.
2. Platform Java classes in `croppy-paper` that bypass `PaperMessageService`, plus `CroppyBootstrap` painting variant registration which executes before `JavaPlugin.onEnable()`.

All changes are confined to `croppy-paper` (and its YAML/locale resources), preserving zero external dependencies in `croppy-api` and zero Paper/Kyori imports in `croppy-core`.

## Goals / Non-Goals

**Goals:**
- Route 100% of remaining player-facing core menus, station holograms, process phases, rule `SEND_MESSAGE` actions, experimentation messages, item catalog tabs/lore, and fallback station GUI indicators through `PaperMessageService` and `locales/{en-US,es-ES}.yml`.
- Render `{thermal.zone}` and `{station.thermal_zone}` in the viewer's locale without breaking condition evaluation.
- Support client-side localized `PaintingVariant` titles and authors via `Component.translatable` + companion resource pack `lang/*.json`.
- Maintain 100% `en-US.yml` / `es-ES.yml` parity verified by automated unit tests.

**Non-Goals:**
- Introducing new third-party i18n dependencies or modifying `croppy-api` / `croppy-core` contracts.
- Translating developer/console debug logs or `messageService == null` test-only fallback branches.
- Translating addon content (handled in the coordinated `Croppy-addons` change).

## Decisions

### 1. Inline `<i18n:...>` Resolution in Rule `SEND_MESSAGE`
- **Decision**: Update `StationInteractListener`'s `SEND_MESSAGE` rule action branch to resolve `msg.toString()` via `messageService.resolveInline(locale, ruleNamespace, template)` before MiniMessage deserialization (falling back to raw MiniMessage only if `messageService == null`).
- **Rationale**: Reuses the exact `<i18n:...>` convention already established for menus, guides, and interactions, so both core rules (`rules/thermal_burn.yml`) and addon rules automatically gain per-player localization.
- **Alternative considered**: Adding a separate `message_key` parameter on `RuleAction`. Rejected because `<i18n:...>` inline resolution is already universal across Croppy YAML definitions and stays backwards-compatible with literal strings.

### 2. Viewer-Localized Thermal Zone Labels
- **Decision**: Add `thermal.zone.<lowercase_enum>` keys (`cold`, `warm`, `hot`, `searing`, `boiling`, etc.) to `locales/{en-US,es-ES}.yml`. In `StationViewerTracker` (per-viewer hologram rendering) and `PaperMenuTicker` / `PaperMenuRenderer` (per-viewer menu placeholder rendering), map the raw `ThermalZone` enum name to its localized label when substituting display placeholders `{thermal.zone}` / `{station.thermal_zone}`, while keeping the raw enum name inside `VariableContext` used for condition evaluation.
- **Rationale**: Separating condition evaluation variables from display-time placeholder substitution prevents any locale from breaking YAML conditions like `thermal.zone == 'BOILING'`.

### 3. `StationExperimentationHandler`, `ItemCatalogController`, and `StationGuiListener`
- **Decision**: Inject optional `PaperMessageService` into `StationExperimentationHandler` and `StationGuiListener` (and leverage the existing `messageService` in `ItemCatalogController`), replacing hardcoded English strings with catalog keys (`discovery.experiment.*`, `catalog.*`, `station.gui.status.*`) and resolving recipe/category display names via `PaperMessageService.resolveContentComponent(...)` / `resolveInline(...)`.
- **Rationale**: Matches the existing pattern used in `CompendiumMenuController` and `RecipeDetailMenuController`, keeping `messageService == null` fallbacks safe for unit tests.

### 4. Bootstrap `PaintingVariant` Localization via `Component.translatable`
- **Decision**: Because `CroppyBootstrap` registers `RegistryKey.PAINTING_VARIANT` during Paper bootstrap (before `PaperMessageService` or locale catalogs exist), construct `builder.title(...)` and `builder.author(...)` using `Component.translatable("painting." + ns + "." + val + ".title", plainFallback, leadingStyle)` (and `.author`). In `PaperResourcePackService`, when compiling `assets/croppy/lang/<locale>.json` from core and addon locale catalogs, also map `content.painting.<val>.title` -> `painting.<ns>.<val>.title` and `content.painting.<val>.author` -> `painting.<ns>.<val>.author` (stripping MiniMessage tags to plain text, consistent with hybrid item lang compilation).
- **Rationale**: Native Minecraft painting tooltips are rendered client-side from `PaintingVariant`; `Component.translatable` with a styled plain-text fallback gives Spanish clients native translations when the companion pack is active and degrades gracefully without the pack.
- **Alternative considered**: Loading `es-ES.yml` during `CroppyBootstrap` with server default locale. Rejected because it would lock all players to a single server language instead of per-client localization.

### 5. Declarative Menus, Station Holograms, and Core Process Phases
- **Decision**: Convert literal English names/lore in `default_station.yml`, `items_menu.yml`, `recipes_menu.yml`, and `recipe_detail_menu.yml` to `<i18n:menu.<menu_id>.*>` references; add `content.station.cooking_pot.hologram` and `content.station.skillet.hologram`; add `content.process.<id>.phase.<phase_id>.name` for `fried_egg_cook`, `tomato_soup_cook`, and `vegetable_stew_cook`.
- **Rationale**: Zero new runtime code required — leverages existing `PaperMenuRenderer`, `StationViewerTracker`, and `RecipeDetailMenuController` resolution paths.

### 6. Native Adventure `TranslatableComponent` for Vanilla Ingredients
- **Decision**: Add `PaperMessageService.resolveVanillaItemName(Key)` returning `Component.translatable(material.translationKey(), humanizeKey(value))` (falling back to `(isBlock ? "block.minecraft." : "item.minecraft.") + name` in headless test environments) and wire it into `CompendiumMenuController`, `RecipeDetailMenuController`, and `CraftingDetailMenuController`.
- **Rationale**: Vanilla Minecraft item/block translations (`item.minecraft.*`, `block.minecraft.*`) are built into every Minecraft client and supported by Adventure's `TranslatableComponent` / `Translator` pipeline. Emitting `TranslatableComponent` lets every client localize vanilla ingredients natively into any language without duplicating vanilla lang tables on the server, while the plain-text fallback preserves search matching and non-vanilla fallbacks.

## Risks / Trade-offs

- **Risk**: Replacing `{thermal.zone}` too early could break station state/rule condition expressions (`thermal.zone == 'HOT'`). → **Mitigation**: Keep raw enum names in `DisplayComponent` / `StationStateEvaluator` and only translate `{thermal.zone}` at viewer-scoped hologram/menu text formatting time, backed by unit tests.
- **Risk**: `Component.translatable` in `CroppyBootstrap` loses multi-color gradients on painting titles if a painting YAML uses `<gradient:...>`. → **Mitigation**: Preserve leading color/style on the `TranslatableComponent` (same strategy as `HYBRID_RESOURCE_PACK` item compilation) and fall back cleanly to MiniMessage deserialization if needed.
- **Risk**: Existing servers with extracted YAML files in `plugins/Croppy/menus/` or `plugins/Croppy/rules/` may retain old English copies on disk. → **Mitigation**: Document in release notes that updated default YAML templates are shipped in the JAR and take effect on fresh configs or when regenerating default menus/rules; existing locale overrides remain additive.
