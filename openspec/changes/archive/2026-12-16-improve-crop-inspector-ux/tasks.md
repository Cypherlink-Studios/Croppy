# Tasks

## 1. Resource Pack Glyphs & Locales

- [x] 1.1 Create `croppy-paper/src/main/resources/glyphs/inspector.yml` defining inline chat glyphs (`height: 9`, `ascent: 8`) with clean symbol/text fallbacks for hydration, light, nearby water, fertilizer, and growth states; verify YAML loads cleanly via `GlyphRegistry` / `YamlGlyphLoader` tests.
- [x] 1.2 Update `inspector.*` keys in `croppy-paper/src/main/resources/locales/en-US.yml` and `es-ES.yml` to use the redesigned player-first layout, `<hover:show_text>` technical tooltips, `<glyph:...>` / `<icon:...>` tags, localized `policies.*` (`PAUSE`, `SLOW`, `WITHER`), and unwatered-aware `states.*` (`stalled-unwatered`, `slowed-unwatered`, `withering-unwatered`), plus `debug` section keys; verify no broken MiniMessage tags or missing keys across both locales.

## 2. Inspector Service Truthfulness & Formatting

- [x] 2.1 Fix `CropInspectorService.formatCropCard` to return `unwatered` when `currentDay >= 0 && crop.getLastWateredDay() < 0` and evaluate `!crop.isWateredOn(currentDay)` + `species.getUnwateredPolicy()` when determining the crop `status`; update and run `CropInspectorServiceTest` to verify `PAUSE`/`SLOW`/`WITHER` and never-watered cases pass.
- [x] 2.2 Update `CropInspectorService` visual formatting: switch water level color to `NamedTextColor.AQUA`, refine `renderProgressBar` characters, resolve `<icon:...>` for species/fertilizer and hover tooltips, and add `inspect(BlockPosition, Audience, boolean debug)` / `formatCropCard(..., boolean debug)` for technical debug output; verify with `CropInspectorServiceTest`.

## 3. Shift+Right-Click Listener Integration

- [x] 3.1 Update `InspectionToolListener.onPlayerInteract` to pass `player.isSneaking()` as the `debug` flag to `CropInspectorService.inspect(targetPos, player, debug)`; update `InspectionToolListenerTest` to verify normal vs sneaking inspection calls pass.

## 4. Verification Gate

- [x] 4.1 Run `.\gradlew.bat test` and `openspec validate --all` and confirm zero failures across all modules and specs.
