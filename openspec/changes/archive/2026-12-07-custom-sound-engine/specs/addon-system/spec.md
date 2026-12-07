# Spec Delta

## ADDED Requirements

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
