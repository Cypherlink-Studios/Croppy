# Design: Addon Localization and Granular Resource Extraction

## Context

See `proposal.md` for motivation. Today Croppy's localization pipeline (`LocaleRef`, `MessageKey`, `TranslationProvider`, `DefaultMessageCatalog`, `YamlLocaleLoader`, `PaperMessageService`) only serves core `croppy` messages from a single flat map (`Map<LocaleRef, Map<String, String>>`), while addons compile strictly against `croppy-api` and `paper-api` (never `croppy-paper`). Meanwhile, `ItemFactory`, `PaperMenuRenderer`, and `PacketStationDisplay` bypass localization or render static MiniMessage strings directly, and `PaperAddonManager` loads JAR resources directly from the archive without granular disk extraction or disk-override precedence beyond `config.yml`.

Constraints:
- `croppy-api` must remain pure Java 21 with zero external dependencies (no Bukkit, Paper, or Kyori Adventure imports).
- `croppy-core` must depend only on `croppy-api` and SnakeYAML (thread-safe registries/catalogs).
- Paper main-thread / async boundaries must be preserved (disk I/O and resource pack compilation off-tick where appropriate; Bukkit inventory/item/packet calls safe).
- Items must maintain identical NBT/DataComponents across players with different client locales so cross-locale item stacking is never broken.
- Crowdin is no longer used; validation must be 100% local at startup and in JUnit tests.

## Goals / Non-Goals

**Goals:**
- Provide isolated, layered per-namespace message catalogs for core and every enabled addon, with key-level disk-over-JAR merging and zero cross-namespace leakage.
- Expose pure-Java `AddonTranslations` and `AddonMessenger` ports on `AddonContext` (supporting `MessageRecipient.player(UUID)` and `MessageRecipient.console()`, plus `PrefixMode` without duplicate prefixes).
- Support all 4 text layers across addons: Java messaging, declarative YAML content (both explicit `<i18n:key>` tags and implicit `content.*` overrides), locale-aware dynamic SPIs (`ItemMetadataContributor`, `CustomStatusEffect`, `StationActionContributor`), and addon-owned custom models via `AddonTranslations`.
- Provide dual item localization modes (`SERVER_DEFAULT` default and `HYBRID_RESOURCE_PACK` opt-in with smart MiniMessage-to-`TranslatableComponent` compilation and `assets/<ns>/lang/<mc_locale>.json` generation during `/croppy pack build`).
- Render `PaperMenuRenderer` per player locale and `PacketStationDisplay` holograms per viewer server-side via PacketEvents.
- Implement granular `addons.extraction` in `config.yml` for all 11 resource categories (`config`, `locales`, `assets`, `crafting`, `crops`, `interactions`, `items`, `menus`, `processes`, `recipes`, `stations`) plus per-addon `overrides`, with non-destructive extraction and disk-first override precedence.
- Add `/croppy reload locales` for lightweight localization reloads across core and active addons without ClassLoader teardown.

**Non-Goals:**
- Migrating `croppy-brewery`, `croppy-coffee`, and `croppy-cuisine` in the `Croppy-addons` repository (deferred to a follow-up change in `Croppy-addons`).
- Networked translation sync or Crowdin integration.
- Per-packet inventory item rewriting via PacketEvents (cross-locale item translation is handled cleanly by `HYBRID_RESOURCE_PACK`).

## Decisions

### 1. Multi-Namespace Layered Message Catalog (`croppy-core`)
- Refactor `DefaultMessageCatalog` internal storage from `Map<LocaleRef, Map<String, String>>` to `Map<String, Map<LocaleRef, Map<String, String>>>` keyed by normalized namespace (`"croppy"` for core, `<addon.namespace()>` for each enabled addon), held inside an `AtomicReference` of immutable nested maps for lock-free concurrent reads.
- Add namespace-scoped lifecycle methods:
  - `setCoreCatalogs(Map<LocaleRef, Map<String, String>>)` (or `setNamespaceCatalogs(String namespace, Map<LocaleRef, Map<String, String>>)`) so core reloads replace only the `"croppy"` namespace while preserving all active addon namespaces.
  - `removeNamespace(String namespace)` invoked by `AddonDecommissioner` on disable/unload to prevent stale keys and memory leaks.
  - `getNamespaces()` and `getCatalogSnapshot(String namespace)` for diagnostics, validation, and resource pack `lang/*.json` compilation.
- Keep `setCatalogs(Map<LocaleRef, Map<String, String>>)` as a backwards-compatible alias targeting `MessageKey.DEFAULT_NAMESPACE` (`"croppy"`).
- **Strict namespace isolation**: Lookups for `MessageKey(ns, key)` query ONLY the `ns` bucket (falling back along `requested locale -> base language -> server default -> source en-US` within `ns`), never spilling into another addon's bucket.
- **Key-level merging**: When loading an addon's locales, load bundled JAR `locales/*.yml` first, then overlay `plugins/Croppy/addons/<id>/locales/*.yml` entry-by-entry per locale. New keys added in updated JAR releases remain available even when an older override file exists on disk.
- **YAML list support**: Extend `YamlLocaleLoader` so YAML sequence values (`List<?>`) flatten cleanly by joining lines with `"\n"` while preserving line boundaries (matching how `PaperMessageService.resolveItemLore` splits on `"\n"`), and expose `getTemplateList(LocaleRef, MessageKey)` on `TranslationProvider` / `AddonTranslations` to split multi-line templates cleanly into immutable `List<String>`.

### 2. Pure-Java Addon Localization & Messaging Ports (`croppy-api`)
Because addons compile only against `croppy-api` + `paper-api`, all addon-facing contracts live in `dev.darkblade.croppy.api.i18n`:
- `MessageRecipient`: sealed interface with immutable record implementations `PlayerRecipient(UUID playerId)` and `ConsoleRecipient()`, constructed via `MessageRecipient.player(UUID)` and `MessageRecipient.console()`.
- `PrefixMode`: enum `{ ADDON_OR_CORE, CORE, NONE }`:
  - `ADDON_OR_CORE` (default for `sendPrefixed`): resolves `<addon-namespace>:general.prefix`; if absent or blank, falls back to `croppy:general.prefix`. Never concatenates both prefixes.
  - `CORE`: always resolves `croppy:general.prefix`.
  - `NONE`: omits prefix.
- `AddonTranslations extends TranslationProvider`:
  - `String getNamespace()`
  - `Optional<String> getTemplate(LocaleRef locale, String localKey)` (auto-scoped to addon namespace)
  - `Optional<List<String>> getTemplateList(LocaleRef locale, String localKey)`
  - `String format(LocaleRef locale, String localKey, Object... args)` (performs safe placeholder substitution for raw/non-Adventure contexts)
  - `LocaleRef resolveLocale(MessageRecipient recipient)`
  - `void reload()`
- `AddonMessenger`:
  - `void sendPrefixed(MessageRecipient recipient, String localKey, Object... args)` (uses `PrefixMode.ADDON_OR_CORE`)
  - `void sendPrefixed(MessageRecipient recipient, PrefixMode prefixMode, String localKey, Object... args)`
  - `void sendMessage(MessageRecipient recipient, String localKey, Object... args)`
  - `void sendActionBar(UUID playerId, String localKey, Object... args)`
  - `void sendTitle(UUID playerId, String titleKey, String subtitleKey, int fadeInTicks, int stayTicks, int fadeOutTicks, Object... args)`
- `AddonContext`: add default methods `getTranslations()` (returning a no-op/empty scoped fallback in minimal test contexts) and `getMessenger()` (no-op default), implemented by `PaperAddonContext` backed by `PaperAddonTranslations` and `PaperAddonMessenger`.
- **Dynamic SPI overloads** (100% backwards-compatible defaults):
  - `ItemMetadataContributor`:
    - `default List<String> formatLore(StoredItem item, LocaleRef locale) { return formatLore(item); }`
    - `default Optional<String> resolveDisplayName(StoredItem item, LocaleRef locale) { return resolveDisplayName(item); }`
  - `CustomStatusEffect`:
    - `default String getDisplayName(LocaleRef locale) { return getDisplayName(); }`
  - `StationActionContributor`: already receives `UUID playerId`; `PaperMenuListener` resolves `<i18n:...>` tags in any returned feedback string using the player's locale and owning station namespace.

### 3. Dual Declarative YAML Resolution (`<i18n:key>` + Implicit Overrides)
Introduce a pure-core utility `I18nReferenceResolver` in `croppy-core`:
- **Tag syntax**: `<i18n:key>` (assumes `defaultNamespace`, e.g. the owning item/menu/station/addon namespace) and `<i18n:namespace:key>` (explicit namespace; allows referencing core shared keys like `<i18n:croppy:general.cancel>` read-only).
- **Full-value vs inline**:
  - When a YAML scalar equals `"<i18n:...>"` (trimmed), resolve the full template (or `List<String>` for lore fields).
  - When `<i18n:...>` appears inline inside a larger MiniMessage string (e.g. `"<gold><i18n:station.parrilla.title></gold> <gray>({slots.occupied}/4)</gray>"`), replace each `<i18n:...>` occurrence recursively (bounded depth = 3 to prevent cycles) with its localized template before placeholder replacement (`{...}`) and MiniMessage deserialization.
- **Resolution precedence for declarative content**:
  1. Explicit `<i18n:...>` reference(s) in the YAML field.
  2. Implicit convention override in the owning namespace:
     - `content.item.<value>.name` / `content.item.<value>.lore`
     - `content.species.<value>.name`
     - `content.recipe.<value>.name`
     - `content.category.<value>.name`
     - `content.station.<value>.name` / `content.station.<value>.hologram`
     - `content.menu.<value>.title`
     - `content.effect.<value>.name`
     *(Also maintain backwards compatibility with existing `croppy` core keys `content.item.<ns>.<value>.name` when namespace is `croppy`.)*
  3. Raw literal MiniMessage value declared in the YAML definition.

### 4. Rendering Surfaces & Dual Item Modes (`SERVER_DEFAULT` vs `HYBRID_RESOURCE_PACK`)
- **Configuration (`config.yml`)**:
  ```yaml
  locale:
    default: "en-US"
    item-mode: "SERVER_DEFAULT" # SERVER_DEFAULT | HYBRID_RESOURCE_PACK
  ```
- **`PaperMenuRenderer`**:
  - Accept `PaperMessageService` and resolve menu `title`, `MenuItemTemplate` `name`/`lore` (including conditional states), and `SEND_MESSAGE` actions against the viewing `Player`'s `LocaleRef` (defaulting to server default when no viewer is present).
- **`PacketStationDisplay` / `PacketEventsStationRenderer` / `StationViewerTracker`**:
  - Render `text_display.format` (and compact actionbar fallback) **per viewer** using each viewer's `LocaleRef` (caching per-locale rendered `Component` per update tick so players sharing the same locale reuse the rendered component without redundant parsing). Preserves full MiniMessage styling and gradients without RP dependency.
- **`ItemFactory`**:
  - Inject optional `PaperMessageService` and `ItemLocaleMode` (`SERVER_DEFAULT` | `HYBRID_RESOURCE_PACK`).
  - In **`SERVER_DEFAULT`** mode: resolve item display name, lore, and `ItemMetadataContributor` (`formatLore(stored, defaultLocale)`, `resolveDisplayName(stored, defaultLocale)`) using `catalog.getDefaultLocale()`.
  - In **`HYBRID_RESOURCE_PACK`** mode:
    - During `/croppy pack build`, `ResourcePackLangCompiler` compiles all active namespaces in `DefaultMessageCatalog` (`croppy` + enabled addons) into `assets/<ns>/lang/<mc_locale>.json` (mapping `en-US` -> `en_us.json`, `es-ES` -> `es_es.json`, etc., lowercased underscore tags).
    - **Smart MiniMessage-to-Translatable compilation**:
      - Key format in `lang/*.json`: `<namespace>.<flattened_key>` (e.g. `croppy_cuisine.content.item.parrilla.name` or `croppy_cuisine.content.item.parrilla.lore.0`).
      - Templates with **uniform or discrete Adventure styles** (colors, bold, italic, nested styled segments, and dynamic `%s` arguments): strip formatting tags into plain text entries in `lang/*.json` and construct a `Component.translatable(rpKey, serverDefaultPlainFallback, args)` carrying the extracted `Style` (or child styled translatable segments).
      - Templates containing **per-character tags** (`<gradient:...>`, `<rainbow>`, `<transition>`): extract the primary/leading color as the `Style` on the `Component.translatable` (or fall back to `SERVER_DEFAULT` when non-decomposable dynamic formatting is present) so client-side translation works seamlessly and item stacking remains 100% deterministic across players of different locales.
      - Multi-line lore entries compile as indexed keys (`<key>.0`, `<key>.1`, ...) so each lore line becomes an independent `Component.translatable` line.

### 5. Granular Addon Resource Extraction (`config.yml` + `PaperAddonManager` + `ResourcePackMerger`)
- **Configuration (`config.yml`)**:
  ```yaml
  addons:
    extraction:
      config: true
      locales: false
      assets: false
      crafting: false
      crops: false
      interactions: false
      items: false
      menus: false
      processes: false
      recipes: false
      stations: false
      overrides: {}
  ```
- Define `AddonExtractionPolicy` (`croppy-core` or `croppy-paper` config record) with `enum AddonResourceCategory { CONFIG, LOCALES, ASSETS, CRAFTING, CROPS, INTERACTIONS, ITEMS, MENUS, PROCESSES, RECIPES, STATIONS }` and `boolean shouldExtract(String addonId, AddonResourceCategory category)` checking `overrides.<addonId>.<category>` before the global default.
- **Extraction semantics for JAR addons**:
  - During `PaperAddonManager.enableAddon(...)` (and `saveDefaultConfig()` for `CONFIG`), for each enabled category where `shouldExtract(addonId, category)` is `true`, copy matching JAR entries into `plugins/Croppy/addons/<addonId>/<relativePath>` **only if the target file does not already exist on disk** (never clobbering admin edits).
  - For directory addons, files already reside at the addon root; extraction is a no-op.
- **Disk-override loading precedence for JAR addons**:
  - **`locales/`**: Key-level merge (`JAR bundle` overlaid by `dataFolder/locales/*.yml`).
  - **`crafting/`, `crops/`, `interactions/`, `items/`, `menus/`, `processes/`, `recipes/`, `stations/`**: Track loaded relative paths from `dataFolder/<category>/` first (or collect normalized relative paths); when scanning the JAR, skip any entry whose relative path exists on disk under `dataFolder/<category>/`, and load all disk files (including newly added admin files).
  - **`assets/` (`ResourcePackMerger`)**: Merge JAR `assets/` first, then overlay `dataFolder/assets/` if present so admin-edited textures/models override bundled JAR assets without mutating the JAR.

### 6. Lightweight Reload Command (`/croppy reload locales`)
- Add a literal subcommand `/croppy reload locales` under `/croppy reload` (keeping `/croppy reload` for full core reload).
- `/croppy reload locales`:
  1. Re-reads `locale.default` and `locale.item-mode` from `config.yml`.
  2. Reloads core `plugins/Croppy/locales/*.yml` into the `"croppy"` namespace.
  3. Iterates all `ENABLED` addons in `PaperAddonManager`, runs locale extraction if newly enabled by policy, reloads each addon's JAR + disk `locales/*.yml` with key-level merging, runs `LocaleValidator`, and updates each addon's namespace atomically.
  4. Refreshes active station hologram caches and reports a localized summary (reminding admins to run `/croppy pack build` if `item-mode` is `HYBRID_RESOURCE_PACK`).

## Risks / Trade-offs

- **Risk: `<gradient>` fidelity in `HYBRID_RESOURCE_PACK` mode** -> Minecraft's client translation table (`lang/*.json`) cannot evaluate MiniMessage gradients dynamically per client string length. *Mitigation*: Document clearly in `config.yml`; extract the leading gradient color onto the `TranslatableComponent` style in hybrid mode while keeping `SERVER_DEFAULT` (full MiniMessage fidelity) as the out-of-the-box default.
- **Risk: Existing `DefaultMessageCatalog` callers & tests** -> Refactoring internal map storage to per-namespace buckets could break existing core tests if method signatures change. *Mitigation*: Keep `setCatalogs(...)`, `registerLocale(...)`, `getTemplate(...)`, and `hasTranslation(...)` signatures 100% backwards-compatible (defaulting to `"croppy"` namespace).
- **Risk: Per-viewer hologram rendering overhead** -> Rendering `PacketStationDisplay` text per viewer could allocate more Components on crowded servers. *Mitigation*: Group viewers by `LocaleRef` per update cycle and render once per distinct active viewer locale (typically 1–3 locales per station).
- **Risk: Disk-extracted YAML syntax errors breaking addon enable** -> Admin edits to extracted addon files could introduce invalid YAML. *Mitigation*: Wrap every disk file load in fault-tolerant `try-catch` logging file + path context; for locales, skip only the corrupted file while preserving valid bundled JAR keys.

## Migration Plan

1. Implement all changes in `Croppy` (`croppy-api` -> `croppy-core` -> `croppy-paper`) with full JUnit 5 test coverage and zero breaking changes for existing addons.
2. Existing addons in `Croppy-addons` continue working unchanged because all new `AddonContext` and SPI methods have backwards-compatible `default` implementations, `locale.item-mode` defaults to `SERVER_DEFAULT`, and all `addons.extraction` categories except `config` default to `false`.
3. Follow up in `Croppy-addons` with a dedicated migration change for `croppy-brewery`, `croppy-coffee`, and `croppy-cuisine`.
