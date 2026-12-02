# Proposal

## Why

Croppy addons (`croppy-brewery`, `croppy-coffee`, `croppy-cuisine`, and third-party packs) currently have no integrated localization system: Java addon code hardcodes English MiniMessage strings, `DefaultMessageCatalog` stores a single flat global map overwritten on reload, `AddonContext` exposes no localization or messaging ports, declarative YAML definitions (menus, station holograms, items, interactions) cannot resolve per-player or addon-scoped translation keys, and server administrators have no granular control over extracting addon resources (locales, configs, definitions, or assets) to disk for customization.

## What Changes

- **Multi-Namespace Layered Message Catalog (`croppy-core`)**: Refactor `DefaultMessageCatalog` to maintain isolated per-namespace message layers (core `croppy` plus one independent namespace per enabled addon), with key-level merging between bundled JAR locales and disk overrides (`plugins/Croppy/addons/<id>/locales/*.yml`), YAML list support for multi-line templates, deterministic fallback per namespace, clean teardown on addon disable/unload, preservation across core `/croppy reload`, and a lightweight `/croppy reload locales` command.
- **Pure-Java Addon Localization & Messaging Ports (`croppy-api` + `croppy-paper`)**: Introduce `MessageRecipient` (`player(UUID)` / `console()`), `PrefixMode` (`ADDON_OR_CORE`, `CORE`, `NONE`), `AddonTranslations` (extending `TranslationProvider`, scoped to the addon's namespace), and `AddonMessenger` (prefixed/unprefixed chat, action bar, and title delivery with argument sanitization and zero stacked prefixes), exposed through `AddonContext`. Add backwards-compatible `LocaleRef`-aware default overloads to `ItemMetadataContributor` and `CustomStatusEffect`.
- **Dual Declarative YAML Localization & Surface Rendering (`croppy-core` + `croppy-paper`)**: Support both explicit `<i18n:key>` tag references (full-value and inline, defaulting to the owning addon's namespace) and implicit convention-based overrides (`content.<type>.<val>.*`) with literal MiniMessage fallback across items, crops, recipes, categories, stations, menus, and interactions. Enable per-player menu localization in `PaperMenuRenderer`, per-viewer server-side hologram localization in `PacketStationDisplay`, and item localization in `ItemFactory`.
- **Configurable Item Localization Modes (`SERVER_DEFAULT` & `HYBRID_RESOURCE_PACK`)**: Add `locale.item-mode` in `config.yml` defaulting to `SERVER_DEFAULT`, with an opt-in `HYBRID_RESOURCE_PACK` mode that compiles active core and addon locale catalogs into `assets/<ns>/lang/<mc_locale>.json` during `/croppy pack build` and renders items via style-preserving `Component.translatable` with safe fallbacks for per-character tags (`<gradient>`, `<rainbow>`), preserving cross-locale item stacking.
- **Granular Addon Resource Extraction (`config.yml` + `PaperAddonManager` + `ResourcePackMerger`)**: Add `addons.extraction` in `config.yml` supporting per-category extraction toggles (`config: true`, and `locales`, `assets`, `crafting`, `crops`, `interactions`, `items`, `menus`, `processes`, `recipes`, `stations` defaulting to `false`) plus per-addon `overrides`. Extracted files never overwrite existing admin edits on disk and take precedence over bundled JAR entries during addon loading and resource pack merging.

## Capabilities

### New Capabilities
*(None — this change extends existing localization, addon lifecycle, and companion resource pack capabilities.)*

### Modified Capabilities
- `localization-system`: Add multi-namespace layered catalog with strict namespace isolation and key-level disk/JAR merging, YAML list templates, pure-Java addon localization and messaging ports (`AddonTranslations`, `AddonMessenger`, `MessageRecipient`, `PrefixMode`), explicit `<i18n:key>` tag and implicit content override resolution, per-player menu and per-viewer hologram localization, `SERVER_DEFAULT` and `HYBRID_RESOURCE_PACK` item modes, and `/croppy reload locales`.
- `addon-system`: Expose `AddonTranslations` and `AddonMessenger` on `AddonContext`, purge addon locale namespaces during 5-phase decommissioning, add `LocaleRef`-aware overloads to `ItemMetadataContributor` and `CustomStatusEffect`, and implement granular `addons.extraction` (all 11 resource categories plus per-addon `overrides`) with disk-override precedence for JAR addons.
- `companion-resource-pack`: Compile active core and addon locale bundles into `assets/<ns>/lang/<mc_locale>.json` during `/croppy pack build` when `HYBRID_RESOURCE_PACK` mode is enabled, and respect disk-extracted addon `assets/` overrides in `ResourcePackMerger`.

## Impact

- **`croppy-api`**: New `MessageRecipient`, `PrefixMode`, `AddonTranslations`, `AddonMessenger` contracts under `dev.darkblade.croppy.api.i18n`; default methods on `AddonContext`, `ItemMetadataContributor`, and `CustomStatusEffect`.
- **`croppy-core`**: Multi-namespace layered `DefaultMessageCatalog`, YAML list flattening/retrieval in `YamlLocaleLoader`, `<i18n:key>` reference resolver utility, and addon-scoped validation helpers in `LocaleValidator`.
- **`croppy-paper`**: `config.yml` + config loader (`locale.item-mode`, `addons.extraction.*`), `PaperAddonManager` granular extraction & disk-first loading across all 11 categories, `PaperAddonContext` + `AddonDecommissioner` locale lifecycle, `PaperAddonTranslations` / `PaperAddonMessenger`, `ItemFactory` dual-mode item localization, `PaperMenuRenderer` per-player localization, `PacketStationDisplay` per-viewer localized holograms, `ResourcePackMerger` / `PaperResourcePackService` `lang/*.json` compilation and disk asset precedence, and `/croppy reload locales` in `CroppyCommands`.
- **Cross-Repo Coordination**: Establishes the core foundation before migrating `croppy-brewery`, `croppy-coffee`, and `croppy-cuisine` in `Croppy-addons` in a follow-up change.
