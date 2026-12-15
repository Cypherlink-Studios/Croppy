# Spec Delta

## MODIFIED Requirements

### Requirement: Deterministic Locale Fallback Resolution
The system SHALL resolve requested translation keys using a deterministic per-key fallback order: requested client locale, base language, configured base-language fallback (from `locale.fallbacks.<lang>` in `config.yml`), deterministic same-language regional sibling within the namespace, configured server default locale (resolved from `locale.default` in `config.yml` with fallback to `messages.default-locale`), bundled source locale (`en-US`), and final safe missing-key token.

#### Scenario: Direct locale match
- **WHEN** a player with client locale `es-ES` triggers a message and `es-ES.yml` defines the corresponding key
- **THEN** the message is resolved using the `es-ES` translation template.

#### Scenario: Regional dialect fallback to base language
- **WHEN** a player with client locale `es-AR` triggers a message not defined in `es-AR` but present in `es`
- **THEN** the system falls back to and resolves the translation from `es`.

#### Scenario: Regional dialect fallback to configured base-language primary or same-language sibling
- **WHEN** a player with client locale `es-VE` triggers a message not defined in `es-VE` or `es`, and `es-ES` is registered in the namespace (or configured under `locale.fallbacks.es`)
- **THEN** the system falls back to and resolves the translation from `es-ES` before falling back to `locale.default` (`en-US`).

#### Scenario: Partial regional override with per-key inheritance
- **WHEN** a regional file `es-AR.yml` defines only a subset of translation keys and `es-ES.yml` defines the remaining keys
- **THEN** keys present in `es-AR` resolve from `es-AR`, and missing keys fall back per key to `es-ES` rather than jumping to `en-US`.

#### Scenario: Fallback to source locale
- **WHEN** a translation key is missing from the player's language, its same-language fallbacks, and server default locale
- **THEN** the system resolves the translation from the bundled `en-US` source catalog.

#### Scenario: Completely missing translation key
- **WHEN** a queried translation key does not exist in any locale or fallback catalog
- **THEN** the system returns a safe formatted token `<missing:key>` and logs a single diagnostic warning per session.

#### Scenario: Configured default locale resolution
- **WHEN** the plugin initializes or reloads localization settings
- **THEN** the server default locale is resolved from `locale.default` in `config.yml`, falling back to `messages.default-locale` if `locale.default` is not defined.

## ADDED Requirements

### Requirement: Resource Pack Regional Variant Expansion
When compiling companion resource pack language bundles, the system SHALL expand each active language into its official Minecraft client regional variants (from a built-in table overridable via `locale.resource-pack-variants` in `config.yml`) and merge per-key translations using the deterministic fallback chain so regional clients receive localized pack strings.

#### Scenario: Automatic Spanish variant generation in resource pack
- **WHEN** the companion resource pack language compiler runs with `es-ES` loaded and `locale.resource-pack-variants.enabled` set to `true`
- **THEN** the compiler generates `assets/<ns>/lang/es_es.json` as well as regional sibling files (`es_ar.json`, `es_cl.json`, `es_ec.json`, `es_mx.json`, `es_uy.json`, `es_ve.json`) containing the resolved Spanish translations.

#### Scenario: Partial regional override merged in resource pack
- **WHEN** `es-AR.yml` overrides a subset of keys and `es-ES.yml` provides the rest
- **THEN** the generated `es_ar.json` contains the overridden `es-AR` values for those keys and inherits the `es-ES` values for all remaining keys.

#### Scenario: Resource pack variant expansion disabled or overridden
- **WHEN** `locale.resource-pack-variants.enabled` is `false` or `locale.resource-pack-variants.overrides.<lang>` specifies a custom variant list in `config.yml`
- **THEN** the compiler either emits only directly loaded locales (when disabled) or uses the configured override variant list for that base language.
