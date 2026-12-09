# Proposal

## Why

Croppy's `compendium-guides` infrastructure already supports categorized chapter browsing and rich native Written Books with glyphs and clickable links, yet the bundled core content consists of only four brief 3-page starter summaries (`getting_started`, `farming_basics`, `stations_and_heat`, `cooking_and_discovery`). Several core gameplay systems—such as tiered watering cans, daily hydration and rain exposure, fertilizer rules, thermal zones and stove controls, serving plate washing, and quality-scaled consumption/status effects—are either compressed into a single line or undocumented, leaving players without an intuitive, pedagogically structured in-game reference.

## What Changes

- Replace the 4 brief starter guide chapters with an **8-chapter cohesive manual** structured around a unified "Seed to Table" narrative arc across 4 categories (`croppy:getting_started`, `croppy:farming`, `croppy:cooking`, `croppy:table`):
  1. `croppy:getting_started` (order 10) — Compendium, tools, and quick navigation.
  2. `croppy:crops_and_soil` (order 20) — Planting, environmental requirements, regrowth, and Crop Inspector.
  3. `croppy:watering_and_rain` (order 30) — Daily hydration, tiered watering cans, refilling, and natural rain.
  4. `croppy:fertilizers_and_quality` (order 40) — Growth/hydrating/quality fertilizers, single-nutrient rule, 30s soil buffer, and crop quality tiers.
  5. `croppy:stations_and_heat` (order 50) — Vanilla heat sources vs Rustic Stove, target temperature regulation, 6 thermal zones, Thermometer, and thermal burn hazard.
  6. `croppy:cooking_and_recipes` (order 60) — Sequential timed/manual phases, burnt food failure, experimental recipe discovery, and Ready-to-Cook filtering.
  7. `croppy:serving_plates` (order 70) — Clean plate crafting, plated dish remainder cycle, and single/stack washing in cauldrons and water.
  8. `croppy:food_and_effects` (order 80) — Quality-scaled nutrition/duration, custom status effects, milk reduction, and antidotes.
- Adopt a consistent **4P pedagogical layout** (4–5 short Written Book pages per chapter: *What & Why -> How-To -> Key Rules -> Troubleshooting -> Summary & Navigation*) written in a warm, direct field-guide voice.
- Add **inter-chapter clickable navigation** (`Previous` / `Index` / `Next Chapter`) and inline clickable links to `/croppy crafting view <id>` and `/croppy recipes`.
- Update `CroppyPlugin` bundled guide extraction to extract all 8 core guide YAMLs and expand `glyphs/guides.yml` with reusable core item glyphs needed by the new chapters.
- Provide full `en-US` and `es-ES` localizations for all 8 chapters and the new `croppy:table` category.

## Capabilities

### New Capabilities
<!-- None; this refines and expands bundled content requirements in the existing compendium-guides capability. -->

### Modified Capabilities
- `compendium-guides`: Update the bundled core guides requirement from four 3-page starter summaries to the eight-chapter cohesive Seed-to-Table manual with inter-chapter clickable navigation, 4-category organization, expanded guide glyphs, and complete `en-US` / `es-ES` localization.

## Impact

- `croppy-paper/src/main/resources/guides/*.yml`: Replace legacy `farming_basics.yml` and `cooking_and_discovery.yml` with the 8-chapter suite (`getting_started.yml`, `crops_and_soil.yml`, `watering_and_rain.yml`, `fertilizers_and_quality.yml`, `stations_and_heat.yml`, `cooking_and_recipes.yml`, `serving_plates.yml`, `food_and_effects.yml`).
- `croppy-paper/src/main/resources/glyphs/guides.yml`: Add core item glyphs (`guide/tomato_seeds`, `guide/stove`, `guide/fried_egg`, `guide/plate_dirty`) backed by existing companion resource pack textures.
- `croppy-paper/src/main/resources/locales/en-US.yml` & `es-ES.yml`: Replace/add `guide.*` page templates and `compendium.guide.category.table` localization.
- `croppy-paper/src/main/java/dev/darkblade/croppy/platform/paper/CroppyPlugin.java`: Update `saveResourceIfNotExists` guide extraction list to the 8 bundled YAML files.
- Unit/resource tests verifying bundled core guide YAML parsing, locale key resolution, and guide glyph texture references.
