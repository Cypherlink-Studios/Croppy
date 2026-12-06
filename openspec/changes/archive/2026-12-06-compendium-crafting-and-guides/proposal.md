# Change Proposal: Compendium Hub, 3x3 Crafting Browser, and Extensible Hybrid Guides

## Why

Players currently have a Culinary Compendium (`croppy:recipes_menu`) for station cooking recipes, but have no in-game interface to browse Croppy's 3x3 crafting table recipes (workstations, watering cans, fertilizers, tools, and addon crafting recipes) or to learn core mechanics (farming, watering, heat/temperature, sequential cooking, and addon-specific gameplay loops). Players must guess crafting patterns or leave the game for external documentation.

With the declarative glyph engine (`declarative-glyph-engine`) now in place, Croppy can offer a unified **Compendium Hub** connecting Culinary Recipes, a visual **3x3 Crafting Recipe Browser** with cross-links from cooking recipe details, and an **Addon-Extensible Hybrid Guide System** (GUI chapter index opening native Minecraft Written Books with localized pages, `<glyph:...>` illustrations, and clickable in-game shortcuts) compatible across Paper 1.21.4–1.21.11.

## What Changes

- **Compendium Hub & Navigation (`croppy-paper`)**:
  - Introduce a 3-row Compendium Hub menu (`croppy:compendium_hub_menu`) displaying three primary cards: **Culinary Recipes**, **3x3 Crafting**, and **Guides & Tutorials**, each showing live localized summary counts.
  - Add `/croppy compendium` opening the Hub, while keeping `/croppy recipes` backwards-compatible as a direct shortcut and adding direct shortcuts `/croppy crafting [action] [query]` and `/croppy guide [action] [id]`.
  - Add a **Back to Hub** navigation button across `recipes_menu.yml`, `crafting_menu.yml`, and `guide_menu.yml`.
- **3x3 Crafting Browser & Detail View (`croppy-paper`)**:
  - Add `CraftingMenuController` backed by `CraftingRecipeRegistry` (all registered core + addon crafting recipes always visible) with dynamic category tabs, pagination, search, and full `ItemFactory` custom model rendering.
  - Add `CraftingDetailMenuController` (`croppy:crafting_detail_menu`) rendering a visual 3x3 crafting grid (supporting `SHAPED` exact positions, `SHAPELESS` sequential placement with shapeless badge, vanilla tag resolution like `#minecraft:planks`, inventory availability indicators, and `resultAmount`).
  - Support interactive **cross-linking with a return stack**: clicking a craftable station or ingredient card in `croppy:recipe_detail_menu` (or a craftable sub-ingredient in `croppy:crafting_detail_menu`) drills directly into its 3x3 crafting preview and returns step-by-step on Back.
- **Extensible Hybrid Guides Engine (`croppy-api`, `croppy-core`, `croppy-paper`)**:
  - `croppy-api`: Introduce immutable `GuideDefinition` record (`key`, `category`, `title`, `subtitle`, `author`, `icon`, `order`, `pages`), `GuideRegistry` (`extends Registry<GuideDefinition>, Service`), and backwards-compatible `AddonContext.getGuideRegistry()`.
  - `croppy-core`: Implement thread-safe `DefaultGuideRegistry`, `YamlGuideLoader` (single and multi-guide YAML files under `guides/`), `AddonResourceCategory.GUIDES`, and wire into `CroppyCore`.
  - `croppy-paper`: Discover and load core `guides/*.yml` (preserving addon guides across core reloads) and addon `guides/*.yml` (JAR + disk-override precedence + Phase 4 decommissioning cleanup).
  - Add `GuideMenuController` (`croppy:guide_menu`) for category-filtered chapter browsing and `GuideBookRenderer` opening native Adventure Written Books (`player.openBook(Book)`) with per-player localization (`<i18n:...>`), inline `<glyph:...>` / `<shift:N>` visuals, and clickable command links.
  - Bundle 4 localized core starter guides (`croppy:getting_started`, `croppy:farming_basics`, `croppy:stations_and_heat`, `croppy:cooking_and_discovery`) in `en-US` and `es-ES`, plus `glyphs/guides.yml` reusing existing core pixel-art item textures for crisp illustrated book pages.

## Capabilities

### New Capabilities
- `compendium-guides`: Declarative, addon-extensible guide chapters (`guides/*.yml`), chest GUI index (`croppy:guide_menu`), native Written Book rendering (`player.openBook(Book)`) with `<glyph:...>` / `<shift:N>` visuals and interactive clickable shortcuts, plus bundled localized starter chapters.

### Modified Capabilities
- `culinary-compendium`: Add the 3-card Compendium Hub (`croppy:compendium_hub_menu`), `/croppy compendium` entrypoint, Back-to-Hub navigation, and cross-linking from `recipe_detail_menu` station/ingredient cards to 3x3 crafting previews.
- `crafting-recipes`: Add the always-visible 3x3 Crafting Recipe browser (`croppy:crafting_menu`), interactive 3x3 detail preview (`croppy:crafting_detail_menu`), vanilla tag visual resolution, and recursive craftable sub-ingredient drill-down.
- `addon-system`: Support declarative `guides/*.yml` discovery, `AddonResourceCategory.GUIDES` non-destructive extraction/disk overrides, `AddonContext.getGuideRegistry()` tracking, core-reload preservation, and Phase 4 decommissioning cleanup.

## Impact

- **Affected modules**: `croppy-api`, `croppy-core`, `croppy-paper`.
- **Backwards compatibility**: `/croppy recipes` retains its exact existing behavior; `AddonContext.getGuideRegistry()` uses a `default` implementation for binary compatibility with existing compiled addons.
- **Cross-version compatibility**: Uses standard Chest GUIs, Adventure `Book` (`player.openBook(Book)`), and Phase 2A bitmap glyphs — 100% compatible across Paper 1.21.4 through 1.21.11 (including ViaVersion mixed clients).
