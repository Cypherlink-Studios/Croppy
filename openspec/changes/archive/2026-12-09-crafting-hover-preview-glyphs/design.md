# Design

## Context

See `proposal.md` for motivation and scope. Croppy already merges core and addon assets via `ResourcePackMerger`, compiles bitmap glyphs into `assets/croppy/font/glyphs.json` via `GlyphFontCompiler`, and resolves `<glyph:...>` / `<shift:N>` in MiniMessage via `GlyphTagResolver` (which works natively inside `<hover:show_text:'...'>` in Minecraft 1.21.4–1.21.11 Written Books and chat).

## Goals / Non-Goals

**Goals:**
- Automatically synthesize crisp 3×3 crafting preview PNGs for every core and addon recipe in `CraftingRecipeRegistry` at resource pack compile time using standard Java 21 `BufferedImage` (zero extra runtime dependencies).
- Extract official Minecraft 1.21.8 vanilla item/block icons at Gradle build time (cached locally, never committed to Git) so vanilla ingredients render authentically.
- Provide a clean `<craft_preview:ns:id>` MiniMessage tag that handles tooltip vertical padding automatically when glyphs are active and emits zero blank lines when falling back for non-RP players.
- Keep the generator architecture decoupled so a future Phase 2 (`<recipe_preview:ns:id>` for culinary station recipes) can reuse the exact same icon resolver, PNG writer, and tooltip padding mechanism.

**Non-Goals:**
- Culinary station recipe previews (deferred to Phase 2).
- Live multi-glyph `<shift:-N>` runtime assembly (rejected due to Minecraft's fixed 2px line-spacing drift across GUI scales).
- Committing Mojang textures into Git.

## Decisions

### 1. Build-Time Vanilla Icon Extraction (`croppy-paper/build.gradle.kts`)
- **Choice**: Add a cacheable Gradle task (`extractVanillaIcons`) wired into `processResources` that fetches the official Minecraft `1.21.8` client JAR via Mojang's Piston Meta manifest into Gradle's build/cache directory, extracts `assets/minecraft/textures/item/*.png` and common `assets/minecraft/textures/block/*.png` into `build/generated/resources/vanilla_icons/`, and packages them into the plugin JAR.
- **Offline / CI Resilience**: Cache the downloaded client JAR in `.gradle/vanilla-cache/` (gitignored) so repeat builds are instant and offline. If a build environment explicitly disables network and no cached JAR exists, log a clear warning and allow the task to emit an empty index so tests still pass using fallback icons.
- **Alternative Considered**: Maintaining hand-drawn vanilla icons in Git. Rejected because any new crafting recipe referencing a new vanilla material would require manual art maintenance.

### 2. Runtime Composite PNG Synthesis (`CraftingPreviewGlyphGenerator`)
- **Choice**: Run `CraftingPreviewGlyphGenerator` inside `PaperResourcePackService` immediately **after** `ResourcePackMerger` merges core + addon assets into the staging directory and **before** `GlyphFontCompiler` writes `assets/croppy/font/glyphs.json`.
- **Layout**: Standard pixel-art crafting card (e.g. `116×54` px, 18×18 slot pitch for 3×3 grid on the left, crafting arrow in the center, 24×24 output slot on the right, 16×16 icons centered in each slot, and optional small stack-count badge when `amount > 1`).
- **Icon Resolution Order**:
  1. Custom item (`ns:item_id`): inspect merged staging RP `assets/<ns>/textures/item/<item_id>.png` (and model-declared texture fallback if item model points elsewhere).
  2. Vanilla material (`minecraft:iron_ingot`, etc.): look up `vanilla_icons/item/<name>.png`, then `vanilla_icons/block/<name>.png` (and common block-side fallbacks like `_front` / `_side` / `_top`).
  3. Material tag (`#minecraft:planks`, `#minecraft:logs`, etc.): deterministic representative material map (`oak_planks`, `oak_log`, etc.).
  4. Missing icon: draw a subtle 16×16 `?` placeholder so compilation never crashes.
- **Glyph Registration**: Register `<recipe_ns>:craft_preview/<recipe_value>` into `GlyphRegistry` with `height: 54`, `ascent: 8` (calibrated so top aligns cleanly with tooltip text), and fallback `<gray>Click to view 3x3 recipe</gray>` (or localized via caller).

### 3. Semantic `<craft_preview:ns:id>` Tag in `GlyphTagResolver`
- **Choice**: Add `.tag("craft_preview", ...)` alongside `glyph` and `shift` in `GlyphTagResolver`.
- **Why not raw `<glyph:...>\n\n\n\n\n\n` in locale YAML?**: Because putting 6 literal `\n` characters in YAML would produce 6 empty blank lines in the tooltip for players who have NOT loaded the resource pack. With `<craft_preview:ns:id>`, `GlyphTagResolver` emits the `WHITE` `croppy:glyphs` component + calibrated padding newlines **only** when `useGlyphs == true`, and emits only the single-line fallback text when `useGlyphs == false`.

### 4. Phase 2 Extensibility (Culinary Recipe Previews)
- **Choice**: Factor out `PreviewIconResolver` (resolves custom RP + `vanilla_icons/` + tags -> `BufferedImage`) as a shared helper so a future `CulinaryRecipePreviewGlyphGenerator` can reuse it directly for `<recipe_preview:ns:id>`.

## Risks / Trade-offs

- **Tooltip clipping at different Minecraft GUI scales / fonts** → Calibrate `height: 54`, `ascent`, and vertical padding line count empirically (e.g. 5–6 newlines for 54px at 9px/line) and keep padding configurable or centralized in one constant in `GlyphTagResolver`.
- **Plugin JAR size from vanilla icons** → Filter extraction in `extractVanillaIcons` to 16×16 PNGs (or strip animated strip frames / unneeded large textures) so the packaged `vanilla_icons/` adds only ~200–400 KB to the JAR.
- **Reload / addon lifecycle** → Clear previously auto-generated `craft_preview/*` glyphs from `GlyphRegistry` before regenerating on `/croppy reload` or addon hot-reload so stale recipes do not leak PUA codepoints.
