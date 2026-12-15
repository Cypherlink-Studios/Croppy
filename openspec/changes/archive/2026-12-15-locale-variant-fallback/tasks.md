# Tasks

## 1. Core Hybrid Fallback Resolution (`croppy-core`)

- [x] 1.1 Add configurable `languageFallbacks` (`Map<String, LocaleRef>`) support and same-language sibling resolution to `DefaultMessageCatalog.getTemplate(...)` (exact -> base language -> configured fallback -> deterministic same-language sibling -> `defaultLocale` -> `sourceLocale`) and verify with `.\gradlew.bat :croppy-core:test`.
- [x] 1.2 Add unit tests in `DefaultMessageCatalogTest` covering `es-VE -> es-ES`, partial `es-AR` override inheriting remaining keys from `es-ES`, `locale.fallbacks` disambiguation between `es-ES` and `es-MX`, and addon namespace isolation; verify all pass with `.\gradlew.bat :croppy-core:test`.

## 2. Configuration & Wiring (`croppy-paper`)

- [x] 2.1 Add `locale.fallbacks` and `locale.resource-pack-variants` (`enabled`, `overrides`) defaults to `croppy-paper/src/main/resources/config.yml`, parse them in `PluginConfig`, and add unit tests in `PluginConfigTest` verifying defaults, fallback parsing, and override parsing (`.\gradlew.bat :croppy-paper:test --tests "*PluginConfigTest"`).
- [x] 2.2 Wire `PluginConfig` language fallbacks into `DefaultMessageCatalog` in `CroppyPlugin` on startup and locale reload, and pass `resource-pack-variants` settings to `ResourcePackLangCompiler` in `PaperResourcePackService`.

## 3. Resource Pack Regional Variant Expansion (`croppy-paper`)

- [x] 3.1 Add the built-in official Minecraft client locale variant table (covering `es`, `en`, `pt`, `fr`, `de`, `zh`, etc.) and update `ResourcePackLangCompiler.compile(...)` to expand active languages into regional `assets/<ns>/lang/<mc_locale>.json` files with per-key fallback merging and `config.yml` `enabled`/`overrides` support.
- [x] 3.2 Add unit tests in `ResourcePackLangCompilerTest` verifying `es-ES` expands to `es_ar.json`, `es_ve.json`, `es_uy.json`, `es_ec.json`, `es_mx.json`, `es_cl.json`, partial `es-AR` overrides merge on top of `es-ES`, and `enabled: false` / custom `overrides` behave as specified (`.\gradlew.bat :croppy-paper:test --tests "*ResourcePackLangCompilerTest"`).

## 4. End-to-End Verification

- [x] 4.1 Run full test suite (`.\gradlew.bat test`) and OpenSpec validation (`openspec validate --all`) to confirm zero failures and valid specs.
