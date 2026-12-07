# Technical Design: Custom Sound Engine

## Context

See `proposal.md` for motivation and scope. Croppy currently triggers player and station audio directly across 10+ Paper classes via a mix of hardcoded `org.bukkit.Sound` enum constants, `org.bukkit.Registry.SOUNDS.get(NamespacedKey)` lookups (which return `null` for custom resource-pack keys and uppercase legacy enum names), and raw string `playSound` calls. Meanwhile, Croppy already has a proven hexagonal pattern in `glyph-engine` (`GlyphRegistry` + `YamlGlyphLoader` + `AddonResourceCategory` + `ResourcePackService.hasLoadedPack(UUID)` + build-time ZIP asset validation).

Key constraints:
- `croppy-api` MUST remain pure Java 21 with zero external dependencies.
- `croppy-core` MUST remain free of Bukkit/Paper/Adventure imports (SnakeYAML + `croppy-api` only).
- All Paper `World` / `Player` sound playback calls MUST execute on the server main thread; resource pack compilation and ZIP inspection run asynchronously.
- Minecraft 1.21.4–1.21.11 spatial audio requires Mono 44.1 kHz Ogg Vorbis `.ogg` files declared in `assets/<namespace>/sounds.json`, and `DefaultResourcePackCompiler` already merges `assets/<namespace>/**` from core and addons without collision.
- The companion resource pack is optional (`resource-pack.delivery.required: false` by default), and curated `.ogg` files will be added incrementally after the engine lands; therefore **zero silence** is mandatory both for players without the pack and for sounds whose `.ogg` is not yet bundled.

## Goals / Non-Goals

**Goals:**
- Provide a unified, declarative `SoundRegistry` (`sounds/*.yml`) and `SoundService` across `croppy-api`, `croppy-core`, and `croppy-paper`.
- Eliminate all broken `Registry.SOUNDS.get(...)` lookups and hardcoded vanilla `Sound.*` calls across core stations and gameplay listeners.
- Normalize legacy uppercase enum names (`BLOCK_FIRE_EXTINGUISH`), shorthand vanilla names (`block.fire.extinguish`), and custom namespaced keys (`croppy:station.skillet.sizzle`, `croppy_cuisine:station.parrilla.sizzle`) consistently.
- Support per-player custom vs vanilla fallback resolution in `AUTO` mode using both `ResourcePackService.hasLoadedPack(UUID)` and compiled pack sound availability (`ResourcePackService.hasAvailableSound(Key)`).
- Allow individual core and addon stations to override lifecycle/interaction sounds declaratively via an optional `sounds:` mapping in `stations/*.yml`.
- Validate `assets/<namespace>/sounds.json` references against `.ogg` files inside the compiled pack ZIP during `/croppy pack build` and startup builds.

**Non-Goals:**
- Generating `assets/<namespace>/sounds.json` from YAML (Minecraft's `sounds.json` supports weighted variants, `stream`, `preload`, `attenuation_distance`, and `subtitle` keys natively and stays hand-authored in `resourcepack/assets/<ns>/sounds.json`).
- Bundling final `.ogg` audio files in this change (handled incrementally once the engine is verified).
- Migrating `Croppy-addons` content packs (`brewery`, `coffee`, `cuisine`) in this repository.

## Decisions

### 1. Declarative `SoundRegistry` (`sounds/*.yml`) vs Inline-Only Fallbacks
- **Decision**: Mirror `glyph-engine` with a thread-safe `SoundRegistry` (`DefaultSoundRegistry`) and `YamlSoundLoader` loading single-sound or multi-sound `sounds:` mappings from `sounds/*.yml` in core and enabled addons.
- **Rationale**: Centralizes `sound`, `fallback`, `category`, `volume`, `pitch`, `pitchVariance`, and `spatial` in one place per logical event key (e.g., `croppy:station.skillet.sizzle`). Station YAMLs, interaction `PLAY_SOUND`, process `PhaseSound`, rule `PLAY_SOUND`, and menu `SOUND` actions simply reference the logical key and automatically inherit fallback, category, and spatial playback without duplicating metadata. Addons register their own `sounds/*.yml` cleanly via `AddonResourceCategory.SOUNDS`.
- **Alternatives Considered**: Repeating `fallback:` inline in every station/process/rule/menu YAML — rejected because it duplicates fallback tables across dozens of files and provides no single registry for pack validation or addon ownership tracking.

### 2. Hand-Authored `sounds.json` + Build-Time Validation & Availability Index
- **Decision**: Keep `assets/<namespace>/sounds.json` as standard Minecraft JSON inside `resourcepack/` and addon `assets/`. During `PaperResourcePackService.buildPackAsync()`, parse every `assets/<namespace>/sounds.json` entry inside the compiled ZIP, check whether every referenced `.ogg` (`assets/<ns>/sounds/<path>.ogg`) exists in the ZIP, emit diagnostic `WARN` logs for missing `.ogg` assets (never aborting pack build), and record all valid sound keys (`<namespace>:<event_key>`) into an immutable `Set<Key>` exposed via `ResourcePackService.hasAvailableSound(Key)`.
- **Rationale**: Preserves full native `sounds.json` capabilities (variants, pitch/weight, `attenuation_distance`, subtitles) while guaranteeing zero silence during incremental audio curation: if `croppy:station.skillet.sizzle` is declared in `sounds/stations.yml` but its `.ogg` is not yet bundled in `croppy-unified-pack.zip`, `hasAvailableSound(key)` returns `false`, so `AUTO` mode automatically plays the vanilla fallback until the `.ogg` is added and the pack is rebuilt.
- **Alternatives Considered**: Auto-compiling `sounds.json` from YAML — rejected as unnecessary indirection over a well-understood Minecraft resource pack format.

### 3. Playback Resolution and `resource-pack.sound-mode`
- **Decision**: Add `resource-pack.sound-mode` (`AUTO`, `ALWAYS_CUSTOM`, `ALWAYS_FALLBACK`, defaulting to `AUTO`) mirroring `resource-pack.glyph-mode`.
  - `AUTO`: For a target player `P`, play `def.sound()` if `def.sound().namespace().equals("minecraft")` OR (`resourcePackService.hasLoadedPack(P)` AND `resourcePackService.hasAvailableSound(def.sound())`); otherwise play `def.fallback()` (if present).
  - `ALWAYS_CUSTOM`: Always send `def.sound()` regardless of Paper pack status or local ZIP availability (supports proxy/external resource pack hosting).
  - `ALWAYS_FALLBACK`: Always send `def.fallback()` (or `def.sound()` if it is already vanilla).
- **Spatial vs Personal Dispatch**:
  - When `spatial == true`: `PaperSoundService` resolves nearby online players in the target `World` within attenuation range (default `max(16.0, 16.0 * volume)` blocks, clamped to `64.0`) and sends `player.playSound(location, resolvedSoundString, bukkitCategory, volume, effectivePitch)` to each player individually so pack-enabled and non-pack players standing next to the same skillet each hear the right sound with 3D positional attenuation.
  - When `spatial == false`: sends `player.playSound(player.getLocation(), resolvedSoundString, bukkitCategory, volume, effectivePitch)` directly to the acting player.
- **Pitch Variance**: Optional `pitch_variance` (default `0.0f`, valid `[0.0, 0.5]`) applies subtle deterministic-range random jitter `pitch + random(-variance, +variance)` clamped to `[0.5, 2.0]` to keep frequent foley/UI interactions natural.

### 4. Key Normalization (`SoundKeyNormalizer`)
- **Decision**: Provide a pure Java `SoundKeyNormalizer` in `croppy-core` used by `YamlSoundLoader` and `PaperSoundService`:
  - Namespaced lowercase strings (`croppy:station.skillet.sizzle`, `minecraft:block.fire.extinguish`) are preserved as `Key`.
  - Unnamespaced dot-delimited strings (`block.grass.break`) default to namespace `minecraft`.
  - Legacy uppercase Bukkit enum names without colons or dots (`BLOCK_FIRE_EXTINGUISH`, `ENTITY_GENERIC_BURN`, `BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE`, `ENTITY_PLAYER_HURT_ON_FIRE`) are normalized via a curated prefix-aware mapping (`BLOCK_*`, `ENTITY_*`, `ITEM_*`, `UI_*`, `AMBIENT_*`, `WEATHER_*`, `MUSIC_*`) to lowercase dot-separated `minecraft:*` keys (preserving known multi-word vanilla segments such as `bubble_column`, `upwards_inside`, `brewing_stand`, `note_block`, `bone_meal`, `flintandsteel`, `sweet_berry_bush`, `pick_berries`, `lodestone_compass`, `iron_trapdoor`, `hurt_on_fire`, `item_frame`, `add_item`, `fill_success`, `page_turn`, `challenge_complete`, `chorus_fruit`, `generic`, `dispenser`, `campfire`, `grindstone`).
- **Rationale**: Existing core (`processes/*.yml`, `rules/*.yml`) and addon (`coffee/processes/*.yml`) YAMLs already contain uppercase enum identifiers; normalizing them keeps 100% backward compatibility without breaking existing configs.

### 5. Per-Station Declarative Sound Overrides
- **Decision**: Extend `StationDefinition` with `Map<String, Key> sounds` (immutable copy, empty by default, preserving all existing backward-compatible constructor overloads) and parse an optional `sounds:` mapping in `YamlStationLoader` (supporting canonical event keys defined in `StationSoundEvent`: `place`, `break`, `insert`, `extract`, `serve`, `manual_step`, `empty`, `inspect`, plus arbitrary custom event keys).
- **Resolution Precedence**:
  1. Explicit station override in `station.getDefinition().sounds().get(eventId)` (resolved through `SoundRegistry` if registered, else normalized raw sound key).
  2. Core default event key in `SoundRegistry` (e.g., `croppy:station.place`, `croppy:station.insert`, `croppy:station.serve`).
- **Ambient Loop Deduplication**: `PaperStationTicker` lines 322–342 currently hardcode boiling/sizzling sounds for `"pot"` and `"skillet"` that overlap with `stations/cooking_pot.yml` (`states[boiling].effects.sound`), `stations/skillet.yml` (`states[sizzling].effects.sound`), and `processes/*.yml`. Routing `PhaseEffects.sound()` through `PaperSoundService` and removing the redundant hardcoded `world.playSound(...)` calls in `PaperStationTicker` (while keeping particle effects intact) prevents double-playing boiling/sizzling sounds once `PhaseEffects` sound playback actually works!

### 6. Core Sound Catalog Layout
Bundled in `croppy-paper/src/main/resources/sounds/`:
- `sounds/stations.yml`:
  - `croppy:station.place`, `croppy:station.break`
  - `croppy:station.insert`, `croppy:station.extract`, `croppy:station.serve`, `croppy:station.manual_step`
  - `croppy:station.empty`, `croppy:station.inspect`
  - `croppy:station.cooking_pot.boil`, `croppy:station.skillet.sizzle`
  - `croppy:station.stove.burn`, `croppy:station.stove.ignite`, `croppy:station.stove.dial`
  - `croppy:station.burn_food`, `croppy:station.burn_hand`
  - `croppy:station.experiment.success`, `croppy:station.experiment.fail`
- `sounds/gameplay.yml`:
  - `croppy:tool.thermometer.read`
  - `croppy:tool.watering_can.fill`, `croppy:tool.watering_can.pour`, `croppy:tool.watering_can.empty`
  - `croppy:tool.fertilizer.apply`, `croppy:tool.fertilizer.fail`
  - `croppy:item.plate.wash`
  - `croppy:ui.recipe_book.open`, `croppy:ui.recipe.discover`, `croppy:ui.recipe.hint`

## Architecture Sketch

```text
  croppy-api (Pure Java 21)
  ├── api/sound/SoundCategory.java
  ├── api/sound/SoundPlaybackMode.java
  ├── api/sound/SoundDefinition.java (Keyed record)
  ├── api/sound/SoundRegistry.java (Registry + Service)
  ├── api/sound/SoundService.java (Port for playing logical/raw sounds)
  ├── api/sound/StationSoundEvent.java (Canonical station event constants)
  ├── api/station/StationDefinition.java (+ Map<String, Key> sounds)
  ├── api/addon/AddonContext.java (+ default getSoundRegistry())
  └── api/resourcepack/ResourcePackService.java (+ default hasAvailableSound(Key))

  croppy-core (Pure Java 21 + SnakeYAML)
  ├── core/sound/DefaultSoundRegistry.java
  ├── core/sound/SoundKeyNormalizer.java
  ├── core/sound/YamlSoundLoader.java
  ├── core/addon/AddonResourceCategory.java (+ SOUNDS)
  ├── core/station/YamlStationLoader.java (+ sounds: block)
  └── core/CroppyCore.java (wires DefaultSoundRegistry)

  croppy-paper (Paper 1.21.4–1.21.11)
  ├── platform/paper/sound/PaperSoundService.java
  ├── platform/paper/resourcepack/PaperResourcePackService.java (sounds.json + .ogg validator & index)
  ├── platform/paper/config/PluginConfig.java (+ sound-mode)
  ├── platform/paper/addon/* (discovery, extraction, reload preservation, Phase 4 cleanup)
  ├── platform/paper/station/* (StationInteractListener, StationBlockListener, PaperStationTicker)
  ├── platform/paper/menu/PaperMenuListener.java
  ├── platform/paper/display/VirtualInteractionPacketListener.java
  └── platform/paper/listener/* & discovery/* (Watering, Fertilizer, PlateWash, RecipeBook, Discovery)
```

## Risks / Trade-offs

- **Risk: Legacy uppercase sound names not covered by heuristic splitting** -> Mitigation: Cover every vanilla sound currently referenced in Croppy core and `Croppy-addons` (`BLOCK_FIRE_EXTINGUISH`, `BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE`, `BLOCK_CAMPFIRE_CRACKLE`, `BLOCK_GRINDSTONE_USE`, `BLOCK_BREWING_STAND_BREW`, `BLOCK_SWEET_BERRY_BUSH_PICK_BERRIES`, `ITEM_BUCKET_EMPTY`, `ENTITY_GENERIC_BURN`, `ENTITY_PLAYER_HURT_ON_FIRE`, etc.) in `SoundKeyNormalizer` with explicit unit tests, and fall back to dot-joining lowercased segments for unknown uppercase tokens.
- **Risk: Double audio on cooking pot / skillet after fixing `PaperStationTicker.renderPhaseEffects`** -> Mitigation: Remove the two redundant hardcoded `world.playSound` calls inside `PaperStationTicker.renderAmbientEffects` (lines 329 and 340) since `stations/cooking_pot.yml`, `stations/skillet.yml`, and `processes/*.yml` already declare periodic sounds declaratively; keep the ambient particle blocks untouched.
- **Risk: `sounds.json` parsing without adding new dependencies** -> Mitigation: `croppy-paper` already has Gson via Paper API (`com.google.gson.JsonParser`), which parses strict JSON cleanly with zero new Gradle dependencies.
- **Risk: Existing constructors in tests/addons break if `StationDefinition` signature changes** -> Mitigation: Keep every existing `StationDefinition` constructor overload intact, delegating to the canonical constructor with `Map.of()` for `sounds`.

## Migration Plan

1. Add `croppy-api` contracts and backward-compatible overloads (`SoundDefinition`, `SoundRegistry`, `SoundService`, `StationDefinition`, `AddonContext`, `ResourcePackService`).
2. Add `croppy-core` implementations (`DefaultSoundRegistry`, `SoundKeyNormalizer`, `YamlSoundLoader`, `AddonResourceCategory.SOUNDS`, `YamlStationLoader`) with unit tests.
3. Implement `PaperSoundService`, `PluginConfig.getSoundPlaybackMode()`, `PaperResourcePackService` `sounds.json` scanning/validation, and addon lifecycle integration.
4. Migrate all Paper listeners, tickers, menus, and default YAML definitions (`sounds/stations.yml`, `sounds/gameplay.yml`, `stations/*.yml`, `processes/*.yml`, `rules/*.yml`, `menus/stations/*.yml`, `config.yml`).
5. Add `resourcepack/assets/croppy/sounds/README.md` documenting exact `.ogg` paths, Mono 44.1 kHz conversion rules, and `sounds.json` template for subsequent audio curation.
6. Verify with `./gradlew.bat test` and `openspec validate --all`.
