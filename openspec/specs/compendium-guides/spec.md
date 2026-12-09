# compendium-guides Specification

## Purpose

Provides a declarative, addon-extensible hybrid tutorial and guide system combining a categorized chest GUI chapter index (`croppy:guide_menu`) with native Minecraft Written Book rendering (`player.openBook(Book)`) supporting localization, inline bitmap glyphs, pixel shifts, and clickable command links.

## Requirements

### Requirement: Declarative Guide Definitions and Registry
The system SHALL model guide chapters as immutable `GuideDefinition` records (`key`, `category`, `title`, `subtitle`, `author`, `icon`, `order`, `pages`) loaded from `guides/*.yml` (supporting single-guide and multi-guide `guides:` documents) into a thread-safe `GuideRegistry` ordered deterministically by `order` ascending and `Key`.

#### Scenario: Loading a single-guide YAML definition
- **WHEN** `YamlGuideLoader` parses a `guides/getting_started.yml` file with `category`, `order`, `icon`, `title`, `subtitle`, `author`, and `pages`
- **THEN** the loader returns a valid `GuideDefinition` with normalized keys and immutable page list

#### Scenario: Rejecting a guide with empty pages or blank title
- **WHEN** a guide YAML file omits `title` or declares zero pages
- **THEN** `GuideDefinition` / `YamlGuideLoader` rejects the entry fail-fast with an `IllegalArgumentException`

#### Scenario: Deterministic ordering in GuideRegistry
- **WHEN** `DefaultGuideRegistry` stores guides with distinct `order` values and identical `order` ties
- **THEN** iteration order sorts by ascending `order` and breaks ties lexicographically by `Key`

### Requirement: Categorized Guide Index Menu
The system SHALL render a categorized chest GUI chapter index (`croppy:guide_menu`) via `GuideMenuController` with dynamic category tabs, pagination, custom `ItemFactory` chapter icons, localized titles and subtitles, a Back-to-Hub button, and direct command access via `/croppy guide [action] [id]`.

#### Scenario: Browsing core and addon guide chapters by category
- **WHEN** a player opens `croppy:guide_menu` and clicks a category tab (core or addon-provided)
- **THEN** the index filters chapters to that category, highlights the active tab, and renders each chapter card with its custom `icon` item model, localized title, subtitle, and page count

#### Scenario: Opening a guide directly by command
- **WHEN** a player executes `/croppy guide getting_started` or `/croppy guide read croppy:getting_started`
- **THEN** the system resolves the matching `GuideDefinition` and opens its Written Book directly for the player

### Requirement: Native Written Book Rendering with Glyphs and Clickable Links
The system SHALL render guide chapters as native Adventure Written Books opened via `player.openBook(Book)` without modifying the player's inventory, resolving `<i18n:...>` references per player locale, resolving `<glyph:...>` and `<shift:N>` tags using the player's resource pack eligibility, and preserving clickable MiniMessage command links.

#### Scenario: Rendering a guide book for a player with the resource pack loaded
- **WHEN** `GuideBookRenderer` builds a `Book` for a player whose resource pack is loaded and a page contains `<i18n:...>` templates with `<shift:24><glyph:croppy:guide/recipe_book>` and `<click:run_command:/croppy guide>`
- **THEN** the rendered book pages display localized text, `WHITE`-colored `croppy:glyphs` font glyphs and shifts, and functional clickable command actions

#### Scenario: Degrading gracefully for a player without the resource pack
- **WHEN** `GuideBookRenderer` builds a `Book` in `AUTO` glyph mode for a player who has not loaded the companion resource pack
- **THEN** `<glyph:...>` renders its text fallback and `<shift:...>` renders empty while preserving localized prose and clickable links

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
