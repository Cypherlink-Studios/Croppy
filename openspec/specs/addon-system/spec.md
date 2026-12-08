# addon-system Specification

## Purpose
Provides a decoupled, extensible addon architecture for Croppy, supporting declarative content packs, Java code addons with DAG ClassLoader graphs, and safe hot-swapping lifecycle management.

## Requirements

### Requirement: Addon Manifest Specification
The system SHALL discover and parse `addon.yml` manifest files located in JAR archives or directories within `plugins/Croppy/addons/`, validating mandatory attributes (`id`, `name`, `version`, `namespace`) and optional attributes (`main`, `author`, `dependencies`, `softDependencies`).

#### Scenario: Valid declarative content pack manifest
- **WHEN** an addon directory or JAR without a `main` class attribute contains a valid `addon.yml`
- **THEN** the system registers the addon as a declarative content pack with state `LOADED`

#### Scenario: Valid Java code addon manifest
- **WHEN** an addon JAR declares an existing class implementing `CroppyAddon` in the `main` attribute
- **THEN** the system registers the addon as a code addon with state `LOADED` and maps its entrypoint

#### Scenario: Missing mandatory manifest fields
- **WHEN** an addon manifest omits `id`, `name`, `version`, or `namespace`
- **THEN** the system rejects the addon, logs a validation failure, and leaves the addon in state `ON_DISK`

### Requirement: Addon Dependency Resolution and DAG Validation
The system SHALL validate inter-addon dependencies using Kahn's topological sort algorithm, establishing deterministic initialization and teardown orders while rejecting circular dependencies.

#### Scenario: Acyclic dependency chain resolution
- **WHEN** Addon C depends on Addon B, and Addon B depends on Addon A
- **THEN** the system computes the enable order as [Addon A, Addon B, Addon C] and disable order as [Addon C, Addon B, Addon A]

#### Scenario: Circular dependency detection
- **WHEN** Addon A depends on Addon B and Addon B depends on Addon A
- **THEN** the system fails validation, refuses to load both addons, and logs the circular cycle in console

#### Scenario: Missing required dependency
- **WHEN** an addon declares a required dependency that is absent from `plugins/Croppy/addons/`
- **THEN** the system marks the addon as unsatisfied, prevents state transition to `LOADED`, and logs missing dependency details

### Requirement: ClassLoader Graph with Horizontal Delegation
The system SHALL instantiate an `AddonClassLoader` for each Java code addon that delegates class searches to declared dependency classloaders before falling back to Croppy's parent classloader.

#### Scenario: Resolving classes across dependent addons
- **WHEN** Addon B references a public API class defined in Addon A and declares Addon A as a dependency
- **THEN** Addon B's `AddonClassLoader` successfully resolves and links the class from Addon A's classloader

#### Scenario: Class isolation between independent addons
- **WHEN** Addon C attempts to load an internal class from Addon A without declaring Addon A as a dependency
- **THEN** Addon C's `AddonClassLoader` throws `ClassNotFoundException` preserving namespace isolation

### Requirement: Scoped and Tracked Execution Context
The system SHALL provide each enabled addon with an isolated `AddonContext` tracking all domain registry keys (including species, items, item categories, crafting recipes, culinary recipes, recipe categories, processes, stations, menus, and interactions), Bukkit event listeners, scheduled tasks, growth modifiers, and a scoped logging bridge routing `AddonContext.getLogger()` JUL output and default `getCroppyLogger()` calls under the addon's scope tag.

#### Scenario: Scoped registration tracking
- **WHEN** an enabled addon registers custom items, item categories, crafting recipes, species definitions, menus, processes, stations, interactions, recipe categories, or Bukkit event listeners via its `AddonContext`
- **THEN** the system records ownership of those resources under the addon's unique identifier

#### Scenario: Managed async task execution
- **WHEN** an addon schedules asynchronous work through its `AddonContext`
- **THEN** the tasks execute within a managed thread executor monitored for orderly shutdown

#### Scenario: Backwards-compatible JUL addon logging bridge
- **WHEN** a code addon logs messages through `AddonContext.getLogger()` (`java.util.logging.Logger`)
- **THEN** log records are forwarded to the host `CroppyLogger` scoped under `Addon:<id>` on the `ADDON` channel while respecting active log levels and formatting

#### Scenario: Direct CroppyLogger access on AddonContext
- **WHEN** a code addon invokes `AddonContext.getCroppyLogger()`
- **THEN** the system returns the scoped `CroppyLogger` instance (or a JUL-backed adapter if a test context omits an explicit override) without breaking existing `AddonContext` implementations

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

### Requirement: Addon Configuration and Settings Persistence
The system SHALL provide each enabled addon with access to an isolated `AddonConfig` mapped to its dedicated data folder at `plugins/Croppy/addons/<addon-id>/config.yml` (or the addon root directory for directory addons), supporting default resource extraction, typed value queries, runtime modification, and reloading.

#### Scenario: Extracting bundled default configuration
- **WHEN** an addon invokes `saveDefaultConfig()` and `config.yml` does not exist on disk
- **THEN** the system extracts the bundled `config.yml` from the addon archive to its designated data folder without overwriting existing files

#### Scenario: Reading typed configuration values
- **WHEN** an addon queries `AddonConfig` for string, integer, boolean, double, list, or nested section values
- **THEN** the system returns the configured value or the provided fallback default value if the key is missing

#### Scenario: Dynamic configuration reloading
- **WHEN** an administrator or addon triggers `reloadConfig()`
- **THEN** the system re-reads `config.yml` from disk, updating in-memory configuration state without restarting the server or addon

#### Scenario: Saving in-memory configuration modifications
- **WHEN** an addon modifies a configuration key and calls `saveConfig()`
- **THEN** the system persists the updated configuration to `config.yml` on disk

### Requirement: Addon Path Ownership and Collision Prevention
The system SHALL track filesystem paths for all discovered addon roots and data folders, rejecting duplicate addon identifiers and preventing cross-occupancy collisions between compiled JAR addons and directory addons.

#### Scenario: Duplicate addon identifier detection
- **WHEN** two addon archives or directories declare identical `id` values in their `addon.yml` manifests
- **THEN** the system rejects registration of the colliding addon, logs a severe collision error, and leaves the duplicate in an uninitialized state

#### Scenario: JAR addon colliding with occupied directory addon path
- **WHEN** a compiled JAR addon targets a data folder path that is already occupied as the root directory of a distinct directory addon
- **THEN** the system halts initialization of the JAR addon with a descriptive fail-fast error, preventing file overwrite or data corruption

#### Scenario: Directory addon binding root directory as data folder
- **WHEN** an addon is installed as an unpacked directory in `plugins/Croppy/addons/<folder-name>/`
- **THEN** the system binds that exact root directory as the addon's `dataFolder` and reads `config.yml` directly from its root

### Requirement: Addon Declarative Menu Discovery
The system SHALL discover, parse, and validate `menus/*.yml` definition files from addon directories and JAR archives during addon enabling, registering them into `MenuRegistry` under their namespaced keys.

#### Scenario: Load menu definition from addon directory
- **WHEN** an enabled addon directory contains a valid YAML file in its `menus/` subdirectory
- **THEN** the system parses the menu pattern and slot definitions and registers the `MenuDefinition` in the global `MenuRegistry`

#### Scenario: Load menu definition from addon JAR archive
- **WHEN** an enabled addon JAR archive contains a valid `menus/*.yml` entry
- **THEN** the system extracts, parses, and registers the `MenuDefinition` in `MenuRegistry` under its namespaced key

#### Scenario: Skip invalid menu configuration gracefully
- **WHEN** an addon's menu YAML file contains syntax errors or invalid row pattern lengths
- **THEN** the system logs a warning detailing the failure and continues loading remaining addon resources without crashing

### Requirement: Addon Declarative Interaction Discovery
The system SHALL discover, parse, and validate `interactions/*.yml` and nested YAML files from addon directories and JAR archives during addon enabling, registering them into `InteractionRegistry` under their namespaced keys.

#### Scenario: Load interaction definition from addon directory
- **WHEN** an enabled addon directory contains a valid YAML file in its `interactions/` subdirectory or nested paths
- **THEN** the system parses the interaction definition using `YamlInteractionLoader` and registers the `InteractionDefinition` in the global `InteractionRegistry` and tracks its key in `PaperAddonContext`

#### Scenario: Load interaction definition from addon JAR archive
- **WHEN** an enabled addon JAR archive contains a valid `interactions/*.yml` or nested YAML entry
- **THEN** the system extracts, parses, registers the `InteractionDefinition` in `InteractionRegistry`, and tracks its key in `PaperAddonContext`

#### Scenario: Skip invalid interaction configuration gracefully
- **WHEN** an addon's interaction YAML file contains syntax errors or missing mandatory identifiers
- **THEN** the system logs a warning detailing the failure and continues loading remaining addon resources without crashing

### Requirement: Addon Declarative Crafting Recipe Discovery
The system SHALL discover, parse, and validate `crafting/*.yml` and nested YAML files from addon directories and JAR archives during addon enabling, registering them into `CraftingRecipeRegistry` under their namespaced keys.

#### Scenario: Load crafting recipes from addon directory
- **WHEN** an enabled addon directory contains a valid YAML file in its `crafting/` subdirectory or nested paths
- **THEN** the system parses the crafting recipe using `YamlCraftingRecipeLoader`, registers it in `CraftingRecipeRegistry`, registers the Bukkit recipe, and tracks its key in `PaperAddonContext`

#### Scenario: Load crafting recipes from addon JAR archive
- **WHEN** an enabled addon JAR archive contains a valid `crafting/*.yml` or nested YAML entry
- **THEN** the system extracts, parses, registers the recipe in `CraftingRecipeRegistry`, registers the Bukkit recipe, and tracks its key in `PaperAddonContext`

#### Scenario: Skip invalid crafting recipe configuration gracefully
- **WHEN** an addon's crafting recipe YAML file contains syntax errors or missing mandatory identifiers
- **THEN** the system logs a warning detailing the failure and continues loading remaining addon resources without crashing

### Requirement: Consolidated Addon Lifecycle Reporting
The system SHALL summarize discovered, enabled, and failed addons during startup and addon reload under the addon lifecycle phase while routing per-asset and per-definition addon loading details to `DEBUG`.

#### Scenario: Summarizing enabled addons at startup
- **WHEN** `PaperAddonManager` enables discovered directory or JAR addons during plugin startup or addon reload
- **THEN** the lifecycle report displays a consolidated status entry per addon (including ID, version, type, and load duration) without spamming individual YAML definition `INFO` lines

### Requirement: Hard Addon Reload and Rediscovery
The system SHALL support hard-reloading an individual addon or all addons by unloading target addons and any active transitive dependents in reverse topological order, safely refreshing addon manifests and paths from `plugins/Croppy/addons/` without duplicate-ID collisions, and re-enabling them in topological dependency order.

#### Scenario: Hard-reloading an independent addon
- **WHEN** an administrator triggers a hard reload on an enabled addon with no active dependents
- **THEN** the system unloads the addon (closing its classloader and purging its tracked resources), re-reads its manifest and archive from disk, and re-enables it cleanly

#### Scenario: Hard-reloading an addon with active dependents
- **WHEN** Addon B declares a dependency or soft dependency on Addon A and both are active, and an administrator triggers a hard reload on Addon A
- **THEN** the system unloads Addon B before unloading Addon A, refreshes from disk, and re-enables Addon A before Addon B

#### Scenario: Rediscovering updated or removed addons without duplicate errors
- **WHEN** the addon manager re-scans `plugins/Croppy/addons/` after unloading an addon whose manifest version changed or whose archive was removed from disk
- **THEN** the system updates the discovered metadata for the refreshed addon or removes stale entries for missing archives without logging false duplicate-ID errors

### Requirement: Addon Registry Ownership Preservation Across Core Reload
The system SHALL allow the host plugin to identify registry keys owned by enabled addons so that reloading host definitions purges only host-owned entries while preserving all active addon registrations.

#### Scenario: Querying addon-owned keys during core reload
- **WHEN** the host plugin reloads core definitions while addons are enabled
- **THEN** registry entries tracked by any enabled addon's `AddonContext` are preserved intact across species, items, item categories, crafting recipes, culinary recipes, recipe categories, menus, stations, processes, and interactions

### Requirement: Addon Consumable and Status Effect Registration
The system SHALL expose `ConsumeEffectRegistry`, `StatusEffectRegistry`, and `PlayerEffectService` on `AddonContext` and track all addon-registered consume effect handler keys and custom status effect keys under the owning addon's identifier.

#### Scenario: Track addon-registered consume and status effects
- **WHEN** an enabled addon registers a custom consume effect handler or custom status effect via its `AddonContext` registries
- **THEN** the system records ownership of those keys under the addon's unique identifier and preserves them across core reloads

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
The system SHALL support granular extraction configuration under `addons.extraction` in `config.yml` covering all 13 addon resource categories (`config`, `locales`, `assets`, `crafting`, `crops`, `glyphs`, `interactions`, `items`, `menus`, `paintings`, `processes`, `recipes`, `stations`) plus per-addon `overrides`, extracting bundled JAR entries non-destructively when enabled and giving disk files in `plugins/Croppy/addons/<id>/<category>/` precedence over bundled JAR entries during loading.

#### Scenario: Default granular extraction policy
- **WHEN** Croppy starts with default `config.yml` settings
- **THEN** `addons.extraction.config` defaults to `true`, and `locales`, `assets`, `crafting`, `crops`, `glyphs`, `interactions`, `items`, `menus`, `paintings`, `processes`, `recipes`, and `stations` default to `false`.

#### Scenario: Extracting an enabled category without overwriting admin edits
- **WHEN** `addons.extraction.locales` (or a per-addon override `addons.extraction.overrides.<addon-id>.locales`) is `true` for a JAR addon
- **THEN** the system extracts bundled `locales/*` files to `plugins/Croppy/addons/<addon-id>/locales/` only when each target file does not already exist on disk.

#### Scenario: Disk-override precedence for extracted YAML definitions
- **WHEN** a JAR addon has a bundled `items/tools/knife.yml` and an administrator places or edits `plugins/Croppy/addons/<addon-id>/items/tools/knife.yml` on disk
- **THEN** `PaperAddonManager` loads the disk version instead of the bundled JAR entry (and also loads any additional YAML files added to disk), while continuing to load untouched entries from the JAR.

#### Scenario: Directory addon skips redundant extraction
- **WHEN** an addon is installed as an unpacked directory under `plugins/Croppy/addons/<folder>/`
- **THEN** the extraction step is a no-op and all resource categories load directly from the addon root directory.

#### Scenario: Extracting addon paintings non-destructively
- **WHEN** `addons.extraction.paintings` (or `addons.extraction.overrides.<addon-id>.paintings`) is `true` for a JAR addon
- **THEN** bundled `paintings/*` files are extracted to `plugins/Croppy/addons/<addon-id>/paintings/` only when each target file does not already exist on disk.

#### Scenario: Extracting addon glyphs non-destructively
- **WHEN** `addons.extraction.glyphs` (or `addons.extraction.overrides.<addon-id>.glyphs`) is `true` for a JAR addon
- **THEN** bundled `glyphs/*` files are extracted to `plugins/Croppy/addons/<addon-id>/glyphs/` only when each target file does not already exist on disk.

### Requirement: Locale-Aware Dynamic Addon SPIs
The system SHALL provide backwards-compatible `LocaleRef`-aware default overloads on `ItemMetadataContributor` (`formatLore(StoredItem, LocaleRef)` and `resolveDisplayName(StoredItem, LocaleRef)`) and `CustomStatusEffect` (`getDisplayName(LocaleRef)`), and SHALL resolve explicit `<i18n:...>` tags in feedback strings returned by `StationActionContributor.execute`.

#### Scenario: Locale-aware item metadata formatting
- **WHEN** `ItemFactory` builds an item stack with a registered `ItemMetadataContributor`
- **THEN** `ItemFactory` invokes `resolveDisplayName(stored, targetLocale)` and `formatLore(stored, targetLocale)`, which default seamlessly to the legacy parameterless methods for existing contributors.

#### Scenario: Locale-aware custom status effect display name
- **WHEN** the HUD or player feedback renders an active `CustomStatusEffect` for a player
- **THEN** the system resolves `content.effect.<val>.name` override or invokes `effect.getDisplayName(playerLocale)`, falling back cleanly to `effect.getDisplayName()`.

### Requirement: Addon Declarative Painting Discovery and Bootstrap Registration
The system SHALL discover `paintings/*.yml` (and nested YAML) definitions from enabled/valid addons in `plugins/Croppy/addons/` (both JAR/ZIP archives and unpacked directories) during plugin bootstrap, resolving disk overrides in `plugins/Croppy/addons/<id>/paintings/` on top of bundled archive definitions and registering ownership in `PaintingRegistry` / `AddonContext.getPaintingRegistry()` at startup.

#### Scenario: Discovering painting definitions from a JAR addon at bootstrap
- **WHEN** a JAR addon under `plugins/Croppy/addons/` declares `namespace: "winery"` and bundles `paintings/cellar_portrait.yml`
- **THEN** the bootstrap painting scanner parses the definition under default namespace `winery`, registers the painting variant in `RegistryKey.PAINTING_VARIANT`, and exposes its ownership on `AddonContext.getPaintingRegistry()` once the addon enables

#### Scenario: Disk-override precedence for addon painting definitions
- **WHEN** a JAR addon bundles `paintings/cellar_portrait.yml` and an administrator places `plugins/Croppy/addons/<id>/paintings/cellar_portrait.yml` on disk
- **THEN** the bootstrap scanner loads the disk file instead of the bundled JAR entry (and includes any additional disk YAML files)

#### Scenario: Namespace protection on addon painting keys
- **WHEN** an addon declares a painting `id` using another addon's or `croppy` core's reserved namespace without owning that namespace
- **THEN** the system rejects or warns according to addon namespace rules and prevents unauthorized cross-namespace painting overrides

#### Scenario: Restart-required warning on addon painting reload
- **WHEN** an administrator runs `/croppy addon reload` after modifying `paintings/*.yml` inside an addon
- **THEN** the addon manager completes hot-reloading mutable addon resources while logging a warning that updated painting variants take effect only after a server restart

### Requirement: Addon Declarative Glyph Discovery and Lifecycle Tracking
The system SHALL discover, parse, and validate `glyphs/*.yml` (and nested YAML files) from enabled addon JAR archives and directories with disk-override precedence, expose `AddonContext.getGlyphRegistry()`, track all addon-owned glyph keys, preserve them across core reloads, and unregister them during Phase 4 of addon decommissioning.

#### Scenario: Discovering glyph definitions from an addon JAR with disk overrides
- **WHEN** an enabled addon with namespace `winery` bundles `glyphs/icons.yml` and optionally has an override at `plugins/Croppy/addons/<id>/glyphs/icons.yml`
- **THEN** `PaperAddonManager` loads the disk override in preference to the bundled entry, registers parsed glyphs into `GlyphRegistry` under default namespace `winery`, and tracks ownership in `PaperAddonContext`

#### Scenario: Preserving addon glyphs across core reload and purging on disable
- **WHEN** core reloads definitions while an addon is enabled, and later the addon is disabled or unloaded
- **THEN** addon-owned glyphs remain intact after core reload and are cleanly unregistered from `GlyphRegistry` during `AddonDecommissioner` Phase 4

#### Scenario: Skipping malformed addon glyph files gracefully
- **WHEN** an addon contains a glyph YAML file with syntax errors or invalid `ascent > height` values
- **THEN** the system logs a descriptive warning and continues loading remaining addon resources without crashing

### Requirement: Addon Declarative Guide Discovery and Lifecycle Tracking
The system SHALL support granular extraction category `addons.extraction.guides` (`AddonResourceCategory.GUIDES`, defaulting to `false`), discover and load `guides/*.yml` (and nested YAML files) from enabled addon JAR archives and directories with disk-override precedence, expose `AddonContext.getGuideRegistry()`, preserve addon-owned guides across core reloads, and unregister them during Phase 4 of addon decommissioning.

#### Scenario: Discovering guide definitions from an addon JAR with disk overrides
- **WHEN** an enabled addon with namespace `winery` bundles `guides/fermentation.yml` and optionally has a disk override at `plugins/Croppy/addons/<id>/guides/fermentation.yml`
- **THEN** `PaperAddonManager` loads the disk override in preference to the bundled entry, registers parsed guides into `GuideRegistry` under default namespace `winery`, and tracks ownership in `PaperAddonContext`

#### Scenario: Extracting addon guides non-destructively
- **WHEN** `addons.extraction.guides` (or a per-addon override `addons.extraction.overrides.<addon-id>.guides`) is `true` for a JAR addon
- **THEN** bundled `guides/*` files are extracted to `plugins/Croppy/addons/<addon-id>/guides/` only when each target file does not already exist on disk

#### Scenario: Preserving addon guides across core reload and purging on disable
- **WHEN** core reloads definitions while an addon is enabled, and later the addon is disabled or unloaded
- **THEN** addon-owned guides survive core reload intact and are cleanly unregistered from `GuideRegistry` during `AddonDecommissioner` Phase 4

### Requirement: Addon Declarative Sound Discovery and Lifecycle Tracking
The system SHALL support granular extraction category `addons.extraction.sounds` (`AddonResourceCategory.SOUNDS`, defaulting to `false`), discover and load `sounds/*.yml` (and nested YAML files) from enabled addon JAR archives and directories with disk-override precedence, expose `AddonContext.getSoundRegistry()`, preserve addon-owned sound definitions across core reloads, and unregister them during Phase 4 of addon decommissioning.

#### Scenario: Discovering sound definitions from an addon JAR with disk overrides
- **WHEN** an enabled addon with namespace `winery` bundles `sounds/barrel.yml` and optionally has a disk override at `plugins/Croppy/addons/<id>/sounds/barrel.yml`
- **THEN** `PaperAddonManager` loads the disk override in preference to the bundled entry, registers parsed `SoundDefinition` entries into `SoundRegistry` under default namespace `winery`, and tracks ownership in `PaperAddonContext`

#### Scenario: Extracting addon sounds non-destructively
- **WHEN** `addons.extraction.sounds` (or a per-addon override `addons.extraction.overrides.<addon-id>.sounds`) is `true` for a JAR addon
- **THEN** bundled `sounds/*` files are extracted to `plugins/Croppy/addons/<addon-id>/sounds/` only when each target file does not already exist on disk

#### Scenario: Preserving addon sounds across core reload and purging on disable
- **WHEN** core reloads definitions while an addon is enabled, and later the addon is disabled or unloaded
- **THEN** addon-owned sound definitions survive core reload intact and are cleanly unregistered from `SoundRegistry` during `AddonDecommissioner` Phase 4

#### Scenario: Skipping malformed addon sound files gracefully
- **WHEN** an addon contains a sound YAML file with syntax errors or invalid volume/pitch bounds
- **THEN** the system logs a descriptive warning and continues loading remaining addon resources without crashing

### Requirement: Addon SoundService Access via AddonContext
The system SHALL expose `getSoundService()` on `AddonContext` returning `Optional<SoundService>` (defaulting to `Optional.empty()`), and `PaperAddonContext` SHALL return the active `SoundService` instance registered on the host plugin when available so Java addons can dispatch spatial and personal sounds through Croppy's fallback-aware sound engine without bypassing `SoundPlaybackMode`.

#### Scenario: Default AddonContext implementation without SoundService
- **WHEN** a test or minimal `AddonContext` implementation does not override `getSoundService()`
- **THEN** `context.getSoundService()` returns `Optional.empty()` without throwing

#### Scenario: PaperAddonContext with active SoundService
- **WHEN** an enabled Java addon calls `context.getSoundService()` on `PaperAddonContext`
- **THEN** it receives a present `Optional<SoundService>` backed by the host plugin's active `SoundService`
