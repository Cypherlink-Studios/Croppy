# Proposal

## Why

Bundled and Crowdin-synced locale files use regional tags such as `es-ES.yml` and `en-US.yml`, whereas players frequently connect with other regional variants of the same language (e.g., `es-VE`, `es-AR`, `es-UY`, `es-EC`, `es-MX`, `en-GB`). Currently, `DefaultMessageCatalog` only checks the exact locale and its bare base language (`es`), which misses `es-ES` and falls all the way back to `locale.default` (`en-US`), while `ResourcePackLangCompiler` only emits `es_es.json` so Minecraft clients on `es_ve` or `es_ar` fall back to `en_us.json` instead of Spanish.

## What Changes

- Extend `DefaultMessageCatalog` with a hybrid per-key regional variant fallback chain: exact locale -> base language -> configured base-language primary fallback (`locale.fallbacks.<lang>`) -> deterministic same-language sibling in the namespace -> server default locale -> source locale (`en-US`).
- Add `locale.fallbacks` and `locale.resource-pack-variants` (`enabled`, `overrides`) configuration options in `config.yml` and `PluginConfig`, wired into `CroppyPlugin` and `PaperResourcePackService`.
- Extend `ResourcePackLangCompiler` with a built-in table of official Minecraft client locales per base language (overridable via `config.yml`) so compiled companion resource packs emit `assets/<ns>/lang/<mc_locale>.json` for all regional variants of each active language, merging any partial regional overrides on top of the resolved fallback.

## Capabilities

### New Capabilities
- *(none)*

### Modified Capabilities
- `localization-system`: Extend deterministic locale fallback resolution to include configured base-language fallbacks and same-language regional siblings per key, and extend companion resource pack language compilation to fan out official Minecraft client regional variants with per-key override merging.

## Impact

- **`croppy-core`**: `DefaultMessageCatalog` (fallback chain + configurable language fallback map), unit tests in `DefaultMessageCatalogTest`.
- **`croppy-paper`**: `PluginConfig`, `config.yml`, `CroppyPlugin`, `PaperResourcePackService`, `ResourcePackLangCompiler`, and unit tests in `PluginConfigTest` and `ResourcePackLangCompilerTest`.
- **Addons & Resource Packs**: Namespace-isolated catalogs for addons inherit the new per-key fallback chain automatically; `HYBRID_RESOURCE_PACK` language bundles cover all regional Minecraft clients without duplicating YAML locale files.
