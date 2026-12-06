# Design: Compendium Hub, 3x3 Crafting Browser, and Extensible Hybrid Guides

## Context

Phase 2A (`declarative-glyph-engine`) introduced declarative `glyphs/*.yml`, deterministic PUA codepoints, `GlyphFontCompiler` (`assets/croppy/font/glyphs.json`), and `GlyphTagResolver` (`<glyph:ns:id>`, `<glyph:id>`, `<shift:N>`). Phase 2B builds the player-facing experience on top of that foundation:
1. A unified 3-card **Compendium Hub** (`/croppy compendium`).
2. An always-visible **3x3 Crafting Recipe Browser & Detail Preview** (`/croppy crafting`) with cross-linking from culinary recipe details.
3. An **Addon-Extensible Hybrid Guide System** (`/croppy guide`) combining a chest GUI chapter index with native Minecraft Written Books (`player.openBook(Book)`).

All UI elements must work identically on Paper 1.21.4 through 1.21.11 (no 1.21.6+ Dialogs or 1.21.9+ object components).

## Goals / Non-Goals

### Goals
- Provide a clean, zero-clutter 3-card Hub (`croppy:compendium_hub_menu`) without breaking `/croppy recipes`.
- Display every registered `CraftingRecipe` (core + addons) with exact 3x3 shaped layout, shapeless display, vanilla tag visualization (`#minecraft:*`), and custom `ItemFactory` models.
- Allow seamless cross-linking from `recipe_detail_menu` (station or ingredient card) and `crafting_detail_menu` (craftable sub-ingredient) into `crafting_detail_menu`, with a per-player return stack so Back returns to the exact prior screen.
- Enable core and addons to author localized, illustrated, interactive Written Book guides declaratively in `guides/*.yml`.
- Ship 4 localized core starter guides (`en-US` & `es-ES`) illustrated with `glyphs/guides.yml` referencing existing core pixel-art textures in `resourcepack/assets/croppy/textures/item/`.

### Non-Goals
- Adding new binary PNG files (core starter guide glyphs reuse existing `resourcepack/assets/croppy/textures/item/*.png`; addons remain free to bundle custom PNG diagrams of any size up to 256px).
- Giving physical Written Book items to player inventories (books open virtually via `player.openBook(Book)`).
- Gating 3x3 crafting visibility behind recipe discovery (3x3 crafting recipes are always visible as a progression reference).

## Decisions

### 1. Compendium Hub & Command Surface
- **Menu**: `croppy:compendium_hub_menu` (`menus/compendium_hub_menu.yml`, 3 rows):
  ```
  X X X X X X X X X
  X X R X C X G X X
  X X X X ? X X X X
  ```
  - `CompendiumHubController` renders dynamic localized lore counts on `R` (discovered/total recipes), `C` (total 3x3 crafting recipes), and `G` (total guides), preserving custom item models via `ItemFactory` (e.g., `croppy:cooking_pot` for `R` when registered, fallback `minecraft:cauldron`).
- **Commands**:
  - `/croppy compendium` -> opens `CompendiumHubController.openHub(player)`.
  - `/croppy recipes [action] [query]` -> unchanged direct entrypoint to Culinary Recipes; `recipes_menu.yml` bottom-left slot changes from decorative `X` to `H` (**Back to Hub**, running `croppy compendium`).
  - `/croppy crafting [action] [query]` -> opens `CraftingMenuController` (actions: `all`, `next`, `prev`, `catnext`, `catprev`, `search`, `clear`, `back`, `view <recipe_key>`, or category name).
  - `/croppy guide [action] [id]` -> opens `GuideMenuController` (actions: `all`, `next`, `prev`, `catnext`, `catprev`, `read <guide_key>`, category name, or direct guide key lookup opening the Written Book immediately).

### 2. 3x3 Crafting Browser, Detail Grid, and Return Stack
- **Browser (`menus/crafting_menu.yml`, 6 rows)**:
  ```
  [ C C C C C C C ]
  X R R R R R R R X
  X R R R R R R R X
  X R R R R R R R X
  X R R R R R R R X
  H < X X ? Q X > X
  ```
  - Categories: `All` + sorted distinct normalized `CraftingRecipe.category()` values (e.g., `building`, `equipment`, `misc`, plus any custom category string), resolved via `compendium.crafting.category.<cat>` with humanized Title Case fallback.
  - Each card (`R`) renders the crafted output `ItemStack` via `ItemFactory` (with `resultAmount` clamped to `1..64` for display), storing PDC `CRAFTING_RECIPE_KEY` (`croppy:crafting_recipe_key`) for click routing.
- **Detail Preview (`menus/crafting_detail_menu.yml`, 5 rows)**:
  ```
  < X X X X X X X X
  X 1 2 3 X X X X X
  X 4 5 6 X T X R X
  X 7 8 9 X X X X X
  X X X X ? X X X X
  ```
  - Slots `1..9` map to the 3x3 grid (`row * 3 + col`):
    - `SHAPED`: maps `shape.get(r).charAt(c)` directly into slot index `(r * 3 + c)`. Blank spaces `' '` remain empty (air) so the exact crafting table shape is immediately clear.
    - `SHAPELESS`: expands `shapelessIngredients` (respecting `choice.amount()`) sequentially into slots `1..9`, leaving unused slots empty, and marks `T` with a localized *Shapeless Crafting* indicator.
  - **Ingredient rendering**:
    - Custom item key (`ItemRegistry.contains(key)`): built via `ItemFactory` preserving custom `item_model` and localized name.
    - Vanilla material (`minecraft:*`): `Material.matchMaterial(...)` with localized or humanized display name.
    - Vanilla tag (`#minecraft:planks`, etc.): resolved via Bukkit `Tag` lookup (`Bukkit.getTag(Tag.REGISTRY_ITEMS, ...)`) picking the first deterministic material as icon (with safe fallback map for headless unit tests) and displaying localized `Any <TagName>` + `#tag` subtitle.
    - Each ingredient slot checks player inventory availability (`✓` / `✗`) and, if a `CraftingRecipe` produces that exact item key, tags the slot with PDC `CRAFTING_RECIPE_KEY` and appends a localized *"Click to view crafting recipe"* prompt!
- **Cross-Link Navigation Stack (`CompendiumNavigationStack` or `Deque<ReturnTarget>` in `CraftingDetailMenuController`)**:
  - Supports returning cleanly to:
    1. `RecipeDetailReturn(RecipeDefinition recipe)` -> reopens `RecipeDetailMenuController.openDetail(player, recipe)`
    2. `CraftingDetailReturn(Key craftingRecipeKey)` -> reopens previous `CraftingRecipe` in `CraftingDetailMenuController`
    3. `CraftingListReturn` -> reopens `CraftingMenuController.reopenCurrent(player)`
  - Cleared on `PlayerQuitEvent` or when opening a fresh top-level browser.
  - In `RecipeDetailMenuController`: when rendering the **Station card (`S`)** or an **Ingredient card (`I`)**, check if `CraftingRecipeRegistry` contains a recipe whose `resultItemKey()` matches the station/ingredient `Key`. If so, attach PDC `CRAFTING_RECIPE_KEY` + localized click hint lore, and route clicks in `PaperMenuListener` to `craftingDetailController.openFromRecipeDetail(player, craftingRecipe, currentRecipe)`.

### 3. Declarative Hybrid Guides Architecture
- **Domain Model (`croppy-api`)**:
  ```java
  public record GuideDefinition(
          Key key,
          Key category,
          String title,
          String subtitle,
          String author,
          Key icon,
          int order,
          List<String> pages
  ) implements Keyed
  ```
  - Validation: `key`, `category`, `title`, `icon` non-null; `title` non-blank; `pages` non-empty (at least 1 page), defensive immutable copy; `subtitle` and `author` normalized (default `""` / `"Croppy"`).
  - `GuideRegistry extends Registry<GuideDefinition>, Service` + `AddonContext#getGuideRegistry()` (`default` returning `null`).
- **YAML Schema (`guides/*.yml` parsed by `YamlGuideLoader` in `croppy-core`)**:
  Supports both single-guide files and multi-guide `guides:` maps:
  ```yaml
  id: "croppy:getting_started"
  category: "croppy:getting_started"
  order: 10
  icon: "croppy:recipe_book"
  title: "<i18n:guide.getting_started.title>"
  subtitle: "<i18n:guide.getting_started.subtitle>"
  author: "Croppy"
  pages:
    - "<i18n:guide.getting_started.page_1>"
    - "<i18n:guide.getting_started.page_2>"
  ```
  - Unnamespaced `id`, `category`, and `icon` default to the loading namespace (`croppy` for core, `addon.namespace()` for addons) except `minecraft:*` icons which keep `minecraft`.
- **Addon Integration**:
  - Add `AddonResourceCategory.GUIDES("guides", "guides/", true)` (`default false` in `config.yml`).
  - `PaperAddonContext`: tracked `GuideRegistry` proxy (`registeredGuides`).
  - `PaperAddonManager`: discover `guides/*.yml` in directory and JAR addons (with disk-override precedence), `AddonOwnedRegistry.GUIDE`, summary count, and core-reload preservation in `CroppyPlugin.purgeCoreOwnedRegistries(...)`.
  - `AddonDecommissioner`: Phase 4 cleanup of `context.getRegisteredGlyphs()` and `context.getRegisteredGuides()`.
- **Written Book Renderer (`GuideBookRenderer` in `croppy-paper`)**:
  - Resolves `title`, `author`, and each entry in `pages` for the viewing player's `LocaleRef` via `PaperMessageService.resolveInline(locale, guide.key().namespace(), raw)`.
  - Deserializes each page via `PaperMessageService.deserialize(player, guide.key().namespace(), resolvedText)` so `<glyph:...>` and `<shift:N>` render with isolated `NamedTextColor.WHITE` (preventing black silhouettes on book parchment!) and degrade cleanly to fallback text when the player has not loaded the resource pack.
  - Builds `net.kyori.adventure.inventory.Book.book(titleComponent, authorComponent, pageComponents)` and invokes `player.openBook(book)`.
- **Starter Core Content**:
  - `glyphs/guides.yml`: declares 8 reusable guide glyphs pointing to existing textures in `resourcepack/assets/croppy/textures/item/` (`recipe_book`, `inspection_tool`, `thermometer`, `wooden_can`, `growth_fertilizer`, `tomato_soup`, `burnt_food`, `plate_clean`) at `height: 16, ascent: 12` with localized/clean MiniMessage fallbacks.
  - `guides/getting_started.yml`, `guides/farming_basics.yml`, `guides/stations_and_heat.yml`, `guides/cooking_and_discovery.yml`: 4 concise, practical chapters extracted via `saveResourceIfNotExists`, with full `en-US.yml` and `es-ES.yml` localization keys, `<glyph:...>` headers, and `<click:run_command:...>` links to `/croppy crafting view ...`, `/croppy recipes`, and `/croppy guide`.

## Risks / Trade-offs
- **Written Book page length limits**: Minecraft Written Books display ~14 lines (~19 characters/line depending on font width) per page. -> *Mitigation*: Keep starter guide pages concise (8–11 short lines per page including glyph header and clickable footer) so nothing overflows on standard GUI scales.
- **Headless unit tests vs Bukkit `Tag` registry**: `Bukkit.getTag(...)` requires a running server in unit tests. -> *Mitigation*: Guard `Bukkit.getServer() != null` before calling `Bukkit.getTag(...)` and include a clean static fallback icon map for common tags (`planks`, `logs`, `wooden_slabs`, `coals`, `stone_crafting_materials`, etc.) so crafting grid rendering is 100% unit-testable without a server!
- **Multiple recipes producing the same item**: When cross-linking from an ingredient or station key, more than one `CraftingRecipe` could target the same `resultItemKey`. -> *Mitigation*: Resolve deterministically by selecting the first matching `CraftingRecipe` sorted by `Key` (preferring exact namespace match first).
