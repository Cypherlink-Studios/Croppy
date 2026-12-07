# Tasks

## 1. Pure Java API Contracts (`croppy-api`)

- [x] 1.1 Create `dev.darkblade.croppy.api.sound` contracts (`SoundCategory`, `SoundPlaybackMode`, `SoundDefinition`, `SoundRegistry`, `SoundService`, and `StationSoundEvent`) with fail-fast validation (`volume > 0`, `pitch` in `[0.5, 2.0]`, `pitchVariance` in `[0.0, 0.5]`) and verify `./gradlew.bat :croppy-api:test` compiles and passes with zero external dependencies.
- [x] 1.2 Extend `StationDefinition` with an immutable `Map<String, Key> sounds` field (preserving all existing backward-compatible constructor overloads), add `default SoundRegistry getSoundRegistry()` to `AddonContext`, and add `default boolean hasAvailableSound(Key soundKey)` to `ResourcePackService`; verify `./gradlew.bat :croppy-api:compileJava` passes cleanly.

## 2. Core Sound Registry, Normalization & YAML Loaders (`croppy-core`)

- [x] 2.1 Implement `DefaultSoundRegistry` (`SimpleRegistry<SoundDefinition>`) and `SoundKeyNormalizer` (handling custom namespaced keys, dot-delimited vanilla keys, and legacy uppercase Bukkit enum names like `BLOCK_FIRE_EXTINGUISH`, `BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE`, `ENTITY_GENERIC_BURN`, `ENTITY_PLAYER_HURT_ON_FIRE`) with JUnit 5 tests in `DefaultSoundRegistryTest` and `SoundKeyNormalizerTest`; verify `./gradlew.bat :croppy-core:test` passes.
- [x] 2.2 Implement `YamlSoundLoader` supporting single-sound and multi-sound `sounds:` YAML files with default namespace resolution and fail-fast bounds validation, plus JUnit 5 tests in `YamlSoundLoaderTest`; verify `./gradlew.bat :croppy-core:test` passes.
- [x] 2.3 Wire `DefaultSoundRegistry` into `CroppyCore`, add `AddonResourceCategory.SOUNDS("sounds", "sounds/", true)`, and extend `YamlStationLoader` to parse the optional `sounds:` mapping on `stations/*.yml`; add unit tests in `YamlStationLoaderTest` and `AddonExtractionPolicyTest` and verify `./gradlew.bat :croppy-core:test` passes.

## 3. Resource Pack Sound Validation & Paper Playback Service (`croppy-paper`)

- [x] 3.1 Add `resource-pack.sound-mode` (`AUTO | ALWAYS_CUSTOM | ALWAYS_FALLBACK`, default `AUTO`) and `addons.extraction.sounds` (default `false`) to `PluginConfig` and `croppy-paper/src/main/resources/config.yml`; verify config parsing tests pass.
- [x] 3.2 Extend `PaperResourcePackService` to inspect `assets/<namespace>/sounds.json` inside the compiled unified pack ZIP during `buildPackAsync()` (and startup existing-pack load), warn on missing `.ogg` files without aborting build, and populate `hasAvailableSound(Key)`; add JUnit 5 tests covering valid sounds, missing `.ogg` warnings, multi-namespace addon `sounds.json`, and empty packs.
- [x] 3.3 Implement `PaperSoundService` with per-player `AUTO` (`hasLoadedPack && hasAvailableSound`), `ALWAYS_CUSTOM`, and `ALWAYS_FALLBACK` resolution, string-based `SoundCategory` playback (no `Registry.SOUNDS.get`), spatial viewer dispatch, personal dispatch, and optional `pitch_variance` jitter; add unit tests in `PaperSoundServiceTest` covering all playback modes and fallback paths.
- [x] 3.4 Integrate addon sound lifecycle in `PaperAddonManager`, `PaperAddonContext`, `AddonDecommissioner`, and `CroppyPlugin` reload logic (discovering `sounds/*.yml` with disk-override precedence, preserving addon sounds across core reload, and unregistering in Phase 4); verify addon lifecycle tests pass.

## 4. Core Station, Menu, Rule & Gameplay Audio Migration (`croppy-paper`)

- [x] 4.1 Create bundled core catalogs `croppy-paper/src/main/resources/sounds/stations.yml` and `croppy-paper/src/main/resources/sounds/gameplay.yml`, load them on startup/reload in `CroppyPlugin`, and update core `stations/*.yml`, `processes/*.yml`, `rules/*.yml`, `interactions/*.yml`, and `menus/stations/*.yml` to reference registered `croppy:*` sound keys; verify YAML loading tests pass with zero warnings.
- [x] 4.2 Migrate `StationInteractListener`, `StationBlockListener` (adding `place` and `break` audio feedback), and `PaperStationTicker` (routing `PhaseSound`, state effects, and rule `PLAY_SOUND` through `PaperSoundService`, and removing the redundant hardcoded pot/skillet `world.playSound` loops while keeping particles intact); add/update station listener and ticker unit tests and verify `./gradlew.bat :croppy-paper:test` passes.
- [x] 4.3 Migrate `PaperMenuListener`, `VirtualInteractionPacketListener`, `WateringListener`, `FertilizerListener`, `PlateWashListener`, `RecipeBookItemListener`, `DiscoveryFeedbackHelper`, and `StationExperimentationHandler` to route through `PaperSoundService`; verify `./gradlew.bat :croppy-paper:test` passes.
- [x] 4.4 Add `resourcepack/AUDIO_GUIDE.md` documenting every core sound key, its target `.ogg` path, Mono 44.1 kHz Ogg Vorbis conversion requirements, and a starter `sounds.json` snippet for incremental `.ogg` curation.

## 5. End-to-End Verification

- [x] 5.1 Run `./gradlew.bat test` across all modules (`croppy-api`, `croppy-core`, `croppy-integrations`, `croppy-paper`) and verify zero compilation errors and zero test failures.
- [x] 5.2 Run `openspec validate --all` and confirm all specs and change artifacts validate with zero errors.
