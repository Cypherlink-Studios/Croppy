# Tasks

## 1. Build-Time Vanilla Icon Extraction & Base Grid Template

- [x] 1.1 Add a cached Gradle task (`extractVanillaIcons`) in `croppy-paper/build.gradle.kts` that fetches the official Minecraft `1.21.8` client JAR via Piston Meta (cached under `.gradle/vanilla-cache/`, gitignored) and packages vanilla 16×16 item/block PNGs into generated `vanilla_icons/` resources with graceful offline fallback, verifying `.\gradlew.bat :croppy-paper:processResources` produces `vanilla_icons/` cleanly.
- [x] 1.2 Create the pixel-art base 3×3 crafting preview template PNG (`craft_preview_grid.png`, `116×54` px with 9 input slots, arrow, and output slot) under `croppy-paper/src/main/resources/preview/` and verify its dimensions and slot coordinates in a unit test.

## 2. Shared Icon Resolver & 3×3 Preview Glyph Generator

- [x] 2.1 Implement `PreviewIconResolver` in `croppy-paper` resolving custom item PNGs from the merged resource pack staging directory, vanilla textures from `vanilla_icons/` (with `_front`/`_side`/`_top` block fallbacks), representative icons for Bukkit material tags (`#minecraft:planks`, `#minecraft:logs`, etc.), and a safe fallback icon, with JUnit 5 tests covering all four branches.
- [x] 2.2 Implement `CraftingPreviewGlyphGenerator` using `BufferedImage` to composite shaped and shapeless recipes from `CraftingRecipeRegistry` (core + addons) onto `craft_preview_grid.png`, write `assets/croppy/textures/font/craft_preview/<ns>/<recipe_id>.png`, and register `<ns>:craft_preview/<recipe_id>` in `GlyphRegistry` (clearing stale generated previews on reload), with JUnit 5 tests verifying generated PNG output and deterministic registration.
- [x] 2.3 Wire `CraftingPreviewGlyphGenerator` into `PaperResourcePackService` after `ResourcePackMerger` and before `GlyphFontCompiler`, verifying the compiled `assets/croppy/font/glyphs.json` includes all generated `craft_preview/*` bitmap providers.

## 3. Semantic `<craft_preview:...>` Tag & Core Guide Integration

- [x] 3.1 Extend `GlyphTagResolver` with `<craft_preview:ns:id>` (and `<craft_preview:id>`) emitting the calibrated `WHITE` `croppy:glyphs` component plus vertical tooltip padding newlines when glyphs are enabled and clean single-line fallback text (zero blank lines) when disabled, verified by JUnit 5 tests for active, fallback, and unknown-key cases.
- [x] 3.2 Upgrade `/croppy crafting view <id>` hover tooltips in `croppy-paper/src/main/resources/locales/en-US.yml` and `es-ES.yml` for Croppy Core's 8 guide chapters to use `<craft_preview:...>`, and extend `BundledGuidesIntegrityTest` to verify every referenced `<craft_preview:...>` matches a registered core crafting recipe and renders cleanly in both active and fallback modes.

## 4. End-to-End Verification

- [x] 4.1 Run `.\gradlew.bat test` and `openspec validate --all`, confirming 0 test failures, valid generated crafting preview PNGs and font JSON, and passing OpenSpec validation.
