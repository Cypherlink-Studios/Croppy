# Spec Delta: addon-system

## MODIFIED Requirements

### Requirement: Safe 5-Phase Decommissioning Protocol
The system SHALL execute a five-phase decommissioning protocol upon addon disable or unload, ensuring complete resource cleanup and Metaspace leak prevention.

#### Scenario: Disabling an active addon
- **WHEN** an administrator disables an active addon
- **THEN** the system executes `onDisable()`, unregisters all Bukkit listeners, terminates managed executor tasks, removes or deactivates its registry entries (including species, items, crafting recipes, recipes, recipe categories, processes, stations, menus, interactions, consume effect handlers, and custom status effects), purges its registered namespace from the active message catalog, purges active player status effects belonging to the removed definitions, unregisters Bukkit crafting recipes, and transitions the addon state to `LOADED`

#### Scenario: Unloading an addon completely
- **WHEN** an administrator unloads an addon
- **THEN** the system disables the addon if active, severs all classloader graph references, closes the `URLClassLoader`, and transitions the addon state to `ON_DISK`

#### Scenario: Handling active world crops for disabled addon species
- **WHEN** growth simulation ticks a crop in the world whose species belongs to a currently disabled addon
- **THEN** the system marks the crop dormant and skips the growth cycle without throwing exceptions or corrupting chunk state

## ADDED Requirements

### Requirement: Scoped Localization and Messaging Ports on AddonContext
The system SHALL expose namespace-scoped `getTranslations()` (`AddonTranslations`) and `getMessenger()` (`AddonMessenger`) ports on `AddonContext` with safe no-op default implementations so enabled addons can resolve localized templates and send formatted messages without depending on `croppy-paper`.

#### Scenario: Scoped localization and messaging access on AddonContext
- **WHEN** an enabled addon invokes `AddonContext.getTranslations()` or `AddonContext.getMessenger()`
- **THEN** the system returns services permanently scoped to the addon's declared `namespace`, while minimal test contexts inherit safe no-op default implementations without breaking existing code.

### Requirement: Addon Locale Discovery and Local Validation
The system SHALL discover and load `locales/*.yml` (and `.yaml`) files from addon JAR archives and directories during addon enabling, register them under the addon's isolated namespace using key-level disk-over-JAR merging, and execute local `LocaleValidator` checks without requiring any external translation service.

#### Scenario: Loading locales from a JAR addon with optional disk overrides
- **WHEN** a JAR addon containing `locales/en-US.yml` and `locales/es-ES.yml` is enabled and `plugins/Croppy/addons/<id>/locales/es-ES.yml` exists on disk
- **THEN** the system loads bundled JAR locales first, overlays disk entries per key, registers the merged catalog under `addon.namespace()`, and reports any missing secondary-locale keys as diagnostic warnings without aborting startup.

#### Scenario: Loading locales from a directory addon
- **WHEN** an unpacked directory addon contains `locales/en-US.yml` inside its root directory
- **THEN** the system parses and registers those translations under `addon.namespace()`.

### Requirement: Granular Addon Resource Extraction and Disk Overrides
The system SHALL support granular extraction configuration under `addons.extraction` in `config.yml` covering all 11 addon resource categories (`config`, `locales`, `assets`, `crafting`, `crops`, `interactions`, `items`, `menus`, `processes`, `recipes`, `stations`) plus per-addon `overrides`, extracting bundled JAR entries non-destructively when enabled and giving disk files in `plugins/Croppy/addons/<id>/<category>/` precedence over bundled JAR entries during loading.

#### Scenario: Default granular extraction policy
- **WHEN** Croppy starts with default `config.yml` settings
- **THEN** `addons.extraction.config` defaults to `true`, and `locales`, `assets`, `crafting`, `crops`, `interactions`, `items`, `menus`, `processes`, `recipes`, and `stations` default to `false`.

#### Scenario: Extracting an enabled category without overwriting admin edits
- **WHEN** `addons.extraction.locales` (or a per-addon override `addons.extraction.overrides.<addon-id>.locales`) is `true` for a JAR addon
- **THEN** the system extracts bundled `locales/*` files to `plugins/Croppy/addons/<addon-id>/locales/` only when each target file does not already exist on disk.

#### Scenario: Disk-override precedence for extracted YAML definitions
- **WHEN** a JAR addon has a bundled `items/tools/knife.yml` and an administrator places or edits `plugins/Croppy/addons/<addon-id>/items/tools/knife.yml` on disk
- **THEN** `PaperAddonManager` loads the disk version instead of the bundled JAR entry (and also loads any additional YAML files added to disk), while continuing to load untouched entries from the JAR.

#### Scenario: Directory addon skips redundant extraction
- **WHEN** an addon is installed as an unpacked directory under `plugins/Croppy/addons/<folder>/`
- **THEN** the extraction step is a no-op and all resource categories load directly from the addon root directory.

### Requirement: Locale-Aware Dynamic Addon SPIs
The system SHALL provide backwards-compatible `LocaleRef`-aware default overloads on `ItemMetadataContributor` (`formatLore(StoredItem, LocaleRef)` and `resolveDisplayName(StoredItem, LocaleRef)`) and `CustomStatusEffect` (`getDisplayName(LocaleRef)`), and SHALL resolve explicit `<i18n:...>` tags in feedback strings returned by `StationActionContributor.execute`.

#### Scenario: Locale-aware item metadata formatting
- **WHEN** `ItemFactory` builds an item stack with a registered `ItemMetadataContributor`
- **THEN** `ItemFactory` invokes `resolveDisplayName(stored, targetLocale)` and `formatLore(stored, targetLocale)`, which default seamlessly to the legacy parameterless methods for existing contributors.

#### Scenario: Locale-aware custom status effect display name
- **WHEN** the HUD or player feedback renders an active `CustomStatusEffect` for a player
- **THEN** the system resolves `content.effect.<val>.name` override or invokes `effect.getDisplayName(playerLocale)`, falling back cleanly to `effect.getDisplayName()`.
