# Proposal

## Why

Croppy currently compiles against `io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT` and configures its companion resource pack strictly for Minecraft `1.21.8` (`pack_format: 64`, `supported_formats: 63..64`). As servers adopt `1.21.9–1.21.11` (which removed `supported_formats` in favor of `min_format`/`max_format` and prepares to drop Paper's plugin remapper) or run earlier `1.21.4–1.21.7` builds—often with mixed `1.21.4–1.21.11` clients connected via ViaVersion/ViaBackwards—Croppy needs first-class, verified compatibility across the entire modern `item_model` era (`1.21.4–1.21.11`).

## What Changes

- **Gradle & Paper API Compilation Floor**:
  - **BREAKING (build baseline)**: Lower `compileOnly` and `testImplementation` `paper-api` dependency from `1.21.8-R0.1-SNAPSHOT` to `1.21.4-R0.1-SNAPSHOT` across `croppy-paper` and `croppy-integrations/*`, with an optional Gradle `-PpaperApiVersion` override so CI verifies compilation and unit tests against both `1.21.4` and `1.21.11`.
  - Remediate any APIs introduced after `1.21.4` or deprecated/changed through `1.21.11` (including ensuring zero reliance on Spigot-remapped internals for Paper `1.21.11` `-Dpaper.disablePluginRemapping=true` readiness).
- **Lifecycle Version Guards**:
  - Add startup server version verification in `CroppyPlugin` enforcing the `1.21.4` minimum floor and validating PacketEvents runtime compatibility.
- **Protocol & ViaVersion-Safe Virtual Displays**:
  - Centralize hardcoded entity metadata indices from `PacketEventsBlockRenderer` and `PacketEventsStationRenderer` into a `ServerVersion`-aware `DisplayMetadataLayout` provider, ensuring PacketEvents wrappers always encode against `ServerVersion` so ViaVersion/ViaBackwards translates cleanly to mixed `1.21.4–1.21.11` clients without double-translation.
  - Add defensive `ClientVersion` checks on player join to warn/handle unsupported `< 1.21.4` clients connecting via ViaBackwards.
- **Cross-Version Companion Resource Pack (`1.21.4–1.21.11`)**:
  - **MODIFIED**: Update `resourcepack/pack.mcmeta` to dual-bridge format metadata (`pack_format: 46`, `supported_formats: [46, 68]`, `min_format: [46, 0]`, `max_format: [75, 0]`) covering pack formats `46` (`1.21.4`) through `75` (`1.21.11`).
  - Audit and normalize `resourcepack/assets/croppy/items/*.json` (`oversized_in_gui` introduced in `1.21.6`) and model display blocks (`on_shelf` in `1.21.9+`) for warning-free loading across `1.21.4–1.21.11`.
- **Documentation, Metadata & CI**:
  - Update `openspec/config.yaml`, `docs/metadata.yml`, `README.md`, and `.github/workflows/build.yml` to declare and verify `1.21.4–1.21.11` compatibility.

## Capabilities

### New Capabilities
- None (compatibility adjustments fit cleanly within existing capabilities).

### Modified Capabilities
- `plugin-lifecycle`: Update Paper runtime scope from `1.21.8` to `1.21.4–1.21.11`, add server/PacketEvents version compatibility guard on startup, and ensure remapper-free readiness.
- `companion-resource-pack`: Replace `1.21.8`-only `pack_format: 64` requirement with cross-version `1.21.4–1.21.11` bridge metadata (`46..75`), normalize `items/*.json` schema compatibility (`oversized_in_gui`), and add `ClientVersion` checks during pack delivery for mixed ViaVersion clients.
- `virtual-3d-block-displays`: Require `ServerVersion`-indexed metadata resolution in PacketEvents dispatch so ViaVersion/ViaBackwards translates virtual `ItemDisplay` and `Interaction` entities accurately for mixed `1.21.4–1.21.11` clients.
- `station-virtual-displays`: Require `ServerVersion`-indexed metadata resolution for station `ItemDisplay`, `BlockDisplay`, `TextDisplay`, and `Interaction` packets to remain ViaVersion-safe across `1.21.4–1.21.11`.

## Impact

- **Build & CI**: `croppy-paper/build.gradle.kts`, `croppy-integrations/{papi,vault,worldguard}/build.gradle.kts`, `.github/workflows/build.yml`.
- **Platform Code (`croppy-paper`)**: `CroppyPlugin`, `PacketEventsBlockRenderer`, `PacketEventsStationRenderer`, `PaperResourcePackService`, `ItemFactory`, `BuiltInConsumeEffectHandlers` (if any `1.21.4`/`1.21.11` API shims are needed).
- **Resource Pack & Tooling**: `resourcepack/pack.mcmeta`, `resourcepack/assets/croppy/items/*.json`, `DefaultResourcePackCompilerTest`.
- **Docs & Metadata**: `openspec/config.yaml`, `docs/metadata.yml`, `README.md`, `AGENTS.md`, `docs/{en,es}/*`.
