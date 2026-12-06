## MODIFIED Requirements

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
