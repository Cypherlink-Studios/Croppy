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
* **Rich Illustrations & Clickable Links**: Pages resolve per-player `<i18n:...>` templates, inline `<glyph:...>` / `<shift:N>` bitmap graphics (automatically falling back to readable text when a player has not loaded the companion resource pack), and interactive `<click:run_command:...>` links to 3x3 recipes, culinary recipes, and the guide index.
* **Bundled Core Starter Guides (`en-US` & `es-ES`)**:
  1. `croppy:getting_started` — Essential tools, hub navigation, and quick shortcuts.
  2. `croppy:farming_basics` — Hydration, light levels, watering cans, and fertilizers.
  3. `croppy:stations_and_heat` — Rustic Stove, cookware, fuel, and thermal ranges.
  4. `croppy:cooking_and_discovery` — Sequential cooking phases, manual steps, and recipe discovery.
