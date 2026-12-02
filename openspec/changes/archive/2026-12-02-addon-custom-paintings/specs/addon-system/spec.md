# addon-system Delta Specification

## ADDED Requirements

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

## MODIFIED Requirements

### Requirement: Granular Addon Resource Extraction and Disk Overrides
The system SHALL support granular extraction configuration under `addons.extraction` in `config.yml` covering all 12 addon resource categories (`config`, `locales`, `assets`, `crafting`, `crops`, `interactions`, `items`, `menus`, `paintings`, `processes`, `recipes`, `stations`) plus per-addon `overrides`, extracting bundled JAR entries non-destructively when enabled and giving disk files in `plugins/Croppy/addons/<id>/<category>/` precedence over bundled JAR entries during loading.

#### Scenario: Default granular extraction policy
- **WHEN** Croppy starts with default `config.yml` settings
- **THEN** `addons.extraction.config` defaults to `true`, and `locales`, `assets`, `crafting`, `crops`, `interactions`, `items`, `menus`, `paintings`, `processes`, `recipes`, and `stations` default to `false`.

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
