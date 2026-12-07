# crafting-stations Specification

## Purpose
Provides registration, spatial tracking, physical in-world and GUI interactions, and lifecycle persistence for interactive crafting stations and artisan machines.

## Requirements

### Requirement: Station Registration and Identification
The system SHALL register immutable `StationDefinition` instances identified by unique `Key` identifiers, including an optional `menuKey` binding to a configured `MenuDefinition` and an optional `rotationMode`, and manage runtime `StationInstance` models bound to discrete `BlockPosition` spatial coordinates and horizontal yaw orientation.

#### Scenario: Register station definition
- **WHEN** a station definition for `croppy:cooking_pot` is registered
- **THEN** it is retrievable by its key from the central station registry

#### Scenario: Register station definition with explicit menu key
- **WHEN** a station definition specifies `menu: "croppy:cooking_pot"`
- **THEN** its `menuKey()` resolves to `croppy:cooking_pot`, falling back to `croppy:default_station` if omitted

#### Scenario: Instantiate station in world
- **WHEN** a valid station item is placed at a block coordinate
- **THEN** a `StationInstance` is spawned at that `BlockPosition` with default component states and calculated placement yaw

### Requirement: Dual Interaction Modes
The system SHALL support both physical in-world item interactions (right-clicking the station with an ingredient or tool in hand) and virtual container GUI menus dynamically rendered from the station's bound `MenuDefinition`, ensuring extracted items retain their original metadata and stackability.

#### Scenario: Physical right-click interaction
- **WHEN** player right-clicks a physical-interaction station holding a valid ingredient
- **THEN** the item is transferred into the station's input storage, merging into existing identical item stacks when available, and visual feedback is triggered

#### Scenario: Empty physical station interaction feedback
- **WHEN** player right-clicks a physical-interaction station with an empty hand and no active processes
- **THEN** informative action bar feedback displays the summary of stored input ingredients when present, or indicates empty only when storage contains zero items

#### Scenario: Physical input extraction
- **WHEN** player triggers an input extraction interaction on a station containing stored inputs
- **THEN** stored input items are removed from input storage and returned to the player's inventory as clean items without synthetic display names or PDC tags, stacking with identical vanilla items

#### Scenario: Virtual inventory GUI interaction
- **WHEN** player right-clicks a GUI-configured station without sneaking
- **THEN** a custom inventory GUI opens rendered from the station's configured `MenuDefinition` accommodating all defined input and output capacities

#### Scenario: Sneak interaction override
- **WHEN** player sneak-right-clicks a GUI station
- **THEN** direct physical extraction or inspection executes without opening the inventory window

### Requirement: Dynamic Station Placement and Facing
The system SHALL capture player yaw upon station block placement and orient the station towards the player according to the station definition's configured rotation mode (`CARDINAL_4`, `CARDINAL_8`, or `FREE_YAW`).

#### Scenario: Place station with 4-way cardinal snapping
- **WHEN** a player places a station configured with `CARDINAL_4` rotation mode
- **THEN** the station instance yaw is snapped to the nearest 90-degree angle facing towards the player

#### Scenario: Place station with 8-way compass snapping
- **WHEN** a player places a station configured with `CARDINAL_8` rotation mode
- **THEN** the station instance yaw is snapped to the nearest 45-degree angle facing towards the player

#### Scenario: Place station with free continuous yaw
- **WHEN** a player places a station configured with `FREE_YAW` rotation mode
- **THEN** the station instance preserves the exact continuous horizontal yaw angle opposite the player facing

### Requirement: Spatial Lifecycle and Persistence
The system SHALL persist station state, horizontal yaw orientation, and attached component data across chunk lifecycles and server restarts, restoring active station data on chunk load.

#### Scenario: Chunk load restore
- **WHEN** a chunk containing registered crafting stations is loaded into memory
- **THEN** all station instances within that chunk are loaded into memory and registered with the station manager, restoring their placement yaw

#### Scenario: Chunk unload persistence
- **WHEN** a chunk containing registered crafting stations unloads from memory
- **THEN** all active station instances within that chunk are saved to persistent storage and evicted from active station memory

#### Scenario: Block destruction cleanup
- **WHEN** a player breaks a crafting station block
- **THEN** the station custom item and all stored items drop to the ground, runtime state is cleared, and persistence records are deleted

#### Scenario: Heat source station persistence
- **WHEN** a heat source station with active fuel and temperature settings unloads and reloads
- **THEN** its active status, output temperature, target temperature, and remaining burn ticks are fully restored from binary storage

### Requirement: Display and Visual Synchronization
The system SHALL synchronize visual representations including client-side virtual display entities (item displays with custom spatial transforms, base models, and floating status holograms) via packet protocols, combined with ambient culinary particle and audio loops on the server main thread.

#### Scenario: Update item display on state change
- **WHEN** a station enters a new processing phase
- **THEN** the virtual item display updates its rendered model via packet metadata and ambient particles are emitted

#### Scenario: Synchronize cookware item display orientation
- **WHEN** items are placed inside a cooking pot or onto a skillet
- **THEN** a virtual `ItemDisplay` entity renders with height offsets and planar rotation matching the cookware geometry without persisting in the world

#### Scenario: Virtual cleanup on block destruction
- **WHEN** a crafting station block is broken
- **THEN** virtual display entities are destroyed for all viewers via packet signals and no orphaned entity remains in the world

### Requirement: Cookware Station Thermal and Multi-Sensory Ticking
The system SHALL execute recurring thermal checks and multi-sensory culinary audio and particle feedback loops for active cooking cookware during station ticking.

#### Scenario: Cookware boiling loop feedback
- **WHEN** a cooking pot is ticking with an active recipe above simmer temperature
- **THEN** bubble and steam particles emit from the top of the pot and water boiling sounds play periodically

#### Scenario: Cookware sizzling loop feedback
- **WHEN** a skillet is ticking with active ingredients above sear temperature
- **THEN** grease spark and smoke particles emit from the plate surface and sizzling sounds play periodically

### Requirement: Station Experimental Discovery Support
The system SHALL support experimental discovery in crafting stations, detecting valid undiscovered recipe combinations upon action interaction, granting discovery without consuming ingredients, and updating action state.

#### Scenario: Successful experimental discovery in station
- **WHEN** a player places ingredients matching an undiscovered recipe into a station and triggers the experiment action
- **THEN** the recipe is granted to the player, celebratory audiovisual feedback plays, ingredients remain unconsumed, and the action button updates to cooking execution

#### Scenario: Invalid experimental combination
- **WHEN** a player attempts experimentation with inputs that do not match any discoverable recipe
- **THEN** an informative feedback message is displayed, no ingredients are consumed, and no process starts

### Requirement: Declarative Station States and Reactive Evaluation
The system SHALL support configuring prioritized declarative station states in workstation definitions, resolving the active state reactively from physical station components (thermal, storage, heat source, and process state) and typed variable stores (`var.*`) using AST condition expressions without requiring persistent state records.

#### Scenario: Resolve station state by expression priority
- **WHEN** a workstation instance ticks with components matching multiple state conditions
- **THEN** the state definition with the highest priority whose condition expression evaluates to true is resolved as the active state

#### Scenario: Fallback to default state when conditions are unmet
- **WHEN** a workstation instance ticks and none of the declared conditional expressions evaluate to true
- **THEN** the workstation resolves to the fallback default state inheriting base visual and hitbox configurations

#### Scenario: Recalculate station state on chunk restore
- **WHEN** a chunk containing workstations is loaded into memory from persistent storage
- **THEN** the active state for each restored workstation instance is evaluated dynamically from its restored physical components without reading a dedicated persisted state field

#### Scenario: Resolve state using namespaced component variables
- **WHEN** a workstation state condition specifies expressions using component namespaces such as `thermal.temp >= 100.0 && process.state == 'RUNNING'` or `heat.fuel_ticks > 0`
- **THEN** the AST expression evaluates against the modular component variable providers successfully

#### Scenario: Resolve state using arbitrary typed variables
- **WHEN** a workstation state condition specifies expressions referencing custom variables such as `var.is_covered == true && var.cleanliness > 50`
- **THEN** the AST expression resolves the values from the station's typed variable store and evaluates the condition

#### Scenario: Backward-compatible variable alias resolution
- **WHEN** an existing workstation configuration evaluates legacy un-namespaced identifiers like `temperature` or `fuel_ticks`
- **THEN** the evaluation context resolves them to their canonical component counterparts preserving backwards compatibility

### Requirement: Multi-Slot Station Storage and Independent Slot State
The system SHALL support stations configured with a multi-slot component managing a fixed number of discrete spatial slots, where each slot independently stores an item, elapsed progress, active process state, and typed slot attributes persisted across chunk unloads and restarts.

#### Scenario: Place items into independent station slots
- **WHEN** a player places two different items into distinct slots of a 4-slot multi-slot station
- **THEN** each slot stores its item and independent slot state without overwriting or blocking the other slots

#### Scenario: Persist and restore multi-slot state across chunk lifecycle
- **WHEN** a multi-slot station with occupied slots and per-slot attributes unloads and reloads
- **THEN** all slot items, progress values, and slot attributes are restored identically from binary storage

#### Scenario: Break multi-slot station drops all slot items
- **WHEN** a player breaks a multi-slot station containing items across multiple slots and fuel storage
- **THEN** all stored slot items and fuel items are dropped in the world and station state is cleared

### Requirement: Addon Station Tick and Interaction Extension Hooks
The system SHALL allow enabled addons to register scoped station tick listeners that execute safely per tick on the main server thread for matching station instances and automatically unregister when the addon disables.

#### Scenario: Dispatch station tick to registered addon listener
- **WHEN** the station ticker processes an active station matching an addon-registered tick listener
- **THEN** the listener receives the station instance, world context, and tick delta on the server main thread

#### Scenario: Clean up addon tick listeners on disable
- **WHEN** an addon that registered station tick listeners is disabled or unloaded
- **THEN** its tick listeners are unregistered immediately without affecting core or other addon stations

### Requirement: Ambiguous-Input Recipe Selection Flow
The system SHALL allow stations with multiple candidate recipes for a single input item to present a recipe selection menu and start the chosen recipe in its initial phase (including `AWAITING_INPUT` tool interactions).

#### Scenario: Select cut recipe from input-filtered station GUI
- **WHEN** a player places an input item matching multiple recipes onto a selection-enabled station and picks one recipe in the station GUI
- **THEN** the station initiates that exact recipe process and transitions to its first phase without auto-selecting a different recipe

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
