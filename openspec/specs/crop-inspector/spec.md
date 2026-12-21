# crop-inspector Specification

## Purpose

Defines the crop inspection status card presented to players and administrators when inspecting a planted crop, ensuring accurate growth/hydration reporting, clear visual hierarchy with resource-pack glyphs, and accessible technical metadata.

## Requirements

### Requirement: Accurate Growth Status Aligned with Daily Hydration
The crop inspector SHALL evaluate daily hydration and the species unwatered policy when determining the displayed crop status, matching the growth simulation engine.

#### Scenario: Dry crop with PAUSE policy
- **WHEN** a crop is not mature, its chunk is loaded, light and nearby water requirements are met, `currentDay >= 0`, `!crop.isWateredOn(currentDay)`, and the species unwatered policy is `PAUSE`
- **THEN** the inspector displays a paused-for-water status rather than `Growing`

#### Scenario: Dry crop with SLOW policy
- **WHEN** a crop meets environmental requirements, `currentDay >= 0`, `!crop.isWateredOn(currentDay)`, and the species unwatered policy is `SLOW`
- **THEN** the inspector displays a slowed-growth unwatered status rather than normal `Growing`

#### Scenario: Dry crop with WITHER policy
- **WHEN** a crop meets environmental requirements, `currentDay >= 0`, `!crop.isWateredOn(currentDay)`, and the species unwatered policy is `WITHER`
- **THEN** the inspector displays an at-risk/withering unwatered status

### Requirement: Accurate Never-Watered Hydration State
The crop inspector SHALL distinguish crops that have never been watered from crops watered on a previous day.

#### Scenario: Never-watered crop on an existing world
- **WHEN** `currentDay >= 0` and `crop.getLastWateredDay() < 0`
- **THEN** the inspector displays the localized `unwatered` state instead of computing `currentDay + 1` days ago

#### Scenario: Previously watered crop on a later day
- **WHEN** `currentDay >= 0`, `crop.getLastWateredDay() >= 0`, and `!crop.isWateredOn(currentDay)`
- **THEN** the inspector displays `dry-days` with `currentDay - crop.getLastWateredDay()` elapsed days

### Requirement: Player-First Layout with Technical Hover Tooltips
The default inspection card SHALL present human-readable, localized labels and high-contrast colors while exposing technical identifiers in hover tooltips.

#### Scenario: Default right-click inspection
- **WHEN** a player right-clicks a crop with the inspection tool without sneaking
- **THEN** the card displays localized species name, stage progress, hydration, fertilizer, nearby environment (light and `AQUA` water level), localized unwatered policy, and status without cluttering primary lines with raw namespace keys or enum names, while species and stage lines include `<hover:show_text>` tooltips containing the species `Key` and stage `id`

### Requirement: Shift+Right-Click Technical Debug View
The crop inspector SHALL provide an extended technical view when the player sneaks while inspecting a crop.

#### Scenario: Sneak right-click inspection
- **WHEN** a player sneaks (Shift) and right-clicks a crop with the inspection tool
- **THEN** the inspector includes a technical debug section (or debug card) showing the raw species `Key`, stage `id`, exact progress value, `lastWateredDay`, unwatered policy enum, and block coordinates

### Requirement: Resource Pack Glyph and Item Icon Integration
The crop inspector SHALL use declarative resource-pack glyphs and dynamic item icons with clean text fallbacks when the resource pack is disabled.

#### Scenario: Resource pack enabled vs fallback mode
- **WHEN** the inspector renders a crop card for a player
- **THEN** inline inspector glyphs (`glyphs/inspector.yml`) and dynamic `<icon:...>` tags render crisp icons when glyphs are active and degrade cleanly to readable text/symbols without broken Unicode emojis when glyphs are disabled
