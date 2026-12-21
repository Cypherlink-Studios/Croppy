# Design

## Context

`CropInspectorService` builds the MiniMessage crop inspection card in `croppy-paper`, using `PaperMessageService` (backed by `en-US.yml` / `es-ES.yml` and `GlyphTagResolver`) when available and a fallback MiniMessage template for unit tests. `InspectionToolListener` resolves the targeted `BlockPosition` on right-click and sends the resulting `Component` to the player. See `proposal.md` for motivation.

## Goals / Non-Goals

**Goals:**
- Align `CropInspectorService` status evaluation with `GrowthEngine.processCrop` (checking `isWateredOn(currentDay)` and `UnwateredPolicy`).
- Fix `lastWateredDay < 0` handling so newly planted crops never show `currentDay + 1` days dry.
- Redesign the inspection card for both survival players (clean layout, `AQUA` water contrast, localized policy, `<icon:...>` / `<glyph:...>` with clean fallbacks) and admins/addon authors (hover tooltips on normal click + Shift+Right-Click debug block).

**Non-Goals:**
- Changing `GrowthEngine`, `CropInstance`, or `croppy-api` / `croppy-core` domain contracts.
- Creating custom PNG texture files if existing pack/vanilla textures suffice for `glyphs/inspector.yml` (existing item/block textures can be mapped with `height: 9, ascent: 8`).

## Decisions

1. **Dual-Audience UX (Hover Tooltips + Shift+Right-Click Debug Mode)**
   - *Decision*: Keep the default right-click card concise and player-friendly, embed `<hover:show_text>` tooltips for `species.getKey().asString()` and `stage.id()`, and add an `inspect(BlockPosition, Audience, boolean debug)` overload triggered when `player.isSneaking()` in `InspectionToolListener`.
   - *Rationale*: Survival players get an uncluttered card, while admins/creators can hover immediately or Shift+Right-Click for full coordinates, exact progress, `lastWateredDay`, and raw keys without needing a separate command.
   - *Alternatives considered*: Permission-gated debug lines (less discoverable for creators testing in survival) or always showing raw IDs (clutters normal gameplay).

2. **Glyphs via `glyph-engine` (`glyphs/inspector.yml` + `<icon:...>`)**
   - *Decision*: Add `croppy-paper/src/main/resources/glyphs/inspector.yml` with `height: 9, ascent: 8` inline glyphs (e.g., `inspector/hydrated`, `inspector/dry`, `inspector/light`, `inspector/water`, `inspector/fertilizer`, `inspector/growing`, `inspector/paused`, `inspector/mature`) mapped to existing Croppy/vanilla textures with clean MiniMessage symbol fallbacks (e.g., `<aqua>●</aqua>`, `<red>✖</red>`). Use `<icon:ns:id>` for the applied fertilizer key (and species seed/harvest item when resolvable) so `GlyphTagResolver` degrades it to empty when disabled.
   - *Rationale*: Avoids Unicode emojis (`💧`, `🥀`) that distort in Minecraft's default font and reuses `GlyphTagResolver`'s built-in `AUTO`/`ALWAYS_FALLBACK` per-player handling.

3. **Hydration vs Nearby Water Clarity & Contrast**
   - *Decision*: Use `NamedTextColor.AQUA` instead of `BLUE` for nearby water level (`8/8`), localize `UnwateredPolicy.Type` under `inspector.policies.*`, and clarify labels in `en-US.yml` / `es-ES.yml` (distinguishing daily watering from nearby soil/water level).
   - *Rationale*: `BLUE` (`#5555FF`) has poor contrast against Minecraft's dark chat background; `AQUA` (`#55FFFF`) is crisp and consistent with `watering` messages.

## Risks / Trade-offs

- **MiniMessage Tag Nesting in `PaperMessageService`** → Ensure `<hover:show_text:'...'>` and `<glyph:...>` / `<icon:...>` tags are passed as `Component` arguments or authored directly in locale templates so `PaperMessageService` does not escape them as literal strings.
- **Unit Test Fallback Parity** → `CropInspectorService` unit tests without `PaperMessageService` (or with mocked `PaperMessageService`) must still test the fixed `unwatered`, `UnwateredPolicy` status, `AQUA` water color, and `debug` mode outputs cleanly.
