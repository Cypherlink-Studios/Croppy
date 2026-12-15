# localization-system Specification

## Purpose
Provides a centralized, extensible internationalization and localization system that resolves localized MiniMessage text templates per player locale with deterministic fallbacks, automated resource validation, and Crowdin synchronization.

## Requirements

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

### Requirement: Dynamic Arguments and MiniMessage Rendering
The system SHALL render localized templates into Adventure Components using MiniMessage, inserting dynamic arguments while sanitizing untrusted inputs to prevent formatting tag injection.

#### Scenario: Format message with dynamic placeholders
- **WHEN** a message template containing `<player>` and `<amount>` is rendered with arguments
- **THEN** the resulting Component displays the substituted values with declared styling intact.

#### Scenario: Untrusted argument sanitization
- **WHEN** a dynamic argument contains MiniMessage formatting tags such as `<red>` or `<click:run_command:/op>`
- **THEN** the argument is escaped or inserted as plain text, preventing unauthorized tag parsing or formatting injection.

### Requirement: Content Definition Localization Overrides
The system SHALL support localized display names, lore lines, titles, and display formats for custom items, crop species, recipes, recipe categories, stations, process phases, menus, and custom status effects by resolving explicit `<i18n:key>` references first, then checking implicit namespace-scoped content translation keys, and finally falling back to native definition fields parsed as MiniMessage components.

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
- **THEN** the system returns a plain component containing a humanized display label derived from the category key's value segment.

#### Scenario: Localized station display name resolution
- **WHEN** resolving a station display name for a player via `PaperMessageService` and a translation key `content.station.<value>.name` exists in the station's namespace
- **THEN** the system returns the localized override deserialized as a MiniMessage component instead of the raw English `StationDefinition.displayName()`.

#### Scenario: Localized process phase display name resolution
- **WHEN** resolving a process phase display name for a player in the recipe detail menu
- **THEN** the system checks `content.process.<process_value>.phase.<phase_id>.name` in the process namespace, then explicit `<i18n:...>` or literal `phase.properties().get("name")`, and finally falls back to a humanized Title Case version of `phase.id()`.

#### Scenario: Localized compendium detail UI labels and enum names
- **WHEN** a player with locale `es-ES` opens the culinary compendium or recipe detail inspection menu
- **THEN** station proximity lines, temperature labels, ingredient inventory counts, phase step headers, `PhaseType` names, `FailurePolicy` names, filter button labels, and active category tags render in the player's locale from `locales/*.yml`.

### Requirement: Automated Locale Validation and Diagnostics
The system SHALL validate localization resource bundles during build execution and startup, comparing secondary locales against the source locale for missing keys, empty values, and structural syntax errors.

#### Scenario: Structural validation in test suite
- **WHEN** automated tests execute against the locale resource bundles
- **THEN** syntax errors, duplicate keys, or missing source keys immediately cause test failure.

#### Scenario: Incomplete secondary locale warning
- **WHEN** a secondary locale file lacks keys present in the source `en-US` locale
- **THEN** the validation system reports missing keys as diagnostic warnings without aborting startup.

### Requirement: Crowdin Synchronization Configuration
The system SHALL maintain a repository-level `crowdin.yml` configuration mapping source files to target translations for automated synchronization, operating without network connections at runtime.

#### Scenario: Crowdin configuration file validation
- **WHEN** Crowdin CLI or GitHub Actions inspects repository configuration
- **THEN** `crowdin.yml` specifies `en-US.yml` as source and maps target translations to `locales/%locale%.yml`.

#### Scenario: Runtime independence from external services
- **WHEN** the plugin starts or operates in a disconnected or air-gapped server environment
- **THEN** the plugin loads local locale files without attempting any network requests to Crowdin.

### Requirement: Channel-Aware Message Delivery and Prefix Enforcement
The system SHALL route all player-facing messages through channel-aware delivery methods where chat feedback messages prepend the localized `general.prefix`, while action bar notifications, titles, and subtitles omit the prefix. Translation resource templates SHALL NOT embed hardcoded plugin prefix strings within localized message values.

#### Scenario: Chat message delivery with prefix
- **WHEN** the system sends a feedback or status message to a player's chat channel
- **THEN** the message is prepended with the active `general.prefix` component resolved for the player's locale.

#### Scenario: Action bar notification without prefix
- **WHEN** the system sends a notification to a player's action bar (e.g. watering, fertilizing, or clearance warnings)
- **THEN** the message is rendered directly without prepending `general.prefix`.

#### Scenario: Screen title and subtitle delivery without prefix
- **WHEN** the system renders a title or subtitle for a player (e.g. recipe discovery fanfare)
- **THEN** the title components are localized using catalog keys and displayed without prepending `general.prefix`.

#### Scenario: Elimination of hardcoded prefixes in templates
- **WHEN** a translation resource file is loaded
- **THEN** translation keys (including `prompt.*`) contain only the core message body and styles without baked-in `[Croppy]` or prefix tokens.

### Requirement: Interactive MiniMessage Tagging and Visual Formatting Standards
The system SHALL format all localized messages and command outputs following standard visual styling conventions: errors SHALL use `<red>` ending with a period (`.`), successes SHALL use `<green>` ending with an exclamation mark (`!`), list headers SHALL follow `<gold><bold>=== <Title> (<count>) ===</bold></gold>`, and actionable commands or list items SHALL embed `<click>` and `<hover>` tags.

#### Scenario: Interactive command suggestion rendering
- **WHEN** a message references an executable command (e.g. `/croppy pack build` or `/croppy recipes`)
- **THEN** the rendered component contains `<click:run_command:...>` and `<hover:show_text:...>` allowing one-click execution from chat.

#### Scenario: Interactive prompt option rendering
- **WHEN** an interactive prompt presents an option (such as `'cancel'`)
- **THEN** the option embeds a click action and hover tooltip in the player's chat.

#### Scenario: Error message formatting standard
- **WHEN** an error or validation failure message is rendered
- **THEN** the text is styled in `<red>` and terminates with a single period (`.`).

#### Scenario: Success message formatting standard
- **WHEN** an action completes successfully
- **THEN** the text is styled in `<green>` and terminates with an exclamation mark (`!`), utilizing inverted opening exclamation marks (`¡`) in Spanish locales.

### Requirement: Cloud Command Framework Exception Localization
The system SHALL register an exception controller within the Cloud 2.0 command manager to intercept command execution failures (including unauthorized access, invalid command syntax, and argument parsing errors) and format them using `PaperMessageService` with `general.prefix`.

#### Scenario: Intercepting unauthorized command execution
- **WHEN** a player executes a command without the required permission node
- **THEN** the exception controller intercepts the failure and sends `general.no-permission` prepended with `general.prefix`.

#### Scenario: Intercepting invalid command syntax
- **WHEN** a player executes a `/croppy` command with invalid or unrecognized syntax
- **THEN** the exception controller sends a localized, prefixed message describing proper command usage.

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

### Requirement: Declarative Glyph and Pixel Shift Tag Rendering
The localization and menu rendering pipeline (`PaperMessageService` and `PaperMenuRenderer`) SHALL resolve `<glyph:ns:id>`, `<glyph:id>`, and `<shift:N>` tags during MiniMessage deserialization using the viewer's resource pack status and configured `resource-pack.glyph-mode`, without allowing untrusted dynamic arguments to inject glyph tags.

#### Scenario: Rendering glyph tags in localized messages per audience
- **WHEN** `PaperMessageService.render(audience, key, resolvers)` renders a localized template containing `<glyph:croppy:guide/watering>` for a player who has loaded the companion pack in `AUTO` mode
- **THEN** the rendered component embeds the `croppy:glyphs` font PUA glyph colored `NamedTextColor.WHITE`, whereas an audience without the pack (such as console or a player who declined) receives the glyph's `fallback` component

#### Scenario: Rendering glyph and shift tags in declarative menu titles and slot templates
- **WHEN** `PaperMenuRenderer` renders a menu title or item display name/lore containing `<shift:-8><glyph:croppy:menu_overlay>` for a viewing player
- **THEN** the renderer evaluates the viewing player's glyph eligibility and resolves both `<shift:...>` and `<glyph:...>` tags cleanly without tinting or italicizing the glyph

#### Scenario: Preventing glyph tag injection via untrusted dynamic placeholders
- **WHEN** an untrusted dynamic string argument containing `<glyph:croppy:guide/watering>` is passed via `Placeholder.unparsed(...)`
- **THEN** MiniMessage renders the literal string safely without resolving the injected glyph tag

### Requirement: Rule Action Message Localization
The system SHALL resolve explicit `<i18n:...>` references in declarative rule `SEND_MESSAGE` action payloads against the target player's locale and the rule's namespace before rendering MiniMessage components.

#### Scenario: Rule message rendered in player's Spanish locale
- **WHEN** a player with client locale `es-ES` triggers a station rule whose `SEND_MESSAGE` payload contains `<i18n:rule.thermal_burn.message>`
- **THEN** the player receives the localized Spanish message rendered as a MiniMessage component without raw `<i18n:...>` tokens.

#### Scenario: Rule message fallback for literal text
- **WHEN** a rule's `SEND_MESSAGE` payload contains plain MiniMessage text without `<i18n:...>` references
- **THEN** the system renders the literal MiniMessage text unchanged.

### Requirement: Viewer-Localized Thermal Zone Display Labels
The system SHALL resolve visual thermal zone placeholders (`{thermal.zone}` in station holograms and `{station.thermal_zone}` in station menus) to localized display labels per viewing player's locale while keeping raw enum values available for condition expressions.

#### Scenario: Spanish viewer sees localized thermal zone in station hologram
- **WHEN** a player with client locale `es-ES` views a heated station hologram displaying `{thermal.zone}`
- **THEN** the hologram displays the Spanish thermal zone label from the locale catalog instead of the raw English enum name.

#### Scenario: Rule and state conditions still evaluate raw thermal zone tokens
- **WHEN** a station state or rule expression compares the thermal zone against canonical enum names such as `BOILING` or `HOT`
- **THEN** condition evaluation uses the canonical enum identifier regardless of any player's client locale.

### Requirement: Localized Station Experimentation, Item Catalog, and Fallback Station Status UI
The system SHALL localize all player-facing experimentation feedback messages (including the referenced recipe display name), item catalog category names and active-filter lore, and default/fallback station GUI status indicators per player locale.

#### Scenario: Experimentation feedback in Spanish
- **WHEN** a Spanish-locale player attempts station experimentation with empty inputs, an unknown combination, an unlearnable recipe, or an already-known recipe
- **THEN** the system sends the corresponding localized Spanish feedback message, including the localized recipe name when applicable.

#### Scenario: Item catalog category tabs and filter hints in Spanish
- **WHEN** a Spanish-locale player opens the item catalog menu
- **THEN** category tab names, active filter labels, click hints, navigation buttons, and overview lore render in Spanish.

#### Scenario: Core declarative menus and process phases in Spanish
- **WHEN** a Spanish-locale player opens the default station menu, item catalog, culinary compendium, or recipe detail menu for core recipes
- **THEN** all menu button labels, lore lines, core station holograms, and core process phase names render in Spanish.

### Requirement: Translatable Painting Variant Titles and Authors
The system SHALL register custom painting variants with client-translatable title and author components (`painting.<namespace>.<value>.title` and `.author`) preserving fallback text and leading style, and SHALL compile `content.painting.<value>.title` and `.author` locale entries into the companion resource pack language bundles.

#### Scenario: Spanish client views custom painting tooltip with companion pack
- **WHEN** a player with client locale `es-ES` and the companion resource pack enabled inspects a custom painting variant
- **THEN** the client displays the Spanish painting title and author from the compiled resource pack language file.

#### Scenario: Client without companion pack sees styled fallback
- **WHEN** a player without the companion resource pack inspects a custom painting variant
- **THEN** the client displays the variant's styled fallback title and author without raw translation keys.

### Requirement: Native Adventure Translatable Components for Vanilla Ingredients
The system SHALL render vanilla Minecraft item and block display names in compendium menus (recipe cards, recipe detail ingredients/tools/byproducts, and 3x3 crafting grid ingredients) as Adventure `TranslatableComponent`s referencing the material's native translation key (`item.minecraft.*` / `block.minecraft.*`) with a humanized fallback, allowing Minecraft clients to localize vanilla items natively without duplicating vanilla translation tables.

#### Scenario: Vanilla ingredient rendered as native translatable component
- **WHEN** a compendium menu renders a vanilla ingredient such as `minecraft:egg` or `minecraft:oak_planks`
- **THEN** the display name component is a `TranslatableComponent` with key `item.minecraft.egg` or `block.minecraft.oak_planks` and a humanized plain-text fallback so the client translates it into the player's language automatically.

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
