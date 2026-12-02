# Tasks

## 1. API Contracts (`croppy-api`)

- [x] 1.1 Add `PaintingDefinition` record (`key`, `assetId`, `width`, `height`, `title`, `author`, `placeable`) and `PaintingRegistry` interface in `dev.darkblade.croppy.api.painting`, validating `width` and `height` in `[1, 16]` and non-null keys; verify compilation with `.\gradlew.bat :croppy-api:test`.
- [x] 1.2 Add `default PaintingRegistry getPaintingRegistry()` on `AddonContext` and extend `ItemDefinition` with an optional `Key paintingVariant` (`getPaintingVariant()`) plus backward-compatible constructor overloads; verify `:croppy-api:compileJava` succeeds without breaking existing callers.

## 2. Core Domain & YAML Loaders (`croppy-core`)

- [x] 2.1 Implement `DefaultPaintingRegistry` and `YamlPaintingLoader` in `dev.darkblade.croppy.core.painting` (supporting `id`, `asset-id`/`asset_id` defaulting to `id`, `width`, `height`, `title`, `author`, and `placeable` defaulting to `false`), plus unit tests covering valid parsing, defaults, out-of-range dimensions, and duplicate keys via `.\gradlew.bat :croppy-core:test`.
- [x] 2.2 Add `AddonResourceCategory.PAINTINGS` (`"paintings"`, `"paintings/"`, `true`) and extend `YamlItemLoader` to parse optional `painting-variant` / `painting_variant` into `ItemDefinition`, adding unit tests for category lookup, extraction policy defaults, and item painting binding via `.\gradlew.bat :croppy-core:test`.

## 3. Paper Bootstrap & Registry Integration (`croppy-paper`)

- [x] 3.1 Implement `BootstrapPaintingScanner` (reading `plugins/Croppy/paintings/` and `plugins/Croppy/addons/` JAR/ZIP/directory `paintings/*.yml` with disk-override precedence and namespace checks, without instantiating `AddonClassLoader`) and unit tests with temp JAR/directory fixtures via `.\gradlew.bat :croppy-paper:test`.
- [x] 3.2 Implement `CroppyBootstrap implements PluginBootstrap` and register `bootstrapper: dev.darkblade.croppy.platform.paper.CroppyBootstrap` in `croppy-paper/src/main/resources/paper-plugin.yml`, registering valid variants via `RegistryEvents.PAINTING_VARIANT` (`compose()` on 1.21.6–1.21.11, `freeze()` on 1.21.4–1.21.5) and `placeable: true` variants via `LifecycleEvents.TAGS.postFlatten(RegistryKey.PAINTING_VARIANT)` (`PaintingVariantTagKeys.PLACEABLE`) while catching per-entry errors safely; verify `.\gradlew.bat :croppy-paper:compileJava` against `1.21.4-R0.1-SNAPSHOT`.
- [x] 3.3 Wire `BootstrapPaintingRegistryBridge` into `CroppyPlugin`, `CroppyCore` / `PaintingRegistry`, `PaperAddonManager`, and `PaperAddonContext` (`AddonOwnedRegistry.PAINTING`), and emit restart-required warnings during `/croppy reload` and `/croppy addon reload` when on-disk painting definitions diverge from the bootstrap snapshot; verify with unit tests in `.\gradlew.bat :croppy-paper:test`.

## 4. Targeted Placement & Resource Pack Diagnostics (`croppy-paper`)

- [x] 4.1 Update `ItemFactory` to persist `croppy:painting_variant` in PDC when `ItemDefinition.getPaintingVariant()` is present, and implement `PaperPaintingListener` (`HangingPlaceEvent`) to apply `painting.setArt(art, false)` via `RegistryAccess.registryAccess().getRegistry(RegistryKey.PAINTING_VARIANT)`—canceling placement and sending a localized MiniMessage warning (adding locale keys in `en-US.yml` / `es-ES.yml`) if wall space is insufficient; verify with unit tests for PDC persistence and placement handling.
- [x] 4.2 Extend `PaperResourcePackService` pack compilation/audit to verify that every registered `PaintingDefinition`'s `assetId` resolves to `assets/<namespace>/textures/painting/<value>.png` in the compiled pack, logging a diagnostic warning when missing; verify with a unit test in `.\gradlew.bat :croppy-paper:test`.

## 5. Cross-Version Verification

- [x] 5.1 Run full `.\gradlew.bat test` and `openspec validate addon-custom-paintings` confirming zero failures across all modules.
- [x] 5.2 Smoke-test a sample addon painting (`placeable: true` and `placeable: false` + targeted `minecraft:painting` item) on both Paper 1.21.4 and Paper 1.21.11 servers to confirm `RegistryEvents.PAINTING_VARIANT.freeze()`, `PaintingVariantTagKeys.PLACEABLE`, and client rendering via the unified resource pack.
