## ADDED Requirements

### Requirement: Build-Time Vanilla Icon Extraction for Preview Synthesis
The `croppy-paper` Gradle build SHALL extract vanilla Minecraft item and block 16×16 PNG textures from the cached official Mojang client JAR into internal `vanilla_icons/` plugin resources without committing Mojang assets to version control.

#### Scenario: Extracting vanilla icons during Gradle build
- **WHEN** `croppy-paper` runs its build-time vanilla icon extraction task with the Minecraft 1.21.8 client JAR available in the Gradle cache or via Piston Meta
- **THEN** required vanilla `item/*.png` and `block/*.png` textures are packaged under `vanilla_icons/` inside the `croppy-paper` JAR without being committed to Git or copied loosely into the exported resource pack

### Requirement: Automatic 3x3 Crafting Preview Glyph Generation
During companion resource pack assembly, the system SHALL composite a 3×3 crafting grid preview PNG (9 input slots, arrow, and output slot) for every shaped and shapeless recipe registered in `CraftingRecipeRegistry` across core and addons, write it to `assets/croppy/textures/font/craft_preview/<ns>/<recipe_id>.png`, and register its `GlyphDefinition` into `GlyphRegistry` before `GlyphFontCompiler` runs.

#### Scenario: Compositing a shaped recipe with mixed vanilla and custom items
- **WHEN** `CraftingPreviewGlyphGenerator` processes a shaped recipe containing both `minecraft:*` ingredients and `croppy:*` / addon custom items
- **THEN** the generator stamps each custom texture from the merged resource pack and each vanilla texture from `vanilla_icons/` into its 3×3 slot plus the result slot, emits a valid PNG under `assets/croppy/textures/font/craft_preview/`, and registers `<ns>:craft_preview/<recipe_id>` in `GlyphRegistry`

#### Scenario: Handling Bukkit tag ingredients and missing textures safely
- **WHEN** a recipe references a material tag (such as `#minecraft:planks`) or an ingredient whose PNG texture cannot be resolved
- **THEN** the generator resolves a deterministic representative icon for known tags or draws a safe placeholder icon without failing resource pack compilation

#### Scenario: Generating previews automatically for addon crafting recipes
- **WHEN** an addon registers crafting recipes in `CraftingRecipeRegistry` and provides its item PNGs in its addon resource pack assets
- **THEN** `CraftingPreviewGlyphGenerator` generates `assets/croppy/textures/font/craft_preview/<addon_ns>/<recipe_id>.png` and registers `<addon_ns>:craft_preview/<recipe_id>` automatically during resource pack build
