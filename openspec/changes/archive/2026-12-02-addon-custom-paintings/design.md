# Design: Addon Custom Paintings

## Context

See [proposal.md](proposal.md) for motivation. Croppy already runs as a Paper plugin (`paper-plugin.yml` with `api-version: "1.21"`), compiles against `paper-api:1.21.4-R0.1-SNAPSHOT`, validates runtime versions `1.21.4` through `1.21.11` in `MinecraftVersionGuard`, and merges addon `assets/<namespace>/...` trees via `ResourcePackMerger` and `DefaultResourcePackCompiler`.

Inspection of `paper-api-1.21.4-R0.1-SNAPSHOT.jar` confirms:
1. `RegistryEvents.PAINTING_VARIANT` and `PaintingVariantRegistryEntry.Builder` (`width`, `height`, `title`, `author`, `assetId`) already exist in Paper 1.21.4.
2. In 1.21.4, `RegistryEventProvider` exposes `.freeze()` (`RegistryFreezeEvent`) rather than `.compose()` (introduced later in the 1.21.x cycle).
3. `PaintingVariantTagKeys.PLACEABLE` and `LifecycleEvents.TAGS.postFlatten(RegistryKey.PAINTING_VARIANT)` (`PostFlattenTagRegistrar<Art>`) are available in 1.21.4.
4. `DataComponentTypes.PAINTING_VARIANT` does not exist in Paper 1.21.4 (`DataComponentTypes` exposes item components up to 1.21.4).

## Goals / Non-Goals

**Goals:**
- Allow Croppy core (`plugins/Croppy/paintings/`) and addons (`plugins/Croppy/addons/<addon>/paintings/`) to declare custom painting variants in YAML (`paintings/*.yml`) using the same addon packaging, namespace isolation, and disk-override model as other `AddonResourceCategory` types.
- Keep `croppy-api` and `croppy-core` 100% free of Bukkit/Paper/Kyori imports.
- Compile cleanly against `paper-api:1.21.4-R0.1-SNAPSHOT` while supporting runtime execution on Paper 1.21.4–1.21.11.
- Allow per-variant control over `#minecraft:placeable` (`placeable: true|false`, default `false`).
- Support targeted `minecraft:painting` item placement across 1.21.4–1.21.11.

**Non-Goals:**
- Supporting runtime hot-registration or hot-unregistration of `PAINTING_VARIANT` entries without a server restart (prohibited by Paper's frozen registry lifecycle).
- Loading Java `AddonClassLoader`s or instantiating `CroppyAddon#onEnable` during `PluginBootstrap` (bootstrap happens before server plugins and `CroppyPlugin` initialize).
- Registering custom `BlockType` or `ItemType` via Paper Registry API (not supported by Paper).

## Decisions

### Decision 1: Pure YAML Discovery in `PluginBootstrap` (No Code-Addon Execution in Bootstrap)
- **Choice**: `CroppyBootstrap implements PluginBootstrap` reads `plugins/Croppy/paintings/` and scans `plugins/Croppy/addons/` (both directories and `.jar`/`.zip` archives, applying `plugins/Croppy/addons/<id>/paintings/` disk overrides) using `YamlAddonDescriptionLoader` + `YamlPaintingLoader` from `croppy-core`.
- **Rationale**: In Paper, `PluginBootstrap#bootstrap(BootstrapContext)` executes before `JavaPlugin#onEnable()`, before `PaperAddonManager` instantiates `AddonClassLoader`s, and before dependencies like `packetevents`, `Vault`, or `WorldGuard` are loaded. Reading declarative `addon.yml` + `paintings/*.yml` directly in bootstrap requires zero addon code execution and works identically for declarative packs and Java code addons.
- **Alternatives Considered**: Defining a new `AddonBootstrap` Java SPI executed inside `CroppyBootstrap`. Rejected for v1 because it complicates ClassLoader isolation/teardown before `CroppyPlugin` exists and offers no benefit over declarative `paintings/*.yml` + runtime `ItemDefinition`/`RecipeDefinition` bindings.

### Decision 2: Paper 1.21.4–1.21.11 Dual Bootstrap Event Compatibility (`freeze()` + `compose()`)
- **Choice**: Keep `paperApiVersion = 1.21.4-R0.1-SNAPSHOT`, resolve `RegistryEventProvider.class.getMethod("compose")` reflectively at bootstrap with fallback to `provider.freeze()`, and extract `WritableRegistry<Art, PaintingVariantRegistryEntry.Builder>` from `RegistryFreezeEvent` (1.21.4–1.21.5) or `RegistryComposeEvent` (1.21.6–1.21.11). Register `placeable: true` keys via `LifecycleEvents.TAGS.postFlatten(RegistryKey.PAINTING_VARIANT)`.
- **Rationale**: Paper 1.21.11 removed `RegistryEventProvider#freeze()` in favor of `#compose()`, whereas Paper 1.21.4 only provides `#freeze()`. Detecting `compose()` via the public interface at bootstrap lets a single JAR compiled against 1.21.4 run cleanly on both 1.21.4 and 1.21.11 servers without `NoSuchMethodError`.
- **Alternatives Considered**: Bumping `paperApiVersion` to `1.21.11` and calling `.compose()` directly. Rejected because `.compose()` does not exist on 1.21.4–1.21.5 servers.

### Decision 3: Bootstrap-to-Plugin Handoff via Static Snapshot Holder
- **Choice**: Store the immutable bootstrap registration summary (`BootstrapPaintingSnapshot`: committed `PaintingDefinition`s + owning addon ID/source + validation warnings) in a small thread-safe handoff holder in `croppy-paper` (`BootstrapPaintingRegistryBridge`), consumed by `CroppyPlugin#onEnable()` and `PaperAddonManager` to populate `PaintingRegistry`, track addon ownership, and emit warnings on `/croppy reload` or addon reload if disk files changed since bootstrap.
- **Rationale**: Paper creates `CroppyPlugin` after `CroppyBootstrap` finishes; `PluginBootstrap#createPlugin` is optional, and keeping a clean immutable snapshot bridge avoids coupling `CroppyPlugin`'s constructor signature to bootstrap internals.

### Decision 4: Targeted Painting Placement via PDC + `HangingPlaceEvent`
- **Choice**: Add optional `Key paintingVariant` to `ItemDefinition` (`painting-variant` / `painting_variant` in `YamlItemLoader`), store it in item PDC (`croppy:painting_variant`) inside `ItemFactory`, and listen to `HangingPlaceEvent` in `PaperPaintingListener` to call `painting.setArt(art, false)` when the placed `ItemStack` has that PDC key.
- **Rationale**: `DataComponentTypes.PAINTING_VARIANT` does not exist in Paper 1.21.4 API. Using PDC + `HangingPlaceEvent` works uniformly on 1.21.4 through 1.21.11, integrates seamlessly with `ItemFactory`, `/croppy item give`, `ItemCatalog`, and `crafting/*.yml`, and lets Croppy cleanly cancel placement with a MiniMessage warning when the wall lacks `width x height` space instead of silently falling back to a random 1x1 vanilla painting.
- **Alternatives Considered**: Setting `entity_data` NBT via reflection/NMS or `UnsafeValues`. Rejected to adhere to Croppy's strict zero-NMS rule.

### Decision 5: Addon Resource Extraction and Texture Diagnostics
- **Choice**: Add `AddonResourceCategory.PAINTINGS` (`paintings/`) to `croppy-core`, defaulting to `false` under `addons.extraction` (consistent with `items`, `crops`, `stations`, etc.), and extend `PaperResourcePackService` pack build validation to check that every registered `PaintingDefinition`'s `assetId` has a corresponding `assets/<ns>/textures/painting/<value>.png` in the compiled pack directory/zip, logging a warning if missing.
- **Rationale**: `ResourcePackMerger` and `DefaultResourcePackCompiler` already copy any `assets/<namespace>/**` files from addons, so no special painting texture merger is required—only validation to catch typos between YAML `asset-id` and PNG filenames.

## Risks / Trade-offs

- **Risk**: `RegistryEvents.PAINTING_VARIANT.freeze()` behavior or deprecation in Paper 1.21.11 runtime. → **Mitigation**: Validate both Paper 1.21.4 and Paper 1.21.11 in live server smoke tests during verification; isolate all Paper Registry API calls inside `CroppyBootstrap` so any future adapter adjustment is localized.
- **Risk**: Malformed YAML or duplicate keys inside `CroppyBootstrap` aborting server startup if exceptions escape the event handler. → **Mitigation**: Wrap per-file YAML parsing and per-entry registration validation (`1 <= width/height <= 16`, regex key validation, duplicate tracking) in `try-catch`, logging warnings and skipping bad entries before invoking `WritableRegistry#register`.
- **Risk**: Admins expecting `/croppy reload` or `/croppy addon reload` to load newly added paintings without restarting. → **Mitigation**: Compute/compare a lightweight fingerprint or definition set during reload and emit a clear localized warning whenever painting definitions on disk differ from the bootstrap snapshot.
- **Risk**: Players without the companion resource pack see missing/purple-black painting textures. → **Mitigation**: Document resource pack delivery requirement and log missing-texture diagnostics during `/croppy pack build`.
