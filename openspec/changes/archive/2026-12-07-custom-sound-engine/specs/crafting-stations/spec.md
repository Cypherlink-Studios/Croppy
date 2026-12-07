# Spec Delta

## ADDED Requirements

### Requirement: Per-Station Declarative Sound Overrides
The system SHALL support an optional `sounds:` mapping on `StationDefinition` and `stations/*.yml` keyed by canonical station event identifiers (`place`, `break`, `insert`, `extract`, `serve`, `manual_step`, `empty`, `inspect`) so core and addon stations can override default interaction and lifecycle sounds declaratively while preserving backward compatibility for station definitions that omit `sounds:`.

#### Scenario: Parsing station YAML with custom sound overrides
- **WHEN** `YamlStationLoader` parses a station definition declaring `sounds: { place: "croppy:station.place", insert: "croppy:station.insert", serve: "croppy:station.serve" }`
- **THEN** `StationDefinition.sounds()` contains immutable `Key` mappings for `place`, `insert`, and `serve`

#### Scenario: Falling back to core default sounds when station omits overrides
- **WHEN** a station definition omits the `sounds:` block or omits a specific event key such as `insert`
- **THEN** `StationDefinition.sounds()` defaults to empty for omitted entries and runtime station listeners resolve the core default sound key (e.g., `croppy:station.insert`) via `SoundService`

#### Scenario: Preserving backward compatibility on StationDefinition constructors
- **WHEN** existing code or tests construct a `StationDefinition` using any pre-existing constructor overload without a `sounds` argument
- **THEN** the instance initializes with an empty `sounds` map without compilation or runtime errors

### Requirement: Station Placement, Destruction, and Interaction Audio Routing
The system SHALL trigger sound feedback through `SoundService` when a player places or dismantles a crafting station and on all station interaction events (`insert`, `extract`, `serve`, `manual_step`, `empty`, `inspect`, thermometer inspection, and configured `PLAY_SOUND` actions), resolving per-station overrides before core defaults and avoiding duplicate hardcoded ambient audio loops in `PaperStationTicker`.

#### Scenario: Playing station place and break sounds
- **WHEN** a player places a registered station or breaks an existing station block
- **THEN** `StationBlockListener` dispatches the station's configured `place` or `break` sound (falling back to `croppy:station.place` / `croppy:station.break`) at the station block position via `SoundService`

#### Scenario: Routing station interaction sounds with per-station override precedence
- **WHEN** a player inserts an ingredient into a station declaring `sounds.insert: "winery:barrel.fill"`
- **THEN** `StationInteractListener` dispatches `winery:barrel.fill` via `SoundService` instead of a hardcoded vanilla `Sound.ENTITY_ITEM_FRAME_ADD_ITEM`

#### Scenario: Eliminating duplicate ambient cookware loops
- **WHEN** a cooking pot is boiling or a skillet is sizzling with declarative state/phase sound effects configured in YAML
- **THEN** `PaperStationTicker` plays the configured sound through `SoundService` without firing an additional hardcoded vanilla `world.playSound` loop on top of it
