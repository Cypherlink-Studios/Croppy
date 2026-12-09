## MODIFIED Requirements

### Requirement: Bundled Core Starter Guides and Reusable Guide Glyphs
The system SHALL bundle an eight-chapter localized core manual across four categories (`croppy:getting_started`, `croppy:farming`, `croppy:cooking`, `croppy:table`) in `en-US` and `es-ES` alongside `glyphs/guides.yml` referencing existing core item PNG textures, with clickable inter-chapter navigation and missing-default extraction on startup.

#### Scenario: Loading bundled core starter guides and guide glyphs
- **WHEN** Croppy initializes on a fresh data folder
- **THEN** all eight core guide YAML files (`croppy:getting_started`, `croppy:crops_and_soil`, `croppy:watering_and_rain`, `croppy:fertilizers_and_quality`, `croppy:stations_and_heat`, `croppy:cooking_and_recipes`, `croppy:serving_plates`, `croppy:food_and_effects`) and `glyphs/guides.yml` are extracted and registered into `GuideRegistry` and `GlyphRegistry` in deterministic chapter order (`10` through `80`) with all referenced textures present in the companion resource pack

#### Scenario: Navigating sequentially between chapters via clickable links
- **WHEN** a player reads any bundled core guide chapter and clicks its Previous, Index, or Next Chapter link
- **THEN** the clickable `/croppy guide read <key>` or `/croppy guide` command opens the corresponding chapter book or returns to the guide index menu

#### Scenario: Browsing core chapters across the four Seed-to-Table categories
- **WHEN** a player opens `croppy:guide_menu` and selects `croppy:getting_started`, `croppy:farming`, `croppy:cooking`, or `croppy:table`
- **THEN** the menu displays the localized category label and filters the chapter list to the chapters assigned to that category
