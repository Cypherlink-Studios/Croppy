---
title: Workstations Configuration
description: Technical specification and YAML configuration guide for physical cooking stations, PacketEvents 3D virtual displays, and thermal thermodynamic curves.
sidebar:
  order: 10
---

# Workstations Configuration

Cooking and processing workstations in Croppy are physical blocks placed in the Minecraft world that interact with recipes, heat sources, and players. Workstations are defined as modular YAML files in the `plugins/Croppy/stations/` directory.

The engine parses these configurations via `YamlStationLoader`, creating immutable `StationDefinition` instances that govern interaction models, item capacities, client-side PacketEvents virtual entities, and thermodynamic properties.

---

## 1. Complete YAML Schema Breakdown

Here is a fully documented example representing a complete workstation configuration with base models, process previews, holographic text, and dynamic states (`plugins/Croppy/stations/cooking_pot.yml`):

```yaml
# Unique namespaced station key
id: "croppy:cooking_pot"

# Display name with MiniMessage formatting
name: "<gradient:#ffaa00:#ff5555>Cooking Pot</gradient>"

# Physical Minecraft block backing this workstation in the world
block: "minecraft:barrier"

# Directional facing mode when placed by players: CARDINAL_4, CARDINAL_8, or FREE_YAW
rotation_mode: "CARDINAL_4"

# Interaction paradigm: PHYSICAL, GUI, or HYBRID
interaction: "HYBRID"

# Container capacities
input_capacity: 6
output_capacity: 2

# Associated inventory menu definition from plugins/Croppy/menus/
menu: "croppy:cooking_pot"

# Master toggle for PacketEvents client-side virtual displays
has_display: true

# Client-side PacketEvents virtual display layers
visual:
  # Hides physical block with clientbound barrier packets to avoid visual obstruction
  hide_base_block: true

  # Virtual INTERACTION entity dimensions for player hit testing
  interaction:
    width: 1.01
    height: 1.01

  # 3D Base Model Display: The default physical vessel
  base_model:
    enabled: true
    type: "ITEM"
    item: "croppy:cooking_pot"
    translation: [0.0, 0.5, 0.0]
    scale: [1.0, 1.0, 1.0]
    rotation: [0.0, 0.0, 0.0]
    billboard: "FIXED"
    view_distance: 48
    interpolation_duration: 0

  # 3D Process Display: Simmering ingredient preview
  process_display:
    enabled: true
    type: "ITEM"
    translation: [0.0, 0.35, 0.0]
    scale: [0.55, 0.15, 0.55]
    view_distance: 24
    interpolation_duration: 3

  # Text Display Hologram: Real-time status floating above the station
  text_display:
    enabled: true
    translation: [0.0, 1.35, 0.0]
    billboard: "CENTER"
    view_distance: 8
    line_width: 220
    hide_when_idle: true
    format: |
      <gradient:#ffaa00:#ff5555><bold>{recipe_name}</bold></gradient>
      {process.progress_bar} <white>{process.progress_percent}%</white>
      <gray>Heat: <aqua>{thermal.temp_c}</aqua> (<gold>{thermal.zone}</gold>)</gray>

# Optional initial typed variables attached to each placed workstation instance
default_variables:
  cleanliness:
    type: "croppy:integer"
    default: 100

# Reactive Station States (evaluated dynamically by descending priority)
states:
  - id: "boiling"
    priority: 30
    when: "thermal.temp >= 100.0 && process.state == 'RUNNING'"
    model:
      item_model: "croppy:station/cooking_pot/boiling"
      scale: [1.02, 1.05, 1.02]
    hitbox:
      width: 1.01
      height: 1.10
    effects:
      particle:
        type: "SPLASH"
        count: 3
        offset: [0.15, 0.45, 0.15]
        speed: 0.02
      sound:
        sound: "block.bubble_column.upwards_inside"
        interval_ticks: 30
        volume: 0.6
        pitch: 1.2

  - id: "cooking"
    priority: 20
    when: "process.state == 'RUNNING'"
    model:
      item_model: "croppy:station/cooking_pot/cooking"
    effects:
      particle:
        type: "SMOKE"
        count: 2
        offset: [0.1, 0.5, 0.1]
        speed: 0.01

  - id: "has_liquid"
    priority: 10
    when: "has_inputs == true"
    model:
      item_model: "croppy:station/cooking_pot/water"

  - id: "idle"
    priority: 0
    model:
      item_model: "croppy:cooking_pot"

# Thermal and operational properties
properties:
  thermal: "true"
  has_thermal: "true"
```

---

## 2. Dynamic Placement & Rotation Modes

When a player places a workstation block in the world, the engine dynamically calculates the placement yaw so the front of the station faces towards the player (`playerYaw + 180°`).

The snapping behavior is governed by the `rotation_mode` attribute (alias: `rotation`):

| Rotation Mode | Snapping Angle | Description |
|---|---|---|
| `CARDINAL_4` | 90° intervals | Snaps to North, South, East, or West. Best for standard square workstation blocks. *(Default)* |
| `CARDINAL_8` | 45° intervals | Snaps to 8 compass points (cardinals + diagonals). Ideal for angled counters. |
| `FREE_YAW` | Continuous (0.0° - 360.0°) | Matches the exact continuous horizontal angle opposite the player's facing direction. |

### Visual Synchronization and Persistence
* **Base Model Display**: For PacketEvents virtual 3D models, the station's placement yaw is factored directly into the model's rotation quaternion transformation.
* **Child Ingredient Translation**: Local `[x, y, z]` offsets of nested process item displays are dynamically rotated around the station yaw so cooking ingredients remain aligned within the vessel.
* **Tile State Synchronization**: When using `minecraft:player_head`, the target skull block in the world is synchronized with the profile and rotation.
* **Persistent Storage**: Station yaw is serialized into `StationBinaryCodec` (Schema V4), ensuring workstations face the correct direction across chunk unloads and server restarts.

---

## 3. Heat Source Stations (`heat_source`)

Stoves and combustion fireboxes declare heat generation curves instead of recipe processing layers. Here is the configuration breakdown of `plugins/Croppy/stations/stove.yml`:

```yaml
id: "croppy:stove"
name: "<gradient:#ff8800:#ff3300>Rustic Stove</gradient>"
block: "minecraft:smoker"
rotation_mode: "CARDINAL_4"
interaction: "HYBRID"
input_capacity: 1
output_capacity: 0
menu: "croppy:stove_menu"
has_display: false

properties:
  # Flags this workstation as a thermal generator
  heat_source: "true"
  
  # Ambient baseline temperature when unlit
  min_temperature: "20.0"
  
  # Maximum thermal ceiling in Celsius
  max_temperature: "350.0"
  
  # Temperature rise per tick while fuel is burning
  heating_rate: "5.0"
  
  # Temperature dissipation per tick when fire goes out
  cooling_rate: "2.0"
  
  # Speed modifier for solid fuel consumption
  fuel_burn_multiplier: "1.0"
```

### Self-Heating Stations (`self_heat`)

Workstations with an integrated firebox (such as grills or self-contained ovens) can combine both thermal reception and heat generation on a single block by setting `properties.self_heat: "true"`:

```yaml
properties:
  self_heat: "true"
  min_temperature: "20.0"
  max_temperature: "350.0"
  default_target_temperature: "220.0"
  heating_rate: "5.0"
  cooling_rate: "2.0"
  fuel_burn_multiplier: "1.0"
```

* When `self_heat` is `"true"`, `StationBlockListener` attaches both `ThermalComponent` and `HeatSourceComponent` on placement (no separate `thermal: "true"` or `heat_source: "true"` flags required).
* `PaperThermalEvaluator` evaluates the station's own `HeatSourceComponent` (`isActive() && isBurning()`) instead of checking the block at `y - 1`, converging toward `output_temperature` while lit and cooling back to ambient (`20.0°C`) when extinguished or out of fuel.
* `default_target_temperature` sets the initial target temperature on the attached `HeatSourceComponent` (defaults to `min_temperature` when omitted).

### Multi-Slot Stations & Per-Slot Virtual Displays

Stations that hold multiple independent items on the same block (e.g., grill grates) can enable `MultiSlotComponent` and per-slot PacketEvents `ItemDisplay` entities:

```yaml
visual:
  process_display:
    view_distance: 24
  slot_displays:
    - translation: [-0.25, 0.95, -0.25]
      scale: [0.4, 0.4, 0.4]
      rotation: [90.0, 0.0, 0.0]
    - translation: [0.25, 0.95, -0.25]
      scale: [0.4, 0.4, 0.4]
      rotation: [90.0, 0.0, 0.0]

properties:
  multi_slot_count: "2"
```

* Each slot (`0 .. multi_slot_count - 1`) tracks its own `StoredItem`, elapsed ticks, phase string, and scalar attributes, persisted across chunk unloads in `StationBinaryCodec` (Schema V7, backward-compatible with V6 payloads).
* `StationViewerTracker` spawns and updates virtual `ItemDisplay` entities only for occupied slots within `visual.process_display.view_distance` (default `24` blocks), aligned with the station placement `yaw`.
* Breaking the station naturally drops all items stored in `MultiSlotComponent` slots alongside regular storage inputs and outputs.

---

## 4. Station States & Reactive Evaluation (`states:`)

Croppy v0.6.0 introduces a declarative **Station States** system. Workstations dynamically react to their environmental and physical state (such as heat levels, fuel remaining, cooking progress, or stored inputs) by altering their 3D item model, adjusting display scale/offsets, resizing their clickable interaction hitbox, and emitting ambient sensory particles and audio loops.

### Reactive Zero-Persistence Architecture
Unlike crops which persist growth stages to chunk PDC, station states are **evaluated 100% reactively at runtime** from the workstation's physical properties (temperature, fuel, storage contents, and active process). When chunks unload and reload, or when the server restarts, states are recalculated immediately from physical properties without storing redundant visual state.

### Condition Expressions & Available Variables
State transitions are governed by boolean condition expressions configured in `when:` (or `condition:`). During each station tick, workstation components expose metrics under capability namespaces alongside custom `var.*` typed variables:

> [!TIP]
> For Java developers extending station logic via `VariableProvider`, `EvaluationContext`, or custom `Expression` evaluation, see [Expressions & Variable Providers](./api/expressions-and-providers.md).

| Namespace / Alias | Exported Keys & Type | Example Condition |
|---|---|---|
| `thermal.*` | `thermal.temp` (Double), `thermal.temperature` (Double), `thermal.temp_c` (String e.g. `100.0°C`), `thermal.target_temp` (Double), `thermal.zone` (String: `COLD`..`BURNING`), `thermal.is_heated` (Boolean) | `thermal.temp >= 100.0 && thermal.is_heated == true` |
| `heat.*` | `heat.fuel_ticks` (Long), `heat.max_fuel_ticks` (Long), `heat.is_active` (Boolean), `heat.is_burning` (Boolean), `heat.target_temp` (Double), `heat.output_temp` (Double), `heat.output_temp_c` (String), `heat.min_temp` (Double), `heat.max_temp` (Double) | `heat.fuel_ticks > 0 && heat.is_active == true` |
| `storage.*` | `storage.has_inputs` (Boolean), `storage.input_count` (Integer), `storage.input_amount` (Integer), `storage.has_outputs` (Boolean), `storage.output_count` (Integer), `storage.output_amount` (Integer), `storage.is_empty` (Boolean), `storage.input_capacity` (Integer), `storage.output_capacity` (Integer) | `storage.has_inputs == true && storage.input_amount >= 3` |
| `process.*` | `process.has_process` (Boolean), `process.state` (String: `IDLE`, `RUNNING`, `AWAITING_INPUT`, `COMPLETED`, `PAUSED`), `process.finished` (Boolean), `process.idle_ticks` (Long), `process.key` (String), `process.recipe_name` (String), `process.phase_index` (Integer), `process.phase_elapsed` (Double), `process.total_elapsed` (Double), `process.progress` (Double `0.0-1.0`), `process.progress_percent` (Integer), `process.progress_bar` (String) | `process.state == 'RUNNING' && process.progress >= 0.5` |
| `display.*` | `display.status_text` (String), `display.progress` (Double), `display.progress_percent` (Integer), `display.thermal_zone` (String) | `display.thermal_zone == 'BOILING'` |
| `slots.*` | `slots.count` (Integer), `slots.occupied` (Integer), `slots.has_items` (Boolean) | `slots.has_items == true && slots.occupied >= 2` |
| `var.*` | Custom simple values (`var.<name>`) and compound fields (`var.<name>.<field>`) declared via `default_variables` or mutated at runtime | `var.cleanliness > 50 && var.tank.fluid == 'water'` |
| Legacy Aliases | Compatibility aliases: `temperature`, `temp`, `thermal_zone`, `fuel_ticks`, `is_active`, `process_state`, `has_inputs`, `input_count`, `has_outputs`, plus `station.temperature`, `station.is_heated`, `station.thermal_zone`, `station.empty` | `temperature >= 100.0 && process_state == 'RUNNING'` |

States are evaluated in **descending priority order**. The first state whose condition expression evaluates to `true` becomes active. If no conditions match, the station falls back to the baseline default configuration.

### Typed Custom Variables (`default_variables`)
Any workstation can declare arbitrary persistent variables initialized when the block is placed via `default_variables:`:

```yaml
default_variables:
  # Explicit typed specification
  cleanliness:
    type: "croppy:integer"   # or shorthand: integer, decimal, boolean, string, compound
    default: 100

  # Shorthand scalar inference (inferred as croppy:boolean)
  is_covered: false

  # Structured compound variable (fields exported as var.tank.fluid and var.tank.level)
  tank:
    type: "croppy:compound"
    default:
      fluid: "water"
      level: 0
```

Built-in types (plus supported mutation operations):
- `croppy:integer` (`Long`) — Supports `SET`, `ADD`, `SUBTRACT`, `MULTIPLY`, `CLAMP`
- `croppy:decimal` (`Double`) — Supports `SET`, `ADD`, `SUBTRACT`, `MULTIPLY`, `CLAMP`
- `croppy:boolean` (`Boolean`) — Supports `SET`, `TOGGLE`
- `croppy:string` (`String`) — Supports `SET`, `APPEND`
- `croppy:compound` (`Map<String, Object>`) — Supports `SET` (deep compound entries exported via dot notation `var.<name>.<field>`)

> [!NOTE]
> Java addons can register custom `DataType<T>` schemas and `VariableOperation<T>` handlers into `DataTypeRegistry` with uninstall-safe binary persistence. See [Typed Custom Variables](./api/typed-variables.md).

---

### Model Overrides (`states[].model`)

The `model:` block allows overriding the station's base 3D display model, custom model data, and spatial orientation:

```yaml
states:
  - id: "boiling"
    priority: 30
    when: "thermal.temp >= 100.0 && process.state == 'RUNNING'"
    model:
      # Minecraft 1.21.4+ native namespaced item model definition
      item_model: "croppy:station/cooking_pot/boiling"
      
      # Optional custom model data integer (if using legacy CMD packs)
      custom_model_data: 1005
      
      # Spatial offsets and scaling relative to block center
      translation: [0.0, 0.52, 0.0]
      scale: [1.02, 1.05, 1.02]
      rotation: [0.0, 45.0, 0.0]
```

* **Transform Coordinate Inheritance**: Any omitted transform property automatically inherits its value from `visual.base_model`. For instance, specifying only `scale: [1.1, 1.1, 1.1]` scales the station while preserving base translation and rotation.
* **Transform-Only States**: A state can specify only `scale`, `translation`, or `rotation` without declaring an `item_model`, allowing physical size or orientation animations while retaining the base item.

---

### Dynamic Hitbox Overrides (`states[].hitbox`)

The `hitbox:` block resizes the client-side virtual `INTERACTION` bounding box to match the station's physical state:

```yaml
states:
  - id: "boiling"
    hitbox:
      width: 1.05
      height: 1.10
```

* **Flexible Syntax**:
  * Map format: `hitbox: { width: 1.05, height: 1.10 }` (omitted dimensions inherit from `visual.interaction`).
  * Array format: `hitbox: [1.05, 1.10]`.
  * Uniform scalar: `hitbox: 1.05` (applies to both width and height).
* **Zero-Despawn Resizing**: When a station transitions between states, PacketEvents transmits metadata updates (`INDEX_INTERACTION_WIDTH` and `INDEX_INTERACTION_HEIGHT`) without destroying or recreating the virtual entity.

---

### Ambient Sensory Effects (`states[].effects`)

Active states can emit ambient particles and periodic looping audio:

```yaml
states:
  - id: "boiling"
    effects:
      particle:
        type: "SPLASH"
        count: 3
        offset: [0.15, 0.45, 0.15]
        speed: 0.02
      sound:
        sound: "block.bubble_column.upwards_inside"
        interval_ticks: 30
        volume: 0.6
        pitch: 1.2
```

* **Particles**: Supported particle types match Bukkit `Particle` enum names (e.g., `CAMPFIRE_COSY_SMOKE`, `SPLASH`, `SMOKE`, `FLAME`).
* **Audio Loops**: Plays the specified Minecraft sound event at the configured tick interval (e.g., `interval_ticks: 30` = every 1.5 seconds).

---

## 5. Field Reference Table

| Field Path | Type | Default | Description |
|---|---|---|---|
| `id` | String (`Key`) | **Required** | Unique identifier (e.g., `croppy:cooking_pot`). |
| `name` | String | Key value | Formatted display title (supports MiniMessage). |
| `block` | String | `minecraft:barrel` | Minecraft material placed in the world. |
| `rotation_mode` | Enum | `CARDINAL_4` | Directional facing mode: `CARDINAL_4`, `CARDINAL_8`, or `FREE_YAW`. Alias: `rotation`. |
| `interaction` | Enum | `HYBRID` | Interaction mode: `PHYSICAL` (hand clicks), `GUI` (container), or `HYBRID` (both). |
| `input_capacity` | Integer | `1` | Max number of distinct input item stacks. |
| `output_capacity`| Integer | `1` | Max number of distinct produced output item stacks. |
| `menu` | String (`Key`) | `croppy:default_station` | Layout key matching a file in `menus/`. |
| `has_display` | Boolean | `true` | Master switch for PacketEvents virtual entity tracking. |
| `visual.hide_base_block` | Boolean | `false` | Masks physical base block with clientbound barrier packets to avoid visual interference with 3D displays. |
| `visual.interaction.width` | Float | `0.8` | Baseline bounding box width for the virtual `INTERACTION` entity. |
| `visual.interaction.height` | Float | `0.25` | Baseline bounding box height for the virtual `INTERACTION` entity. |
| `visual.base_model.enabled` | Boolean | `true` | Enables baseline 3D display for the station vessel. |
| `visual.base_model.type` | String | `ITEM` | Display entity type: `ITEM` or `BLOCK`. |
| `visual.base_model.item` | String (`Key`) | `null` | Item identifier backing the Item Display (e.g., `croppy:cooking_pot`). |
| `visual.base_model.translation` | Float Array | `[0, 0, 0]` | Base spatial translation offset `[x, y, z]`. |
| `visual.base_model.scale` | Float Array | `[1, 1, 1]` | Base spatial scale factor `[x, y, z]`. |
| `visual.base_model.rotation` | Float Array | `[0, 0, 0]` | Base Euler rotation in degrees `[pitch, yaw, roll]`. |
| `visual.base_model.billboard` | Enum | `FIXED` | Display billboard behavior: `FIXED`, `CENTER`, `VERTICAL`, `HORIZONTAL`. |
| `visual.base_model.view_distance` | Integer | `48` | View distance in blocks for base model packet rendering. |
| `visual.process_display.enabled` | Boolean | `false` | Enables 3D item display for cooking ingredients. |
| `visual.process_display.translation` | Float Array | `[0, 0, 0]` | Vector `[x, y, z]` local offset relative to block center. |
| `visual.process_display.scale` | Float Array | `[1, 1, 1]` | Model scaling vector `[x, y, z]`. |
| `visual.process_display.view_distance` | Integer | `24` | Max block distance for process item rendering. |
| `visual.text_display.enabled` | Boolean | `false` | Enables floating billboard text display. |
| `visual.text_display.translation` | Float Array | `[0, 1.2, 0]` | Hologram height offset above the workstation. |
| `visual.text_display.billboard` | Enum | `CENTER` | Rotation behavior: `CENTER` (faces player), `FIXED`, `VERTICAL`, `HORIZONTAL`. |
| `visual.text_display.line_width` | Integer | `200` | Maximum line width before client-side text wrapping occurs. |
| `visual.text_display.hide_when_idle` | Boolean | `false` | Dynamically culls floating text when cold (<= 25°C), empty, and inactive. |
| `visual.text_display.format` | String | — | Multiline MiniMessage template with dynamic placeholders. |
| `default_variables` | Map | `{}` | Initial typed variables (`{ type, default }` or inferred scalar) attached to each placed workstation instance and persisted in binary storage. |
| `states` | List | `[]` | List of prioritized declarative state definitions. |
| `states[].id` | String | **Required** | Unique state identifier (e.g., `boiling`, `lit`, `idle`). |
| `states[].priority` | Integer | `0` | Evaluation priority (higher numbers evaluated first). |
| `states[].when` | String | `null` | AST boolean condition expression (alias: `condition`). |
| `states[].model.item_model` | String (`Key`) | `null` | Minecraft 1.21.4+ namespaced item model definition. |
| `states[].model.custom_model_data` | Integer | `0` | Custom model data integer (0 if disabled). |
| `states[].model.translation` | Float Array | `base` | Spatial translation offset `[x, y, z]`. |
| `states[].model.scale` | Float Array | `base` | Scale factor `[x, y, z]` or uniform scalar. |
| `states[].model.rotation` | Float Array | `base` | Euler angles in degrees `[pitch, yaw, roll]`. |
| `states[].hitbox.width` | Float | `base` | Overridden interaction bounding box width. |
| `states[].hitbox.height` | Float | `base` | Overridden interaction bounding box height. |
| `states[].effects.particle.type` | String | `null` | Bukkit `Particle` enum name. |
| `states[].effects.particle.count` | Integer | `2` | Number of particle particles emitted per tick. |
| `states[].effects.particle.offset` | Float Array | `[0.15, 0.05, 0.15]` | Particle spawn dispersion offset `[x, y, z]`. |
| `states[].effects.particle.speed` | Float | `0.02` | Particle motion speed. |
| `states[].effects.sound.sound` | String | `null` | Minecraft sound key (e.g., `block.fire.ambient`). |
| `states[].effects.sound.interval_ticks` | Integer | `40` | Ticking interval between audio loop replays. |
| `states[].effects.sound.volume` | Float | `1.0` | Sound playback volume. |
| `states[].effects.sound.pitch` | Float | `1.0` | Sound playback pitch. |
| `visual.slot_displays` | List of Transforms | `[]` | Ordered list of spatial transforms (`translation`, `scale`, `rotation`) for per-slot virtual `ItemDisplay` entities. |
| `properties.self_heat` | String (`"true"`/`"false"`) | `"false"` | Attaches both `ThermalComponent` and `HeatSourceComponent` and heats the station from its own firebox instead of `y - 1`. |
| `properties.default_target_temperature` | String (Double) | `min_temperature` | Initial target temperature (°C) configured on an attached `HeatSourceComponent`. |
| `properties.multi_slot_count` | String (Integer) | `0` | Number of independent `MultiSlotComponent` slots attached to the station when placed (`> 0`). |
| `properties.explicit_recipe_selection` | String (`"true"`/`"false"`) | `"false"` | Disables automatic recipe matching on `ProcessEngine.tryStartProcess`, requiring explicit recipe selection (e.g., via `SELECT_RECIPE:<recipe_key>`). |

---

## 6. Text Display Dynamic Placeholders

Holographic text displays resolve `{key}` tokens dynamically against the station's unified variable context in a single pass. This supports component capability tokens (e.g., `{thermal.temp_c}`, `{heat.fuel_ticks}`, `{storage.input_amount}`, `{process.progress_bar}`), typed custom variables (`{var.cleanliness}`, `{var.tank.fluid}`), and standard cooking display tokens (see [Expressions & Variable Providers](./api/expressions-and-providers.md) for the `ContextualTextFormatter` contract):

| Placeholder | Replaced Value | Example Output |
|---|---|---|
| `{recipe_name}` | Display name of the active recipe (or `Idle` fallback) | `Tomato Soup` |
| `{recipe_display}` | Formatted recipe display name or default fallback | `<yellow>Tomato Soup</yellow>` |
| `{progress_bar}` | Visual color-coded progress indicator | `■■■■■□□□□□` |
| `{progress_percent}` | Numeric cooking completion percentage (`0-100`) | `65` |
| `{progress_percent_left}` | Remaining completion percentage (`100-0`) | `35` |
| `{progress_seconds}` | Elapsed process time in whole seconds | `12` |
| `{progress_seconds_left}` | Remaining process countdown in seconds | `8` |
| `{progress_ticks}` | Elapsed process duration in ticks | `240` |
| `{progress_ticks_left}` | Remaining process duration in ticks | `160` |
| `{time_remaining}` | Human-readable remaining countdown string | `8s` / `1m 20s` |
| `{temperature_c}` | Surface temperature in Celsius with degree symbol | `115.4°C` |
| `{temperature}` | Plain numeric surface temperature without unit | `115.4` |
| `{thermal_zone}` | Current thermodynamic classification | `SIMMERING` (NONE, WARM, MEDIUM, BOILING, SCORCHING) |
| `{phase_name}` | Name of the active sequential process phase | `Searing` |
| `{phase_index}` | 1-based index of the current process phase | `1` |
| `{phase_total}` | Total number of phases in the sequential recipe | `3` |
| `{status_message}` | Contextual diagnostic or error feedback message | `Missing Heat Source` |
| `{state}` | High-level station status | `COOKING`, `IDLE`, `HEATING`, `PAUSED`, `COMPLETED`, `FAILED`, `OVERCOOKING` |

> [!TIP]
> **Adaptive Ceiling Clearance & Layout Rules**:
> In tight interior spaces (such as standard 2-block ceilings or overhead cabinetry), floating text displays can automatically center in the available air gap, scale down, or redirect telemetry to the player's Action Bar without changing station YAML schemas. See [Rules & Station Interactions](./rules-and-interactions.md#2-dynamic-cooking--layout-rules-rulesyml) for configuring `DISPLAY_LAYOUT` rules.

---

## 7. Interaction Modes

* **`PHYSICAL`**:
  * Right-clicking the station with an ingredient inserts it directly into the cooking vessel.
  * Sneak-right-clicking with an empty hand extracts the top ingredient or cooked meal.
  * No inventory GUI ever opens. Ideal for skillets, chopping boards, and outdoor campfire grills.
* **`GUI`**:
  * Right-clicking opens the associated 9xN inventory container GUI.
  * Physical clicks on the block do not manipulate items directly.
* **`HYBRID`**:
  * Normal right-click inserts items physically for quick chef gameplay.
  * Sneak-right-click opens the container GUI for comprehensive inspection and ingredient management.

### Clean Vanilla Item Stackability
When ingredients are extracted from station storage (either via physical extraction or the GUI container window), Croppy distinguishes registered custom items from vanilla Minecraft ingredients. Vanilla ingredients are returned without artificial display names or plugin PDC metadata tags, guaranteeing that extracted vanilla items stack cleanly (`ItemStack#isSimilar() == true`) with existing item stacks in player inventories.

### Per-Station Sound Overrides (`sounds:`)
Any station YAML under `stations/*.yml` can declare an optional `sounds:` block to override Croppy's default lifecycle and interaction sounds (`croppy:station.<event>`):

```yaml
sounds:
  place: "croppy:station.place"
  break: "croppy:station.break"
  insert: "croppy:station.insert"
  extract: "croppy:station.extract"
  serve: "croppy:station.serve"
  manual_step: "croppy:station.manual_step"
  empty: "croppy:station.empty"
  inspect: "croppy:station.inspect"
```

Any omitted event key automatically falls back to the core default registered in `sounds/stations.yml`.
