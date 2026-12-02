# Proposal: Addon Custom Paintings

## Why

Croppy and its addons (`Croppy-addons`) currently rely on custom `ItemStack` models (`item_model` + PDC) and virtual PacketEvents displays for blocks and stations, but lack native decorative artwork support. Paper 1.21.4+ exposes `RegistryEvents.PAINTING_VARIANT` and `PaintingVariantRegistryEntry.Builder` as a public, NMS-free way to register custom `Art` painting variants synchronized directly to clients and rendered from companion resource pack textures. Supporting declarative custom paintings in Croppy and its addons enables thematic artwork (e.g., vineyard, tavern, café, or culinary paintings) without brittle NMS hacks or requiring a Paper API bump beyond 1.21.4.

## What Changes

- Introduce a pure domain model (`PaintingDefinition`, `PaintingRegistry`) in `croppy-api` and YAML loader/default registry (`YamlPaintingLoader`, `DefaultPaintingRegistry`) in `croppy-core` for `paintings/*.yml` definitions.
- Add `AddonResourceCategory.PAINTINGS` (`paintings/`) to the addon resource extraction and discovery pipeline, allowing both JAR/ZIP addons and directory addons under `plugins/Croppy/addons/` (as well as host `plugins/Croppy/paintings/`) to declare custom painting variants with optional disk-override precedence.
- Introduce `CroppyBootstrap implements PluginBootstrap` wired via `bootstrapper:` in `paper-plugin.yml`, scanning host and addon `paintings/*.yml` definitions during server bootstrap, validating inputs before mutation, and registering variants via `RegistryEvents.PAINTING_VARIANT.freeze()` while conditionally adding variants with `placeable: true` to `PaintingVariantTagKeys.PLACEABLE` via `LifecycleEvents.TAGS.postFlatten(RegistryKey.PAINTING_VARIANT)`.
- Bridge bootstrap-registered variants into `CroppyPlugin` at startup (`PaintingRegistry` + `AddonContext.getPaintingRegistry()`) and detect/warn during `/croppy reload` or addon hard-reload when painting definitions change on disk (since Paper registry modifications require a server restart).
- Extend `ItemDefinition` (`painting-variant` / `painting_variant`), `ItemFactory` (`croppy:painting_variant` PDC), and a `HangingPlaceEvent` listener so `minecraft:painting` items (including craftable or catalog items) can place a specific custom painting variant on walls across Minecraft 1.21.4–1.21.11 without relying on `1.21.5+`-only item data components.
- Leverage the existing companion resource pack addon merger (`assets/<namespace>/textures/painting/<asset_id>.png`) and add pack build/audit diagnostics when a registered painting variant lacks a matching texture in the compiled pack.

## Capabilities

### New Capabilities
- `custom-paintings`: Domain model, YAML definition schema, Paper bootstrap registry integration (`PAINTING_VARIANT` + `placeable` tag), restart-bound lifecycle diagnostics, and targeted painting item placement.

### Modified Capabilities
- `addon-system`: Add `PAINTINGS` (`paintings/`) as a declarative addon resource category discovered during bootstrap and tracked on `AddonContext` / `PaperAddonManager`, including disk-override precedence and reload restart-required warnings.
- `companion-resource-pack`: Validate painting texture availability under `assets/<namespace>/textures/painting/<asset_id>.png` during companion resource pack builds when custom paintings are registered.
- `item-registry`: Add optional `painting-variant` (`painting_variant`) metadata on `ItemDefinition` and `ItemFactory` PDC tagging to bind `minecraft:painting` items to a specific custom painting variant.

## Impact

- **`croppy-api`**: New `dev.darkblade.croppy.api.painting` package (`PaintingDefinition`, `PaintingRegistry`), `AddonContext.getPaintingRegistry()` default method, and backward-compatible `paintingVariant` field/constructor on `ItemDefinition`.
- **`croppy-core`**: New `dev.darkblade.croppy.core.painting` package (`YamlPaintingLoader`, `DefaultPaintingRegistry`), `AddonResourceCategory.PAINTINGS`, `YamlItemLoader` parsing for `painting-variant`, and unit tests.
- **`croppy-paper`**: `paper-plugin.yml` `bootstrapper` entry, `CroppyBootstrap`, `BootstrapPaintingScanner`, `PaperPaintingListener` (`HangingPlaceEvent`), `CroppyPlugin` / `PaperAddonManager` / `PaperAddonContext` wiring, `ItemFactory` PDC application, and `PaperResourcePackService` painting texture diagnostics.
- **Compatibility**: Targets `paperApiVersion = 1.21.4-R0.1-SNAPSHOT` using `.freeze()` and `LifecycleEvents.TAGS.postFlatten`, with runtime verification required on Paper 1.21.4 and 1.21.11.
