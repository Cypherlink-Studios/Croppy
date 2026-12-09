# Design

## Context

See `proposal.md` for motivation and scope. Croppy already provides the full runtime engine for declarative guides (`GuideDefinition`, `YamlGuideLoader`, `DefaultGuideRegistry`, `GuideMenuController`, `GuideBookRenderer`, and `/croppy guide [action] [id]`). Category tabs in `GuideMenuController` are discovered dynamically from registered guides and localized via `compendium.guide.category.<value>`, while `CroppyPlugin` explicitly extracts bundled guide YAML files on startup via `saveResourceIfNotExists`.

Minecraft Written Books impose a strict visual budget (~14 lines per page, ~19–22 characters per line). Content must therefore be broken into short, scannable pages rather than dense wiki prose.

## Goals / Non-Goals

**Goals:**
- Deliver an 8-chapter cohesive core manual ("Seed to Table") covering every player-facing Croppy Core mechanic with 100% factual alignment to existing specs.
- Support both **linear reading** (continuous narrative bridges + clickable `Previous | Index | Next` footer) and **instant lookup** (atomic chapter per gameplay question, recognizable item icons, clear titles).
- Establish a repeatable **4P pedagogical pattern** and warm, direct field-guide voice that Croppy addons will also adopt for ecosystem-wide consistency.
- Ensure every referenced `<glyph:...>` and `icon:` resolves against existing core items and companion resource pack textures.

**Non-Goals:**
- Modifying the Java guide engine (`GuideDefinition`, `GuideBookRenderer`, `GuideMenuController`) or introducing new guide YAML schema fields.
- Documenting internal/admin-only subsystems (persistence backends, packet displays, logging, registries) in player guides.
- Authoring addon guides in this change (handled separately in `Croppy-addons` following this same standard).

## Decisions

### 1. Four-Category, Eight-Chapter "Seed to Table" Architecture
- **Choice**: Organize 8 atomic chapters across 4 categories (`croppy:getting_started`, `croppy:farming`, `croppy:cooking`, `croppy:table`) ordered `10` through `80`:
  1. `croppy:getting_started` (`10`, `croppy:getting_started`, icon `croppy:recipe_book`) — Compendium, tools, quick navigation.
  2. `croppy:crops_and_soil` (`20`, `croppy:farming`, icon `croppy:tomato_seeds`) — Planting, light/fluid requirements (rice), regrowth (tomato), Crop Inspector.
  3. `croppy:watering_and_rain` (`30`, `croppy:farming`, icon `croppy:wooden_can`) — Daily hydration, 6 watering can tiers, refilling (water source / waterlogged / cauldron), natural rain sky-exposure rule.
  4. `croppy:fertilizers_and_quality` (`40`, `croppy:farming`, icon `croppy:growth_fertilizer`) — Growth/Hydrating/Quality fertilizers, 1-active-fertilizer rule, 30s empty-farmland buffer, regrowth retention, quality tiers (0–3).
  5. `croppy:stations_and_heat` (`50`, `croppy:cooking`, icon `croppy:stove`) — Vanilla heat sources vs Rustic Stove, scaled fuel burn, +/- & chat °C target control, 6 thermal zones, Thermometer, bare-hand thermal burn hazard.
  6. `croppy:cooking_and_recipes` (`60`, `croppy:cooking`, icon `croppy:tomato_soup`) — Sequential timed/manual phases, burnt food failure, experimental discovery (`UNKNOWN -> HINTED -> DISCOVERED`), Ready-to-Cook cauldron filter.
  7. `croppy:serving_plates` (`70`, `croppy:table`, icon `croppy:plate_clean`) — 2-quartz 2x2/3x3 crafting (3 plates), plated dish remainder cycle, single-plate cauldron wash vs sneak-right-click full-stack water wash.
  8. `croppy:food_and_effects` (`80`, `croppy:table`, icon `croppy:fried_egg`) — Quality-scaled nutrition/duration, custom status effects, milk cure/reduction, and antidotes.
- **Alternative Considered**: Expanding the existing 4 chapters into 8–10 pages each. Rejected because players looking up a single topic (e.g., watering or plate washing) would have to flip through unrelated pages instead of clicking a dedicated chapter card.

### 2. Standardized 4P Pedagogical Page Pattern (4 Pages per Chapter)
- **Choice**: Every chapter uses 4 concise Written Book pages following one consistent mental model:
  - **Page 1 (What & Why)**: Centered item `<glyph:...>`, 1-sentence narrative bridge from the previous chapter, core concept in plain words.
  - **Page 2 (How-To)**: Actionable verbs first (numbered or bulleted interactions) with clickable `/croppy crafting view <id>` links.
  - **Page 3 (Key Rules & Progression)**: Essential nuances that prevent player frustration (tiers, limits, zones, shortcuts).
  - **Page 4 (Troubleshooting & Navigation)**: "What if something goes wrong?" quick check + clickable `« Prev | Index | Next »` footer using `/croppy guide read <key>` and `/croppy guide`.
- **Rationale**: Predictable page rhythm minimizes cognitive load in Minecraft's narrow 14-line Written Book viewport and scales cleanly to addon guides.

### 3. Tone & Localization Strategy
- **Choice**: Warm, direct field-guide voice ("Guía de campo cercana") in both `en-US.yml` and `es-ES.yml`, using MiniMessage dark ink colors (`<dark_green>`, `<dark_red>`, `<dark_blue>`, `<gold>`, `<black>`, `<dark_gray>`) for high contrast on parchment book backgrounds.
- **Alternative Considered**: Diegetic character diary with lore flavor text. Rejected because narrative preamble consumes 2–3 lines per page out of Minecraft's 14-line budget and slows down quick lookup.

### 4. Reusable Guide Glyphs
- **Choice**: Extend `glyphs/guides.yml` with `guide/tomato_seeds`, `guide/stove`, `guide/fried_egg`, and `guide/plate_dirty` (verifying their PNG textures exist in the companion resource pack; if `stove` uses a block/model texture rather than `croppy:item/stove`, fall back to an existing verified `croppy:item/*` texture during implementation).

## Risks / Trade-offs

- **Written Book line overflow** → Keep every localized page strictly within <= 12–13 rendered lines (~19–21 chars/line) and validate both `en-US` and `es-ES` text lengths so Spanish expansions do not clip the bottom navigation links.
- **Legacy guide files on existing server installations** → `saveResourceIfNotExists` extracts the new YAML files without deleting server admins' existing `farming_basics.yml` or `cooking_and_discovery.yml` on disk. Existing servers upgrading should remove the two legacy files if they do not want duplicate entries; fresh installs get the clean 8-chapter suite automatically.
- **Missing glyph texture path** → Verify every texture referenced in `glyphs/guides.yml` against the companion resource pack assets before finalizing implementation and cover with an automated resource test.
