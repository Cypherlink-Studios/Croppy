# sound-engine Specification

## Purpose

Provides a declarative, addon-extensible sound definition registry and unified playback engine that normalizes custom, vanilla, and legacy sound identifiers, resolves per-player custom vs vanilla fallback audio based on resource pack status and bundled asset availability, and dispatches spatial and personal sound effects cleanly across Croppy and its addons.

## Requirements

### Requirement: Declarative Sound Definition and YAML Loading
The system SHALL parse declarative sound definitions from `sounds/*.yml` (and nested YAML files) supporting both single-sound documents and multi-sound `sounds:` maps, validating mandatory fields (`sound`) and parameter bounds fail-fast (`volume > 0`, `pitch` in `[0.5, 2.0]`, `pitch_variance` in `[0.0, 0.5]`, valid `SoundCategory`, and valid namespaced keys).

#### Scenario: Loading a multi-sound YAML catalog
- **WHEN** `YamlSoundLoader` parses a YAML file declaring multiple entries under `sounds:` with `sound`, `fallback`, `category`, `volume`, `pitch`, `pitch_variance`, and `spatial`
- **THEN** the loader returns a `SoundDefinition` for each entry with the default namespace applied to unnamespaced IDs and defaults applied for omitted optional fields (`category: BLOCKS`, `volume: 1.0`, `pitch: 1.0`, `pitch_variance: 0.0`, `spatial: true`)

#### Scenario: Rejecting out-of-range volume or pitch
- **WHEN** a sound YAML definition declares `volume: 0.0` or `pitch: 3.5` or `pitch_variance: 0.8`
- **THEN** `SoundDefinition` / `YamlSoundLoader` rejects the entry with an `IllegalArgumentException` detailing the violated bound

#### Scenario: Rejecting missing sound target
- **WHEN** a sound YAML entry omits the `sound` field or provides a blank string
- **THEN** `YamlSoundLoader` rejects the entry with an `IllegalArgumentException`

### Requirement: Thread-Safe Sound Registry
The system SHALL maintain a thread-safe `SoundRegistry` storing `SoundDefinition` entries keyed by `Key`, supporting concurrent reads during tick loops and safe registration, unregistration, and reload clearing without corrupting active lookups.

#### Scenario: Registering and querying a sound definition
- **WHEN** `croppy:station.skillet.sizzle` is registered in `DefaultSoundRegistry`
- **THEN** `get(Key.of("croppy", "station.skillet.sizzle"))` returns `Optional.of(definition)` and `getAll()` exposes an immutable snapshot

#### Scenario: Unregistering an addon sound safely
- **WHEN** an addon sound key is unregistered from `DefaultSoundRegistry`
- **THEN** subsequent lookups for that key return `Optional.empty()` without affecting other registered sounds

### Requirement: Sound Key Normalization and Legacy Compatibility
The system SHALL normalize custom namespaced keys (`croppy:station.skillet.sizzle`), namespaced vanilla keys (`minecraft:block.fire.extinguish`), unnamespaced dot-delimited vanilla keys (`block.grass.break`), and legacy uppercase Bukkit enum names (`BLOCK_FIRE_EXTINGUISH`, `BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE`, `ENTITY_GENERIC_BURN`, `ENTITY_PLAYER_HURT_ON_FIRE`) into canonical lowercase `Key` values so custom and existing YAML configurations both play without silent failures.

#### Scenario: Normalizing a custom namespaced sound key
- **WHEN** `SoundKeyNormalizer.normalize("croppy:station.skillet.sizzle")` is invoked
- **THEN** it returns `Key.of("croppy", "station.skillet.sizzle")`

#### Scenario: Normalizing an unnamespaced dot-delimited vanilla sound
- **WHEN** `SoundKeyNormalizer.normalize("block.grass.break")` is invoked
- **THEN** it returns `Key.of("minecraft", "block.grass.break")`

#### Scenario: Normalizing legacy uppercase Bukkit enum sound names
- **WHEN** `SoundKeyNormalizer.normalize` is invoked with `"BLOCK_FIRE_EXTINGUISH"`, `"BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE"`, `"ENTITY_GENERIC_BURN"`, or `"ENTITY_PLAYER_HURT_ON_FIRE"`
- **THEN** it returns `minecraft:block.fire.extinguish`, `minecraft:block.bubble_column.upwards_inside`, `minecraft:entity.generic.burn`, and `minecraft:entity.player.hurt_on_fire` respectively

### Requirement: Configurable Playback Modes and Zero-Silence Fallback Resolution
The system SHALL provide a configurable `resource-pack.sound-mode` setting (`AUTO`, `ALWAYS_CUSTOM`, `ALWAYS_FALLBACK`, defaulting to `AUTO`) and resolve per-player playback strings cleanly without using `Registry.SOUNDS.get(...)` for custom keys, ensuring players never hear silence when they lack the companion resource pack or when a custom sound's `.ogg` asset is not yet bundled.

#### Scenario: Resolving custom sound in AUTO mode when pack and asset are ready
- **WHEN** `resource-pack.sound-mode` is `AUTO`, a player has loaded the companion resource pack (`hasLoadedPack == true`), and the compiled pack contains a valid entry for `croppy:station.skillet.sizzle` (`hasAvailableSound == true`)
- **THEN** the sound service dispatches `"croppy:station.skillet.sizzle"` to that player

#### Scenario: Falling back to vanilla in AUTO mode when player lacks the resource pack
- **WHEN** `resource-pack.sound-mode` is `AUTO` and a player has not loaded the companion resource pack (`hasLoadedPack == false`)
- **THEN** the sound service dispatches the definition's `fallback` vanilla sound (e.g., `"minecraft:block.fire.extinguish"`) to that player

#### Scenario: Falling back to vanilla in AUTO mode when custom OGG is not yet bundled
- **WHEN** `resource-pack.sound-mode` is `AUTO`, a player has loaded the companion resource pack (`hasLoadedPack == true`), and `croppy:station.skillet.sizzle` is not yet present with valid `.ogg` files in the compiled pack (`hasAvailableSound == false`)
- **THEN** the sound service dispatches the definition's `fallback` vanilla sound instead of sending an unmapped custom key

#### Scenario: Forcing custom sounds for externally hosted packs in ALWAYS_CUSTOM mode
- **WHEN** `resource-pack.sound-mode` is `ALWAYS_CUSTOM`
- **THEN** the sound service always dispatches `definition.sound()` regardless of `hasLoadedPack` or local ZIP sound availability

#### Scenario: Forcing vanilla fallbacks in ALWAYS_FALLBACK mode
- **WHEN** `resource-pack.sound-mode` is `ALWAYS_FALLBACK`
- **THEN** the sound service always dispatches `definition.fallback()` (or the sound itself if it is already in the `minecraft` namespace)

### Requirement: Unified Spatial and Personal Audio Dispatch
The system SHALL route station interactions, station placement/destruction, process phase effects, station state ambient effects, rule `PLAY_SOUND` actions, menu `SOUND` actions, crop interaction `PLAY_SOUND` actions, and core gameplay tool/discovery sounds through `SoundService` on the server main thread, dispatching spatial sounds per nearby viewer with individual pack fallback resolution and personal sounds to the acting player.

#### Scenario: Spatial broadcast with mixed pack and non-pack nearby players
- **WHEN** a spatial sound (`spatial: true`) for `croppy:station.skillet.sizzle` triggers at a station position with Player A (pack loaded, asset available) and Player B (pack not loaded) both within attenuation range
- **THEN** Player A receives `"croppy:station.skillet.sizzle"` at the station coordinates and Player B receives `"minecraft:block.fire.extinguish"` at the station coordinates, both with category `BLOCKS`

#### Scenario: Raw PLAY_SOUND referencing a registered logical sound key
- **WHEN** an interaction, rule, process phase, or menu action specifies `sound: "croppy:station.stove.ignite"` which is registered in `SoundRegistry`
- **THEN** `SoundService` resolves the registered definition (applying its fallback, category, and any explicit volume/pitch overrides from the action) rather than failing on `Registry.SOUNDS`

#### Scenario: Raw PLAY_SOUND referencing an unregistered custom sound key
- **WHEN** an addon interaction specifies an unregistered custom sound key `"winery:barrel.creak"` directly
- **THEN** `SoundService` plays `"winery:barrel.creak"` via the string sound API without throwing or silently dropping it through `Registry.SOUNDS`

### Requirement: Bundled Core Sound Catalogs
The system SHALL bundle default declarative sound catalogs (`sounds/stations.yml` and `sounds/gameplay.yml`) covering all core Croppy station interactions, station cooking/stove loops, burn alerts, experimentation feedback, thermometer inspection, watering cans, fertilizers, plate washing, and culinary compendium discovery, each paired with a vanilla fallback sound.

#### Scenario: Loading bundled core sound catalogs on startup
- **WHEN** Croppy initializes with default resources
- **THEN** `SoundRegistry` contains registered definitions for core station events (`croppy:station.place`, `croppy:station.break`, `croppy:station.insert`, `croppy:station.extract`, `croppy:station.serve`, `croppy:station.manual_step`, `croppy:station.empty`, `croppy:station.inspect`, `croppy:station.cooking_pot.boil`, `croppy:station.skillet.sizzle`, `croppy:station.stove.burn`, `croppy:station.stove.ignite`, `croppy:station.stove.dial`, `croppy:station.burn_food`, `croppy:station.burn_hand`, `croppy:station.experiment.success`, `croppy:station.experiment.fail`) and core gameplay events (`croppy:tool.thermometer.read`, `croppy:tool.watering_can.fill`, `croppy:tool.watering_can.pour`, `croppy:tool.watering_can.empty`, `croppy:tool.fertilizer.apply`, `croppy:tool.fertilizer.fail`, `croppy:item.plate.wash`, `croppy:ui.recipe_book.open`, `croppy:ui.recipe.discover`, `croppy:ui.recipe.hint`)
