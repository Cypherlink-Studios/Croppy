## ADDED Requirements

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
