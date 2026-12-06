# Design: Declarative Glyph Engine

## Context

Croppy targets Paper 1.21.4 through 1.21.11 (including mixed ViaVersion clients). Because 1.21.9+ `object` text components and 1.21.6+ native dialogs are not available on 1.21.4–1.21.5 clients, custom inline images and diagrams MUST rely on standard Minecraft `bitmap` and `space` font providers, which render identically across all 1.21.4–1.21.11 clients.

Croppy's existing `resourcepack/assets/croppy/font/default.json` already reserves `\uF801`–`\uF880` for negative-space GUI title alignment. Multiple independent addons (`croppy-cuisine`, `croppy-coffee`, `croppy-brewery`, and third-party addons) will register glyphs concurrently without coordinating manual Unicode codepoints.

## Goals / Non-Goals

### Goals
- Provide a pure-Java API contract (`croppy-api`) and core engine (`croppy-core`) with zero Bukkit/Paper/Kyori dependencies.
- Guarantee deterministic, collision-free PUA codepoint assignment across core and arbitrary combinations of addons.
- Compile `assets/croppy/font/glyphs.json` automatically during `/croppy pack build` (and startup pack builds) in strict JSON format compatible with 1.21.4–1.21.11 clients.
- Support `<glyph:ns:id>`, `<glyph:id>`, and `<shift:N>` MiniMessage tags across chat, menus, action bars, and future book pages with clean per-player fallback when the companion pack is not loaded.
- Prevent color tinting (in dark GUIs/chat) and black silhouettes (in parchment Written Books) by explicitly applying `NamedTextColor.WHITE` on the isolated glyph component.

### Non-Goals
- Shipping bundled illustration PNGs or guide content in core (deferred to Phase 2B `compendium-crafting-and-guides`).
- Modifying existing `assets/croppy/font/default.json` negative-space definitions.
- Replacing or intercepting third-party resource pack managers (external pack hosts are supported via `resource-pack.glyph-mode: ALWAYS_GLYPH`).

## Decisions

### 1. Deterministic PUA Codepoint Allocation (`DefaultGlyphRegistry`)
- **Reserved ranges**:
  - `U+F700`–`U+F7FF`: Reserved for `GlyphFontCompiler` binary power-of-two `space` shift characters (`U+F700`–`U+F707` for `-1, -2, -4, -8, -16, -32, -64, -128`; `U+F708`–`U+F70F` for `+1, +2, +4, +8, +16, +32, +64, +128`).
  - `U+F800`–`U+F8FF`: Reserved for existing `assets/croppy/font/default.json` negative-space shifts (`\uF801`–`\uF880`).
- **Allocation algorithm**:
  - `DefaultGlyphRegistry` maintains a thread-safe `ConcurrentHashMap<Key, GlyphDefinition>` plus a volatile immutable snapshot `Map<Key, Character>` rebuilt whenever registrations change (`register`, `unregister`, `clear`).
  - Keys are sorted lexicographically via `Key::compareTo` and assigned sequential characters starting at `U+E000`, skipping `U+F700`–`U+F8FF` (capacity: 6,144 distinct glyphs within BMP PUA `U+E000`–`U+F8FF` minus reserved blocks; throws `IllegalStateException` if exhausted).
  - Sorting by `Key` ensures that the exact same set of core + addon glyphs always produces identical codepoints and identical `glyphs.json` SHA-1 checksums across restarts and servers.

### 2. Declarative YAML Schema (`YamlGlyphLoader`)
Supports both single-glyph files and multi-glyph (`glyphs:`) files under `glyphs/` (recursively):
```yaml
# Multi-glyph file: glyphs/guides.yml
glyphs:
  guide/watering:
    texture: "croppy:gui/guides/watering_diagram" # optional .png suffix stripped/normalized
    height: 48                                     # optional, default 8, must be 1..256
    ascent: 40                                     # optional, default min(7, height), must satisfy ascent <= height
    fallback: "<aqua>[Watering Diagram]</aqua>"    # optional, default ""
```
Single-glyph file format:
```yaml
id: "guide/watering"          # optional if inferred from relative filename; default namespace applied if unnamespaced
texture: "croppy:gui/guides/watering_diagram"
height: 48
ascent: 40
fallback: "<aqua>[Watering Diagram]</aqua>"
```
- **Texture path normalization**: `Key texture` (e.g., `croppy:gui/guides/watering_diagram`) compiles to Minecraft bitmap `file` `"croppy:gui/guides/watering_diagram.png"` and maps to ZIP asset path `assets/croppy/textures/gui/guides/watering_diagram.png`. Trailing `.png` in YAML is accepted and normalized cleanly before `Key` validation; path traversal (`..`) or uppercase characters are rejected fail-fast.
- **Validation**: `height` MUST be in `[1, 256]`, and `ascent` MUST satisfy `ascent <= height` (Minecraft client rejects bitmap providers where `ascent > height`). `ascent` may be negative (valid in Minecraft for lowering glyphs below baseline).

### 3. Strict JSON Font Compilation (`GlyphFontCompiler` in `croppy-core`)
- Generates `<stagingRoot>/assets/croppy/font/glyphs.json` with UTF-8 encoding and `\uXXXX` escaped single-character entries.
- Always emits the `space` provider (`U+F700`–`U+F70F`) first, followed by one `bitmap` provider per glyph in deterministic `Key` order:
  ```json
  {
    "providers": [
      {
        "type": "space",
        "advances": {
          "\uF700": -1, "\uF701": -2, "\uF702": -4, "\uF703": -8,
          "\uF704": -16, "\uF705": -32, "\uF706": -64, "\uF707": -128,
          "\uF708": 1, "\uF709": 2, "\uF70A": 4, "\uF70B": 8,
          "\uF70C": 16, "\uF70D": 32, "\uF70E": 64, "\uF70F": 128
        }
      },
      {
        "type": "bitmap",
        "file": "croppy:gui/guides/watering_diagram.png",
        "ascent": 40,
        "height": 48,
        "chars": ["\uE000"]
      }
    ]
  }
  ```
- Also provides `GlyphFontCompiler.encodeShift(int pixels)` in `croppy-core`, decomposing any integer pixel shift (clamped to `[-1024, 1024]`) into the minimal sequence of `U+F700`–`U+F70F` characters.
- Wired into `PaperResourcePackService.buildPackAsync()` using a temporary staging directory (identical pattern to `ResourcePackLangCompiler`) whenever `GlyphRegistry` is non-empty OR unconditionally so `<shift:N>` always works when the companion pack is loaded. Generating `assets/croppy/font/glyphs.json` unconditionally (containing at least the `space` provider) ensures `<shift:N>` works even when zero custom bitmap glyphs are registered.
- Post-build validation `validateGlyphTextures(GlyphRegistry, Path outputZip, CroppyLogger)` inspects the compiled ZIP and logs a clear `WARN` naming the glyph key and expected `assets/<ns>/textures/<val>.png` entry if any texture is missing, without aborting pack compilation.

### 4. Per-Player Pack Status & `GlyphDisplayMode`
- `PaperResourcePackService` tracks `Set<UUID> loadedPackPlayers = ConcurrentHashMap.newKeySet()`:
  - `PlayerResourcePackStatusEvent`: adds UUID on `SUCCESSFULLY_LOADED`; removes UUID on `DECLINED`, `FAILED_DOWNLOAD`, `FAILED_RELOAD`, `INVALID_URL`, `DISCARDED`.
  - `PlayerQuitEvent`: removes UUID to prevent memory leaks.
- `ResourcePackService#hasLoadedPack(UUID playerId)` returns `loadedPackPlayers.contains(playerId)` (default `false` on the interface).
- `config.yml` adds `resource-pack.glyph-mode` parsed into `GlyphDisplayMode`:
  - `AUTO` (default): render bitmap glyph if `playerId != null && resourcePackService.hasLoadedPack(playerId)`, otherwise render `fallback`.
  - `ALWAYS_GLYPH`: always render bitmap glyphs (for networks serving the compiled pack via proxy, ItemsAdder, Oraxen, or external server.properties).
  - `ALWAYS_FALLBACK`: always render `fallback` (or omit `<shift:N>`), useful for debugging or text-only servers.

### 5. Isolated MiniMessage Tag Resolution (`GlyphTagResolver`)
- Exposed via `GlyphTagResolver.create(GlyphRegistry, boolean useGlyphs, String defaultNamespace, MiniMessage fallbackParser)`.
- Registered automatically in `PaperMessageService` (evaluating `useGlyphs` per `Audience` — `Player` UUID vs console) and in `PaperMenuRenderer` (using the viewing player from `holder.getContext()`).
- **Tag syntax**:
  - `<glyph:croppy:guide/watering>` -> `args` pops `"croppy"` and `"guide/watering"` -> `Key.of("croppy", "guide/watering")`.
  - `<glyph:guide/watering>` -> `args` pops `"guide/watering"` (no second arg) -> `Key.of(defaultNamespace, "guide/watering")`.
  - `<shift:-16>` or `<shift:24>` -> parses integer shift; if `useGlyphs`, inserts `Component.text(GlyphFontCompiler.encodeShift(px)).font(GLYPH_FONT)`; otherwise inserts `Component.empty()`.
- **Component isolation**:
  - Active glyph inserts `Tag.selfClosingInserting(Component.text(String.valueOf(codepoint)).font(GLYPH_FONT).color(NamedTextColor.WHITE))` where `GLYPH_FONT = net.kyori.adventure.key.Key.key("croppy", "glyphs")`.
  - Fallback inserts `Tag.selfClosingInserting(fallback.isEmpty() ? Component.empty() : fallbackParser.deserialize(fallback))`.
  - Unknown glyph key logs a deduplicated warning (or returns `Component.empty()` safely without throwing or crashing MiniMessage parsing).
  - Note: `fallbackParser` MUST NOT recursively invoke `<glyph:...>` to prevent infinite recursion if a fallback string accidentally contains a glyph tag.

### 6. Addon Lifecycle Integration
- `AddonResourceCategory.GLYPHS` (`"glyphs"`, default extract `false`) is added to `AddonResourceCategory`, `PluginConfig`, and `config.yml`.
- `PaperAddonContext` wraps `GlyphRegistry` in a tracked proxy (same pattern as `MenuRegistry` / `InteractionRegistry`) so both declarative `glyphs/*.yml` and programmatic Java addon registrations are tracked in `registeredGlyphs` and purged cleanly during `AddonDecommissioner` Phase 4.
- `CroppyPlugin` loads core `glyphs/*.yml` from `plugins/Croppy/glyphs/` (if present) and preserves addon-owned glyphs during core reload via `PaperAddonManager.getAddonOwnedGlyphKeys()`.

## Risks / Trade-offs
- **Codepoint shifts when addons are added/removed**: Because codepoints are computed deterministically from sorted active keys, adding or removing an addon changes codepoints and requires rebuilding the resource pack (`/croppy pack build`). -> *Mitigation*: Document this clearly and note that `/croppy pack build` already runs when addons change; glyphs are never persisted to disk as raw Unicode codepoints (always stored as symbolic `<glyph:ns:id>` tags).
- **Written book black-silhouette trap**: Book text defaults to black (`#000000`), which multiplies bitmap colors to black unless explicitly set to `WHITE`. -> *Mitigation*: `GlyphTagResolver` unconditionally sets `.color(NamedTextColor.WHITE)` on every rendered bitmap glyph component.
- **External resource pack hosts**: Servers distributing the unified pack via Velocity/Bungee or third-party pack plugins won't trigger Paper's `PlayerResourcePackStatusEvent` for Croppy's pack. -> *Mitigation*: `resource-pack.glyph-mode: ALWAYS_GLYPH` lets those servers force glyph rendering cleanly.
