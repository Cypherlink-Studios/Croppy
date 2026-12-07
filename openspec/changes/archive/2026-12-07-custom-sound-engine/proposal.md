# Proposal

## Why

Croppy's player-facing audio feedback is currently fragmented across hardcoded vanilla `org.bukkit.Sound` enum calls and broken `Registry.SOUNDS.get(...)` lookups in station listeners and tickers, which silently drop custom resource pack sound keys (`croppy:*`) as well as legacy uppercase YAML identifiers (`BLOCK_FIRE_EXTINGUISH`, `ENTITY_GENERIC_BURN`). Introducing a declarative, resource-pack-aware sound engine now fixes custom audio playback for stations and core gameplay, establishes a clean YAML/API contract for addons (`brewery`, `coffee`, `cuisine`), and enables incremental addition of custom `.ogg` assets without ever causing silence for players who lack the pack or before individual `.ogg` files are bundled.

## What Changes

- Introduce a pure Java 21 sound definition model, thread-safe `SoundRegistry`, `SoundKeyNormalizer`, `SoundPlaybackMode` (`AUTO`, `ALWAYS_CUSTOM`, `ALWAYS_FALLBACK`), and declarative `YamlSoundLoader` for `sounds/*.yml` definitions across `croppy-api` and `croppy-core`.
- Extend `StationDefinition` (backward-compatibly) and `YamlStationLoader` with an optional `sounds:` event mapping (`place`, `break`, `insert`, `extract`, `serve`, `manual_step`, `empty`, `inspect`) so individual core and addon stations can override default interaction sounds declaratively.
- Add `PaperSoundService` in `croppy-paper` using string-based Paper sound playback (`SoundCategory` + per-player pack/asset resolution) and migrate all core station and gameplay sound dispatchers (`StationInteractListener`, `StationBlockListener`, `PaperStationTicker`, `PaperMenuListener`, `VirtualInteractionPacketListener`, `WateringListener`, `FertilizerListener`, `PlateWashListener`, `RecipeBookItemListener`, `DiscoveryFeedbackHelper`, `StationExperimentationHandler`) to route through it.
- Extend `PaperResourcePackService` and `ResourcePackService` to inspect compiled `assets/<namespace>/sounds.json` entries during pack builds, warn on missing `.ogg` files without failing compilation, and expose `hasAvailableSound(Key)` so `AUTO` mode falls back to vanilla whenever a player lacks the resource pack OR a specific custom sound's `.ogg` is not yet bundled in the active pack.
- Extend the addon system with `AddonResourceCategory.SOUNDS` (`addons.extraction.sounds`, defaulting to `false`), `AddonContext.getSoundRegistry()`, declarative `sounds/*.yml` discovery with disk-override precedence, reload ownership preservation, and Phase 4 decommissioning cleanup.
- Ship initial core declarative sound catalogs (`sounds/stations.yml` and `sounds/gameplay.yml`) covering Croppy's core stations (`cooking_pot`, `skillet`, `stove`) and player interactions with vanilla fallbacks, plus `resource-pack.sound-mode: "AUTO"` in `config.yml` and an audio asset guide under `resourcepack/` for upcoming hybrid-style CC0 `.ogg` assets.
- **Out of Scope**: Bundling the final curated `.ogg` audio files themselves and migrating `Croppy-addons` content packs (`brewery`, `coffee`, `cuisine`) to custom audio assets (those will plug into this engine incrementally in follow-up work).

## Capabilities

### New Capabilities
- `sound-engine`: Declarative `sounds/*.yml` registry, key normalization (custom, namespaced vanilla, and legacy enum identifiers), configurable `resource-pack.sound-mode` playback resolution with per-player pack and bundled-asset fallback, and unified spatial/personal audio dispatch across stations, processes, rules, menus, and gameplay listeners.

### Modified Capabilities
- `crafting-stations`: Add optional per-station `sounds:` event overrides (`place`, `break`, `insert`, `extract`, `serve`, `manual_step`, `empty`, `inspect`) on `StationDefinition`, station placement/destruction audio feedback, and sound-engine routing for station interactions and ambient loops.
- `companion-resource-pack`: Validate `assets/<namespace>/sounds.json` references against bundled `.ogg` files during pack compilation and expose compiled custom sound availability (`ResourcePackService.hasAvailableSound(Key)`) for safe zero-silence fallback.
- `addon-system`: Add `AddonResourceCategory.SOUNDS` (`addons.extraction.sounds`), `AddonContext.getSoundRegistry()`, declarative `sounds/*.yml` discovery with disk-override precedence, reload preservation, and Phase 4 decommissioning cleanup.

## Impact

- **`croppy-api`**: New `dev.darkblade.croppy.api.sound` package (`SoundCategory`, `SoundPlaybackMode`, `SoundDefinition`, `SoundRegistry`, `SoundService` / `StationSoundEvent`), backward-compatible `sounds` map on `StationDefinition`, default `getSoundRegistry()` on `AddonContext`, and default `hasAvailableSound(Key)` on `ResourcePackService`. Zero external dependencies preserved.
- **`croppy-core`**: New `dev.darkblade.croppy.core.sound` package (`DefaultSoundRegistry`, `YamlSoundLoader`, `SoundKeyNormalizer`), `CroppyCore` registry registration, `AddonResourceCategory.SOUNDS`, and `YamlStationLoader` `sounds:` parsing. Zero Bukkit/Paper imports preserved.
- **`croppy-paper`**: New `PaperSoundService`, `PaperResourcePackService` `sounds.json`/`.ogg` scanner & validator, `PluginConfig` `sound-mode` support, `PaperAddonManager`/`PaperAddonContext`/`AddonDecommissioner` sound lifecycle integration, migration of station/menu/gameplay listeners and `PaperStationTicker`, and default `sounds/stations.yml`, `sounds/gameplay.yml`, and `config.yml` entries.
- **`resourcepack/`**: Documentation/template guidance for `assets/croppy/sounds.json` and Mono 44.1 kHz `.ogg` asset paths; no breaking changes to existing pack assets.
