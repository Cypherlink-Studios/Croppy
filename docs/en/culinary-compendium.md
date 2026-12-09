---
title: Culinary Compendium
description: Player guide to the unified Compendium Hub, Culinary Recipes, 3x3 Crafting browser, and illustrated Written Book guides.
sidebar:
  order: 15
---

# Compendium, 3x3 Crafting & Guides

Croppy's **Compendium** is an interactive, multi-section encyclopedia connecting culinary station recipes, 3x3 crafting table patterns, and illustrated Written Book tutorials across core and addons.

---

## 1. The Compendium Hub (`/croppy compendium`)

Executing `/croppy compendium` opens the 3-row **Compendium Hub** (`croppy:compendium_hub_menu`) presenting three primary cards with live localized counters:

```text
+-----------------------------------------------------------+
|                    CROPPY COMPENDIUM                      |
+-----------------------------------------------------------+
|      [Culinary Recipes]  [3x3 Crafting]  [Guides]         |
+-----------------------------------------------------------+
```

1. **Culinary Recipes** (`/croppy recipes` or Right-Clicking `croppy:recipe_book`): Workstation cooking recipes, thermal ranges, sequential phases, and discovery progress.
2. **3x3 Crafting Recipes** (`/croppy crafting`): Always-visible reference for every registered core and addon crafting table recipe.
3. **Guides & Tutorials** (`/croppy guide [chapter]`): Categorized chapter index opening illustrated native Minecraft Written Books.

Every section menu includes a **Back to Hub** button in its bottom-left corner, while `/croppy recipes`, `/croppy crafting`, and `/croppy guide` remain available as direct shortcuts.

---

## 2. Culinary Recipes & Dynamic Addon Categories (`/croppy recipes`)

The culinary catalog (`croppy:recipes_menu`) uses a 54-slot chest layout with dynamic category tabs (`[ C C C C C C C ]`):

* **Hybrid Category Discovery**: Populates tabs from both explicit `RecipeCategoryRegistry` entries (built-in and addon-registered) and safe auto-discovery of any additional category referenced by loaded recipes, with horizontal category pagination (`catprev` / `catnext`) and custom `item_model` tab icons.
* **Built-in Categories**: `All`, `Bakery`, `Soups & Stews`, `Cooking`, `Beverages`, and `Preserves`, seamlessly extended by installed addons.
* **Filters & Search**: Toggle **Ready to Cook** (checks player inventory) or run `/croppy recipes search <query>` to filter by dish name, result item, or ingredient.

---

## 3. Recipe Detail Inspection & Cross-Linking

Clicking any discovered recipe opens `croppy:recipe_detail_menu`, displaying:

* **Result Card**: Localized dish name, yields, parsed MiniMessage category styling, and user-friendly localized recipe property labels.
* **Station Card (`S`)**: Preserves the workstation's custom `item_model`, indicates proximity status, and displays the extracted operating **thermal range** (e.g., `>= 120°C` or `70°C - 85°C`).
* **Ingredient Cards (`I`)**: Inventory availability checkmarks (`✔` / `✖`) with localized counts.
* **Sequential Phase Timeline (`1`–`7`)**: Localized phase names, human-friendly phase types (`Timed`, `Manual Interaction`, `Environmental`), failure policies, required manual-interaction tools with preserved `item_model` visuals, and phase thermal readouts.
* **Cross-Linking to 3x3 Crafting**: If a workstation (`S`) or ingredient (`I`) has a registered `CraftingRecipe`, clicking it jumps straight to its 3x3 crafting preview (`croppy:crafting_detail_menu`), and pressing **Back** returns directly to the culinary recipe detail view.

---

## 4. 3x3 Crafting Browser & Detail Preview (`/croppy crafting`)

The 3x3 Crafting section (`croppy:crafting_menu`) always displays every registered core and addon `CraftingRecipe` as a progression reference:

* **Category Tabs & Search**: Filter by crafting category (`equipment`, `building`, `misc`, etc.) or search by name/ingredient with `/croppy crafting search <query>`.
* **Visual 3x3 Pattern (`croppy:crafting_detail_menu`)**:
  * Renders exact 3x3 slots for **Shaped** recipes and sequential slots with a clear **Shapeless** badge for unordered recipes.
  * Resolves vanilla `#minecraft:*` tags (such as `#minecraft:planks`) to representative icons with readable labels (e.g., `Any Planks`).
  * Displays inventory availability checkmarks and supports **recursive sub-ingredient drill-down**: clicking a craftable ingredient (for example, `croppy:wooden_can` inside `croppy:copper_can`) opens its 3x3 recipe and lets you navigate back step-by-step.

---

## 5. Hybrid Guides & Illustrated Written Books (`/croppy guide`)

Executing `/croppy guide` opens a categorized chapter index GUI (`croppy:guide_menu`) backed by core and addon `guides/*.yml` definitions (or `/croppy guide <id>` to open a chapter directly):

* **Native Written Book UI**: Clicking a chapter calls Paper's `player.openBook(Book)` without modifying the player's inventory, compatible across Minecraft 1.21.4–1.21.11.
* **Rich Illustrations & Clickable Links**: Pages resolve per-player `<i18n:...>` templates, inline `<glyph:...>` / `<shift:N>` bitmap graphics, `<craft_preview:...>` hover tooltips, `<icon:...>` inline icons, and interactive `<click:run_command:...>` links (`« Prev | Index | Next »`, 3x3 crafting recipes, and culinary recipes).
* **Bundled 8-Chapter "Seed to Table" Core Manual (`en-US` & `es-ES`)**:
  1. `croppy:getting_started` *(Getting Started)* — Compendium Hub, starter tools, and quick navigation.
  2. `croppy:crops_and_soil` *(Farming & Soil)* — Planting, light/fluid requirements, regrowth, and Crop Inspector.
  3. `croppy:watering_and_rain` *(Farming & Soil)* — Daily hydration, 6 watering can tiers, refilling, and natural rain exposure.
  4. `croppy:fertilizers_and_quality` *(Farming & Soil)* — Growth/Hydrating/Quality fertilizers, 1-nutrient rule, 30s soil buffer, and quality tiers.
  5. `croppy:stations_and_heat` *(Cooking & Heat)* — Vanilla heat sources vs. Rustic Stove, target temperature control, 6 thermal zones, Thermometer, and burn hazard.
  6. `croppy:cooking_and_recipes` *(Cooking & Heat)* — Sequential timed/manual phases, burnt food prevention, experimental discovery, and Ready-to-Cook filtering.
  7. `croppy:serving_plates` *(Table & Dining)* — Clean plate crafting, plated dish remainder cycle, and cauldron/water plate washing (Sneak+Right-Click washes a full stack).
  8. `croppy:food_and_effects` *(Table & Dining)* — Quality-scaled nutrition/effect duration, custom status effects, milk reduction, and antidotes.

## 6. Crafting Hover Previews & Inline 3D Icon Tags

When Croppy compiles its companion resource pack, it automatically synthesizes pixel-art preview glyphs for all core and addon items and crafting recipes (rendering 3D Blockbench stations and cookware isometrically via `ModelIsometricRenderer`):

* **`<craft_preview:ns:id>`** (or `<craft_preview:id>`): Renders a live 3×3 crafting grid tooltip inside `<hover:show_text:'...'>` with calibrated vertical padding when the resource pack is loaded, degrading cleanly to a single-line fallback text with zero blank lines when disabled.
* **`<icon:ns:id>` / `<icon:ns:id:lg>`**: Free-use MiniMessage tag usable in menus, lore, chat, actionbars, station holograms, and guides to render any registered 2D item or 3D isometric station icon inline (`10px`) or large (`16px`), isolated in `WHITE` (`croppy:glyphs`) and degrading cleanly to empty text without the resource pack.
