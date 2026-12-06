# Tasks: Declarative Glyph Engine

## 1. Pure-Java Glyph API (`croppy-api`)
- [x] 1.1 Create `GlyphDefinition` record (`Key key`, `Key texture`, `int height`, `int ascent`, `String fallback`) with fail-fast validation (`height` in `[1, 256]`, `ascent <= height`, non-null keys, normalized non-null fallback) and helper methods (`textureResourcePath()`, `fontFileReference()`) plus unit tests (`GlyphDefinitionTest`).
- [x] 1.2 Create `GlyphDisplayMode` enum (`AUTO`, `ALWAYS_GLYPH`, `ALWAYS_FALLBACK`) with safe `parse(String)` helper and `GlyphRegistry` interface (`extends Registry<GlyphDefinition>, Service`) adding `Optional<Character> getCodepoint(Key)` and `Map<Key, Character> getAssignedCodepoints()`.
- [x] 1.3 Add backwards-compatible default methods `AddonContext.getGlyphRegistry()` and `ResourcePackService.hasLoadedPack(UUID)`.

## 2. Core Glyph Engine & Font Compiler (`croppy-core`)
- [x] 2.1 Implement thread-safe `DefaultGlyphRegistry` assigning deterministic PUA codepoints starting at `U+E000` in sorted `Key` order, skipping reserved shift ranges `U+F700–U+F7FF` and `U+F800–U+F8FF`, and wire it into `CroppyCore` (service map + getter).
- [x] 2.2 Implement `YamlGlyphLoader` supporting single-glyph and multi-glyph (`glyphs:`) YAML files, `.png` suffix normalization, default namespace fallback, and fail-fast error diagnostics.
- [x] 2.3 Implement `GlyphFontCompiler` writing strict UTF-8 JSON `assets/croppy/font/glyphs.json` with binary power-of-two `space` shift provider (`U+F700–U+F70F` for `±1` to `±128` px) and deterministic `bitmap` providers, plus `GlyphFontCompiler.encodeShift(int pixels)`.
- [x] 2.4 Add `AddonResourceCategory.GLYPHS` (`"glyphs"`, default `false`) and write comprehensive JUnit 5 tests in `croppy-core` (`DefaultGlyphRegistryTest`, `YamlGlyphLoaderTest`, `GlyphFontCompilerTest`).

## 3. Paper Resource Pack, Config & Addon Lifecycle (`croppy-paper`)
- [x] 3.1 Add `resource-pack.glyph-mode` (`AUTO` default) and `addons.extraction.glyphs` (`false` default) to `config.yml` and `PluginConfig`.
- [x] 3.2 Update `PaperResourcePackService` to invoke `GlyphFontCompiler` inside `buildPackAsync()`, run post-build `validateGlyphTextures(GlyphRegistry, Path, CroppyLogger)` against the compiled ZIP, track `loadedPackPlayers` on `PlayerResourcePackStatusEvent` and `PlayerQuitEvent`, and implement `hasLoadedPack(UUID)`.
- [x] 3.3 Integrate core `glyphs/*.yml` loading and addon-preserving core reload in `CroppyPlugin`, and wire addon `glyphs/*.yml` discovery (JAR + disk override), tracked `AddonContext.getGlyphRegistry()` proxy, `getAddonOwnedGlyphKeys()`, and Phase 4 cleanup in `PaperAddonManager`, `PaperAddonContext`, and `AddonDecommissioner`.

## 4. MiniMessage Tag Resolution & Rendering (`croppy-paper`)
- [x] 4.1 Implement `GlyphTagResolver` resolving `<glyph:ns:id>`, `<glyph:id>`, and `<shift:N>` with isolated `croppy:glyphs` font + `NamedTextColor.WHITE` styling when active, MiniMessage `fallback` (non-recursive) + empty `<shift>` when inactive, and graceful unknown-key handling.
- [x] 4.2 Wire `GlyphTagResolver` into `PaperMessageService` (audience-aware pack check + `GlyphDisplayMode`) and `PaperMenuRenderer` (viewer-aware menu titles and slot item names/lore).

## 5. Verification & Tests
- [x] 5.1 Write JUnit 5 unit/integration tests in `croppy-paper` covering `GlyphTagResolverTest`, `PaperResourcePackService` pack status tracking & glyph ZIP compilation/texture validation, `PluginConfig` glyph-mode parsing, and addon glyph loading/decommissioning.
- [x] 5.2 Run `.\gradlew.bat test` and `openspec validate --all`, verifying 0 failures across all modules and specs.
