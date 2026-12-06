## ADDED Requirements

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

## MODIFIED Requirements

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
