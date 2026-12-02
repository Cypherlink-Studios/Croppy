# Tasks

## 1. Pure-Java Localization & Addon Contracts (`croppy-api`)

- [x] 1.1 Add `MessageRecipient` (`player(UUID)` / `console()`), `PrefixMode` (`ADDON_OR_CORE`, `CORE`, `NONE`), `AddonTranslations` (extending `TranslationProvider`), and `AddonMessenger` under `dev.darkblade.croppy.api.i18n`, plus `getTemplateList(LocaleRef, MessageKey)` default method on `TranslationProvider`, and verify `:croppy-api:test` compiles with zero external dependencies.
- [x] 1.2 Add backwards-compatible default methods `getTranslations()` and `getMessenger()` on `AddonContext`, and `LocaleRef`-aware default overloads on `ItemMetadataContributor` (`formatLore(StoredItem, LocaleRef)`, `resolveDisplayName(StoredItem, LocaleRef)`) and `CustomStatusEffect` (`getDisplayName(LocaleRef)`), verifying `:croppy-api:compileJava` succeeds without breaking existing implementations.

## 2. Multi-Namespace Catalog, YAML Lists & `<i18n:key>` Resolver (`croppy-core`)

- [x] 2.1 Refactor `DefaultMessageCatalog` to store isolated per-namespace locale buckets (`Map<String, Map<LocaleRef, Map<String, String>>>`) with `setNamespaceCatalogs`, `removeNamespace`, `getNamespaces`, `getCatalogSnapshot`, and strict namespace isolation while keeping existing core methods backwards-compatible, verified by JUnit 5 tests in `DefaultMessageCatalogTest` covering isolation, core reload preservation, and namespace removal.
- [x] 2.2 Extend `YamlLocaleLoader` to flatten YAML list values (`List<?>`) with `\n` line boundaries and add key-level merge helper (`mergeLocales(bundled, overrides)`), verified by unit tests in `YamlLocaleLoaderTest` covering scalar strings, multiline blocks, YAML lists, and partial disk overrides over bundled keys.
- [x] 2.3 Implement `I18nReferenceResolver` in `croppy-core` resolving full-value and inline `<i18n:key>` / `<i18n:namespace:key>` tags (with cycle depth limit and cross-namespace read-only support) plus implicit `content.<type>.<val>.*` fallback helpers, verified by dedicated JUnit 5 tests covering full-value, inline, list expansion, cross-namespace reads, and missing-key fallback.
- [x] 2.4 Add `AddonResourceCategory` (all 11 categories) and `AddonExtractionPolicy` in `croppy-core` supporting global defaults and per-addon `overrides`, plus addon-scoped validation support in `LocaleValidator`, verified by unit tests covering policy precedence and secondary-locale missing-key warnings.

## 3. Configuration & Granular Addon Extraction (`croppy-paper`)

- [x] 3.1 Update `config.yml` and `CroppyConfig` to parse `locale.item-mode` (`SERVER_DEFAULT` default | `HYBRID_RESOURCE_PACK`) and `addons.extraction` (`config: true`, remaining 10 categories `false`, and per-addon `overrides`), verified by config loading unit tests covering defaults, custom toggles, and per-addon overrides.
- [x] 3.2 Implement non-destructive JAR resource extraction and disk-override precedence across all 11 categories (`config`, `locales`, `assets`, `crafting`, `crops`, `interactions`, `items`, `menus`, `processes`, `recipes`, `stations`) in `PaperAddonManager`, including `AddonConfig.saveDefaultConfig()` respecting `addons.extraction.config`, and verify with unit tests in `PaperAddonManagerTest` covering JAR extraction, preserving existing disk edits, disk-first YAML override precedence, and directory-addon no-op extraction.
- [x] 3.3 Wire addon locale discovery (JAR + key-level disk merge), local `LocaleValidator` diagnostics, `PaperAddonTranslations`, and `PaperAddonMessenger` into `PaperAddonContext`, and purge addon locale namespaces in `AddonDecommissioner`, verified by JUnit 5 tests in `PaperAddonContextTest` and `AddonDecommissionerTest` covering prefix policies (`ADDON_OR_CORE`, `CORE`, `NONE`), no duplicate prefixes, `MessageRecipient.console()`, and teardown cleanup.

## 4. Paper Rendering Surfaces & Dual Item Modes (`croppy-paper`)

- [x] 4.1 Extend `PaperMessageService` to integrate `I18nReferenceResolver`, namespace-scoped `content.<type>.<val>.*` overrides (items, species, recipes, categories, stations, menus, effects), and YAML list lore resolution, verified by `PaperMessageServiceTest` covering explicit `<i18n:...>` tags, implicit overrides, and legacy `croppy` core keys.
- [x] 4.2 Integrate `PaperMessageService` and `ItemLocaleMode` (`SERVER_DEFAULT` and `HYBRID_RESOURCE_PACK`) into `ItemFactory` (including passing target `LocaleRef` to `ItemMetadataContributor` and smart MiniMessage-to-`TranslatableComponent` compilation with safe `<gradient>`/`<rainbow>` leading-color degradation), verified by unit tests confirming deterministic stackable item metadata in both modes and safe handling of gradients.
- [x] 4.3 Update `PaperMenuRenderer` and `PaperMenuListener` to localize menu titles, slot item names/lore, conditional state templates, `SEND_MESSAGE` actions, and `StationActionContributor` feedback per viewing player's locale, verified by unit tests covering two players with different locales opening the same menu.
- [x] 4.4 Update `PacketStationDisplay`, `PacketEventsStationRenderer`, and `StationViewerTracker` to render station `text_display.format` (and compact actionbar fallback) server-side per viewer locale (grouping by distinct active `LocaleRef` per update cycle), verified by unit tests confirming per-viewer localized components with gradients intact.
- [x] 4.5 Update status effect HUD/feedback rendering to resolve `content.effect.<val>.name` or `CustomStatusEffect.getDisplayName(playerLocale)`, verified by unit tests.

## 5. Companion Resource Pack Language Compilation & Reload Command (`croppy-paper`)

- [x] 5.1 Extend `ResourcePackMerger` to overlay disk-extracted `plugins/Croppy/addons/<id>/assets/` on top of bundled JAR `assets/` during pack compilation, verified by `ResourcePackMergerTest` confirming disk asset override precedence and core namespace protection.
- [x] 5.2 Implement `ResourcePackLangCompiler` invoked during `/croppy pack build` when `locale.item-mode` is `HYBRID_RESOURCE_PACK`, compiling active core and enabled addon catalogs into strict UTF-8 `assets/<namespace>/lang/<mc_locale>.json` files (with plain-text `%s` extraction and indexed multi-line lore keys), verified by unit tests validating strict JSON output, path regex compliance, and skipping generation in `SERVER_DEFAULT` mode.
- [x] 5.3 Implement `/croppy reload locales` in `CroppyCommands` (and add localized command messages in `en-US.yml` / `es-ES.yml`) to reload `locale.default`, `locale.item-mode`, core locales, and all active addon locales without unloading addon ClassLoaders, plus refresh active station hologram caches, verified by command/lifecycle tests.

## 6. End-to-End Verification

- [x] 6.1 Run `./gradlew.bat test` across all modules (`croppy-api`, `croppy-core`, `croppy-integrations`, `croppy-paper`) and verify zero compilation errors and zero test failures.
- [x] 6.2 Run `openspec validate --all` and verify the change and all delta specifications pass strict validation.
