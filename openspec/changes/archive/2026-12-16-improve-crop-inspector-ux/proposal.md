# Proposal

## Why

The current crop inspector output (`CropInspectorService`) suffers from both truthfulness bugs and high visual noise:
1. It displays `Growing` even when a crop is dry and its `UnwateredPolicy` is `PAUSE` (contradicting the actual `GrowthEngine` simulation).
2. Newly planted or never-watered crops (`lastWateredDay < 0`) display `Dry (N day(s) ago)` using `currentDay + 1` (e.g., `19251 day(s) ago` on older worlds) instead of an unwatered state.
3. The 10-line flat card exposes raw technical identifiers (`croppy_cuisine:chili_pepper`, `ID: seedling`, `PAUSE`) to survival players, uses low-contrast dark blue (`BLUE`) for water levels, and relies on Unicode emojis (`💧`, `🥀`) that render inconsistently in Minecraft's chat font instead of leveraging the built-in `glyph-engine`.

## What Changes

- **Accurate Status & Hydration Reporting**:
  - Update `CropInspectorService` to evaluate daily hydration (`!crop.isWateredOn(currentDay)`) and `UnwateredPolicy` (`PAUSE`, `SLOW`, `WITHER`) when computing the crop's final `status` line, matching `GrowthEngine`.
  - Use the `unwatered` state when `lastWateredDay < 0` even when `currentDay >= 0`, reserving `dry-days` strictly for crops that were previously watered (`lastWateredDay >= 0`).
- **Player-First Visual Card with Technical Hover & Debug View**:
  - Redesign the inspector card into a cleaner, grouped hierarchy with higher-contrast colors (`AQUA` for water level, refined progress bar characters) and localized `UnwateredPolicy` labels.
  - Move raw technical identifiers (species `Key`, stage `id`, unwatered policy details) into `<hover:show_text>` tooltips on the default right-click card.
  - Add a Shift+Right-Click debug/admin inspection mode in `InspectionToolListener` / `CropInspectorService` that appends or displays raw technical fields (`Key`, stage ID, `lastWateredDay`, `yaw`, exact progress, coordinates) for admins and addon creators.
- **Resource Pack Glyph Integration**:
  - Define inline chat glyphs (`height: 8-9`, `ascent: 7-8`) in `glyphs/inspector.yml` with clean text/symbol fallbacks for hydration, light, nearby water, fertilizer, and status indicators.
  - Use `<icon:...>` tags for the inspected species (via its seed/crop item when available) and applied fertilizer so players with the resource pack see crisp inline icons while players without it see clean fallbacks.

## Capabilities

### New Capabilities
- `crop-inspector`: Defines the crop inspection status card, truthfulness rules aligned with `GrowthEngine`, localized formatting, resource-pack glyph/icon integration, hover tooltips, and Shift+Right-Click technical debug mode.

### Modified Capabilities
<!-- None: no existing spec files define crop inspector requirements. -->

## Impact

- **Code**:
  - `croppy-paper/src/main/java/dev/darkblade/croppy/platform/paper/service/CropInspectorService.java`
  - `croppy-paper/src/main/java/dev/darkblade/croppy/platform/paper/listener/InspectionToolListener.java`
- **Resources & Locales**:
  - `croppy-paper/src/main/resources/glyphs/inspector.yml` (new)
  - `croppy-paper/src/main/resources/locales/en-US.yml`
  - `croppy-paper/src/main/resources/locales/es-ES.yml`
- **Tests**:
  - `croppy-paper/src/test/java/dev/darkblade/croppy/platform/paper/service/CropInspectorServiceTest.java`
  - `croppy-paper/src/test/java/dev/darkblade/croppy/platform/paper/listener/InspectionToolListenerTest.java`
