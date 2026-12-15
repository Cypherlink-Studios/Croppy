# Design

## Context

See `proposal.md` for motivation. Currently:
- `DefaultMessageCatalog` (`croppy-core`) resolves keys in order: `locale` -> `locale.baseLanguage()` -> `defaultLocale` (and base) -> `sourceLocale` (and base). Because bundled and Crowdin files use regional tags (`es-ES.yml`, `en-US.yml`), `locale.baseLanguage()` (`es`) finds nothing and falls through to `locale.default` (`en-US`).
- `ResourcePackLangCompiler` (`croppy-paper`) iterates only over `catalog.getCatalogSnapshot(namespace).entrySet()`, emitting one `assets/<ns>/lang/<mc_locale>.json` per loaded `LocaleRef`. Minecraft clients on `es_ve`, `es_ar`, etc. do not fall back to `es_es.json` client-side.
- `PluginConfig` (`croppy-paper`) currently reads only `locale.default` and `locale.item-mode`.

## Goals / Non-Goals

**Goals:**
- Resolve any regional dialect (e.g., `es-VE`, `es-AR`, `es-UY`, `es-EC`, `es-MX`, `en-GB`) to its matching regional file (`es-ES`, `en-US`) per key without requiring duplicate YAML files.
- Support partial regional YAML overrides (e.g., an `es-AR.yml` with only a few keys) that inherit remaining keys from `es-ES.yml`.
- Allow server administrators to disambiguate when multiple regional variants of the same language exist (e.g., `es-ES` vs `es-MX`) via `locale.fallbacks` in `config.yml`.
- Emit regional `lang/*.json` files in `ResourcePackLangCompiler` using a built-in table of official Minecraft client locales per base language, with `config.yml` toggle and per-language overrides.

**Non-Goals:**
- Changing Crowdin sync structure (`crowdin.yml` continues to sync `es-ES.yml`, `en-US.yml`, etc.).
- Requiring `LocaleValidator` to fail on partial regional override files (existing source-completeness validation continues to target full bundled locales).
- Modifying `croppy-api` public interfaces unless strictly needed (`DefaultMessageCatalog` can accept language fallbacks via setter/constructor without breaking `TranslationProvider`).

## Decisions

### 1. Hybrid Per-Key Resolution Chain in `DefaultMessageCatalog`
- **Choice**: Extend `DefaultMessageCatalog` with an optional `Map<String, LocaleRef>` (`languageFallbacks`, keyed by normalized lowercase base language such as `"es" -> LocaleRef.ES_ES`) and a deterministic same-language sibling lookup within the target namespace.
- **Resolution order for a requested `locale` and `key`**:
  1. `locale` (exact match, e.g., `es-VE`)
  2. `locale.baseLanguage()` (e.g., `es`)
  3. `languageFallbacks.get(locale.language())` (e.g., `es-ES` if configured)
  4. Same-language sibling in the namespace's loaded locales (sorted deterministically by `LocaleRef::compareTo`, preferring exact country match or first sorted `LocaleRef` sharing `language`)
  5. `defaultLocale` (and its base / configured fallback / same-language sibling, if different from `locale`)
  6. `sourceLocale` (`en-US` and its base / same-language sibling)
- **Rationale**: Per-key evaluation lets partial regional files (`es-AR.yml` with 5 keys) inherit everything else from `es-ES.yml`. Checking `languageFallbacks` before auto-sibling lets admins pick `es-ES` vs `es-MX` when both exist, while zero-config servers still work automatically via step 4.
- **Alternatives considered**:
  - *Pure auto-sibling without config*: Ambiguous when two variants (e.g., `es-ES` and `es-MX`) coexist.
  - *Pure config map without auto-sibling*: Breaks out-of-the-box for `es-VE`/`es-AR` on fresh installs unless `config.yml` pre-lists every language.

### 2. Official Minecraft Client Locale Table & `ResourcePackLangCompiler` Fan-Out
- **Choice**: Add a curated, immutable `MinecraftLocaleVariants` mapping in `croppy-paper` (or `ResourcePackLangCompiler`) covering official Minecraft Java regional tags per base language (e.g., `es` -> `es_ar`, `es_cl`, `es_ec`, `es_es`, `es_mx`, `es_uy`, `es_ve`; `en` -> `en_au`, `en_ca`, `en_gb`, `en_nz`, `en_us`; `pt` -> `pt_br`, `pt_pt`; `fr` -> `fr_ca`, `fr_fr`; `de` -> `de_at`, `de_ch`, `de_de`; `zh` -> `zh_cn`, `zh_hk`, `zh_tw`).
- **Compilation behavior**:
  - When `resource-pack-variants.enabled` is `true` (default), for each namespace in `DefaultMessageCatalog`, compute the union of:
    - Directly loaded `LocaleRef`s in that namespace, AND
    - All Minecraft regional variants whose base language has at least one loaded locale in that namespace (using `overrides.<lang>` from `config.yml` if present, otherwise the built-in table).
  - For each target `LocaleRef`, collect the union of all keys across its same-language / fallback chain in that namespace, and resolve each key via `catalog.getTemplate(targetLocale, MessageKey.of(namespace, key))` (stopping before `defaultLocale`/`sourceLocale` if the key doesn't exist in that language, or resolving inline `<i18n:...>` against `targetLocale`).
- **Rationale**: Ensures `es_ve.json` and `es_ar.json` contain Spanish entries from `es-ES` plus any `es-AR` overrides, without duplicating YAML files or leaking `en-US` strings into `es_ar.json` when `es-ES` is missing a key (unless desired by Minecraft's own `en_us` fallback).
- **Alternatives considered**:
  - *Cloning `es_es.json` verbatim*: Would ignore partial `es-AR.yml` overrides.

### 3. `config.yml` Schema Additions
```yaml
locale:
  default: "en-US"
  item-mode: "SERVER_DEFAULT"
  fallbacks:
    es: "es-ES"
  resource-pack-variants:
    enabled: true
    overrides: {}
```
- `PluginConfig` parses `locale.fallbacks` into `Map<String, LocaleRef>` and `locale.resource-pack-variants` into a small config record (`enabled`, `Map<String, List<LocaleRef>> overrides`), updating `CroppyPlugin` on startup and `/croppy reload locales`.

## Risks / Trade-offs

- **[Risk] Resource pack zip size growth**: Emitting ~6–8 extra `.json` files per language increases zip size slightly. -> *Mitigation*: JSON language files are small plain text and compress heavily in `.zip`; admins can set `locale.resource-pack-variants.enabled: false` or restrict `overrides.<lang>` if needed.
- **[Risk] Lookup performance in `DefaultMessageCatalog`**: Scanning sibling locales on every miss could add overhead. -> *Mitigation*: `catalogs` per namespace typically has 2–10 entries, and `namespacesRef` is updated only on load/reload; we can precompute or iterate the small sorted `LocaleRef` keyset cleanly without synchronization overhead.
