# Proposal

## Why

Players reading Croppy's in-game Written Book guides can click underlined item names to open the 3×3 crafting detail menu (`/croppy crafting view <id>`), but doing so closes the book and interrupts reading. Rendering a visual 3×3 crafting grid preview directly inside MiniMessage `<hover:show_text:'...'>` tooltips lets players see the exact ingredients and layout instantaneously on hover while keeping the click action as an optional deep-dive.

## What Changes

- Add a **build-time Gradle task** in `croppy-paper` that extracts vanilla Minecraft 1.21.8 item/block 16×16 PNG icons from the cached official Mojang client JAR (via Piston Meta, never committed to Git) into internal `vanilla_icons/` plugin resources for offline runtime composition.
- Add **`CraftingPreviewGlyphGenerator`** inside the companion resource pack compilation pipeline (`PaperResourcePackService`) that iterates every registered 3×3 recipe in `CraftingRecipeRegistry` (both Croppy Core and installed addons), composites the 9 ingredient textures + output texture onto a clean 3×3 grid template PNG using Java 21 `BufferedImage`, writes `assets/croppy/textures/font/craft_preview/<ns>/<recipe_id>.png`, and auto-registers the corresponding `GlyphDefinition` (`<ns>:craft_preview/<recipe_id>`) into `GlyphRegistry` before `GlyphFontCompiler` runs.
- Extend **`GlyphTagResolver`** with a semantic `<craft_preview:ns:id>` (and `<craft_preview:id>`) MiniMessage tag that emits the calibrated 3×3 bitmap glyph with exact vertical tooltip padding lines when glyphs are active, and degrades to clean single-line text fallback (with zero trailing blank lines) when glyphs are inactive.
- Update Croppy Core's bundled guide hover tooltips (`locales/en-US.yml` & `es-ES.yml`) to use `<craft_preview:...>` on `/croppy crafting view <id>` links.
- Design the generator and tag resolver cleanly so a future Phase 2 (`<recipe_preview:ns:id>` for culinary station recipes) plugs into the same architecture without refactoring.

## Capabilities

### New Capabilities
<!-- None; extends existing glyph-engine and companion-resource-pack capabilities. -->

### Modified Capabilities
- `glyph-engine`: Add semantic `<craft_preview:...>` MiniMessage tag resolution with tooltip-calibrated vertical padding when glyphs are enabled and clean single-line fallback degradation when disabled.
- `companion-resource-pack`: Add build-time vanilla icon packaging and automatic runtime 3×3 crafting preview PNG synthesis and glyph registration for all core and addon crafting recipes.

## Impact

- `croppy-paper/build.gradle.kts`: Add cached Gradle task extracting Minecraft 1.21.8 vanilla item/block PNG textures into generated resources (`vanilla_icons/`).
- `croppy-paper/src/main/resources/assets/croppy/textures/gui/craft_preview_grid.png` (or bundled template resource): Base 3×3 crafting grid + arrow + output slot template PNG.
- `croppy-paper/src/main/java/dev/darkblade/croppy/platform/paper/resourcepack/`: Add `CraftingPreviewGlyphGenerator` and wire it into `PaperResourcePackService` prior to `GlyphFontCompiler`.
- `croppy-paper/src/main/java/dev/darkblade/croppy/platform/paper/glyph/GlyphTagResolver.java`: Add `<craft_preview:...>` tag resolution.
- `croppy-paper/src/main/resources/locales/en-US.yml` & `es-ES.yml`: Upgrade `/croppy crafting view <id>` guide hover tooltips to `<craft_preview:...>`.
- Unit tests covering PNG compositing (shaped, shapeless, tags, missing-texture fallback), glyph auto-registration, `<craft_preview:...>` active vs fallback rendering, and guide hover integration.
