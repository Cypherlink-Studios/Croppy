# Spec Delta: localization-system

## MODIFIED Requirements

### Requirement: Message Catalog and YAML Resource Loading
The system SHALL parse hierarchical YAML locale resource files (including scalar strings, multiline blocks, and YAML string lists) from disk or bundled JAR resources into flattened dot-delimited translation keys stored within an in-memory, thread-safe, namespace-isolated message catalog.

#### Scenario: Successful locale loading
- **WHEN** the plugin initializes or reloads localization resources
- **THEN** YAML files in the `locales/` directory are parsed, flattened into key-value pairs, and registered in the active `croppy` namespace of the message catalog without discarding enabled addon namespaces.

#### Scenario: YAML list template flattening and retrieval
- **WHEN** a locale YAML file defines a key whose value is a YAML list of strings (such as item lore or multiline hologram lines)
- **THEN** the loader flattens the list by joining lines with `\n` for scalar template lookup and exposes the ordered lines via `getTemplateList`.

#### Scenario: Malformed YAML handling
- **WHEN** a locale YAML file contains syntax errors or invalid mapping structures
- **THEN** the system logs a diagnostic error identifying the offending file and line, skips the corrupted file, and preserves previously loaded catalogs.

### Requirement: Content Definition Localization Overrides
The system SHALL support localized display names, lore lines, titles, and display formats for custom items, crop species, recipes, recipe categories, stations, menus, and custom status effects by resolving explicit `<i18n:key>` references first, then checking implicit namespace-scoped content translation keys, and finally falling back to native definition fields parsed as MiniMessage components.

#### Scenario: Explicit i18n tag resolution in declarative content
- **WHEN** a declarative YAML field contains `<i18n:menu.coffee_grinder.title>` (full value or inline within MiniMessage text) in an addon with namespace `croppy_coffee`
- **THEN** the system resolves `croppy_coffee:menu.coffee_grinder.title` for the target locale before placeholder substitution and MiniMessage rendering.

#### Scenario: Explicit cross-namespace read-only i18n tag resolution
- **WHEN** a declarative YAML field explicitly specifies `<i18n:croppy:general.cancel>`
- **THEN** the system resolves `general.cancel` from the `croppy` namespace without mutating or leaking across addon namespaces.

#### Scenario: Localized item name resolution
- **WHEN** generating an item stack or GUI element for a target locale and a translation key `content.item.<value>.name` in the item's namespace (or `content.item.<namespace>.<value>.name` in `croppy`) exists
- **THEN** the item displays the localized name instead of the default display name from its item definition YAML.

#### Scenario: Fallback to definition default name
- **WHEN** no explicit `<i18n:...>` reference or content localization override exists for the target locale
- **THEN** the item retains its default display name as declared in the content YAML file.

#### Scenario: Localized recipe category name resolution
- **WHEN** resolving a registered recipe category display name for a player and a translation override exists for their locale
- **THEN** the system returns the localized override deserialized as a MiniMessage component.

#### Scenario: Fallback to registered recipe category display name
- **WHEN** no content translation override exists for a registered recipe category
- **THEN** the system deserializes the category's registered MiniMessage display name into an Adventure component so nested tags render cleanly inside message templates.

#### Scenario: Fallback for unregistered recipe category key
- **WHEN** resolving a category key that is missing from the category registry and has no translation override
- **THEN** the system returns a plain component containing the category key's value segment.

## ADDED Requirements

### Requirement: Multi-Namespace Isolation and Key-Level Addon Merging
The system SHALL maintain an isolated translation namespace per enabled addon alongside the core `croppy` namespace, merging bundled addon JAR locales with disk override files (`plugins/Croppy/addons/<id>/locales/*.yml`) on a key-by-key basis while preventing any addon from writing into `croppy` or another addon's namespace.

#### Scenario: Key-level disk override over JAR bundle
- **WHEN** an addon JAR bundles `en-US.yml` with keys `a` and `b`, and `plugins/Croppy/addons/<id>/locales/en-US.yml` overrides only key `a`
- **THEN** the catalog resolves key `a` from disk and key `b` from the bundled JAR without producing a missing-key token for `b`.

#### Scenario: Strict namespace isolation
- **WHEN** Addon A (`namespace: alpha`) looks up or registers a local key `status.ready` and Addon B (`namespace: beta`) defines `status.ready`
- **THEN** Addon A resolves only `alpha:status.ready` and never reads or overwrites `beta:status.ready` or `croppy:*`.

#### Scenario: Namespace cleanup on addon teardown
- **WHEN** an enabled addon is disabled or unloaded
- **THEN** its entire namespace bucket is removed from the active message catalog while leaving `croppy` and other enabled addons intact.

### Requirement: Pure-Java Addon Localization and Messaging Ports
The system SHALL expose pure-Java `AddonTranslations` and `AddonMessenger` contracts in `croppy-api` supporting `MessageRecipient` (`player(UUID)` and `console()`) and `PrefixMode` (`ADDON_OR_CORE`, `CORE`, `NONE`) so Java addons can resolve localized templates and send formatted chat, action bar, and title messages without depending on `croppy-paper` or stacking duplicate prefixes.

#### Scenario: Addon prefixed chat using own prefix without duplication
- **WHEN** an addon defines `general.prefix` in its own namespace and calls `AddonMessenger.sendPrefixed(MessageRecipient.player(uuid), "command.success")`
- **THEN** the player receives the localized message prepended only with the addon's `general.prefix`, never with both Croppy's and the addon's prefixes.

#### Scenario: Addon prefixed chat falling back to core prefix
- **WHEN** an addon does not define `general.prefix` in its own namespace and calls `AddonMessenger.sendPrefixed(MessageRecipient.console(), "command.success")` with default `PrefixMode.ADDON_OR_CORE`
- **THEN** the console receives the localized message prepended with Croppy's `general.prefix`.

#### Scenario: Sending unprefixed action bar and title from an addon
- **WHEN** an addon invokes `AddonMessenger.sendActionBar` or `AddonMessenger.sendTitle` for an online player
- **THEN** the player receives the localized MiniMessage component rendered in their client locale without any chat prefix and with dynamic arguments sanitized against MiniMessage injection.

### Requirement: Configurable Dual Item Localization Modes
The system SHALL support a configurable `locale.item-mode` setting in `config.yml` with values `SERVER_DEFAULT` (default) and `HYBRID_RESOURCE_PACK`, guaranteeing deterministic item metadata so custom items always stack identically across players with different client locales.

#### Scenario: Building items in SERVER_DEFAULT mode
- **WHEN** `locale.item-mode` is `SERVER_DEFAULT` and `ItemFactory` creates an item stack
- **THEN** item display name, lore, and `ItemMetadataContributor` dynamic metadata are resolved using the server's configured `locale.default` with full MiniMessage styling preserved.

#### Scenario: Building items in HYBRID_RESOURCE_PACK mode with smart style compilation
- **WHEN** `locale.item-mode` is `HYBRID_RESOURCE_PACK` and `ItemFactory` creates an item stack whose localized template uses uniform or discrete styles
- **THEN** the item uses `Component.translatable` referencing the compiled `<namespace>.<key>` resource pack translation key with the server-default plain text fallback and extracted Adventure `Style`, enabling native client-side translation while keeping stack metadata identical across all players.

#### Scenario: Safe gradient degradation in HYBRID_RESOURCE_PACK mode
- **WHEN** `locale.item-mode` is `HYBRID_RESOURCE_PACK` and an item translation template contains per-character tags such as `<gradient:...>` or `<rainbow>`
- **THEN** the compiler applies the leading color style on the `TranslatableComponent` (or falls back safely to `SERVER_DEFAULT` if non-decomposable) without failing item creation or leaking raw MiniMessage tags to the client.

### Requirement: Per-Player Menu and Per-Viewer Station Hologram Localization
The system SHALL render `PaperMenuRenderer` titles, slot item templates, conditional states, and `SEND_MESSAGE` actions using the viewing player's locale, and SHALL render PacketEvents station holograms (`PacketStationDisplay`) server-side per viewer locale with full MiniMessage support.

#### Scenario: Rendering a localized station menu per player
- **WHEN** two players with client locales `en-US` and `es-ES` open the same declarative station menu containing `<i18n:...>` references or implicit overrides
- **THEN** each player sees the menu title, button labels, and conditional status lore rendered in their own client locale.

#### Scenario: Rendering per-viewer station holograms via PacketEvents
- **WHEN** two players with client locales `en-US` and `es-ES` stand near a station whose `text_display.format` uses `<i18n:...>` or an implicit `content.station.<val>.hologram` override
- **THEN** PacketEvents sends each viewer a hologram rendered in their own client locale preserving full MiniMessage styling and gradients without depending on the companion resource pack.

### Requirement: Lightweight Localization Reload Command
The system SHALL provide a `/croppy reload locales` subcommand that reloads `locale.default`, `locale.item-mode`, core `plugins/Croppy/locales/*.yml`, and all active addon locale catalogs from disk and JAR bundles without unloading addon ClassLoaders or restarting running station processes.

#### Scenario: Reloading locales without interrupting active addons
- **WHEN** an administrator executes `/croppy reload locales` after editing a locale file in `plugins/Croppy/addons/<id>/locales/`
- **THEN** the system atomically refreshes core and enabled addon message catalogs, runs local `LocaleValidator` diagnostics, refreshes active station hologram caches, and preserves all running addon instances and station processes.
