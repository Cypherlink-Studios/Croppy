# sequential-processes Specification

## Purpose
Provides a modular finite state machine engine for executing multi-phase artisan processing and culinary crafting recipes with dynamic quality resolution.

## Requirements

### Requirement: Multi-Phase State Machine Execution
The process engine SHALL manage the state transitions (`IDLE`, `RUNNING`, `AWAITING_INPUT`, `COMPLETED`, `FAILED`) of multi-phase recipes tracked on stations, resolving matching recipes and binding recipe context variables.

#### Scenario: Initiate recipe process
- **WHEN** valid inputs matching a registered recipe and start conditions are satisfied at an idle station
- **THEN** a `ProcessInstance` transitions to `RUNNING` at phase index 0 for the recipe's bound process definition and consumes required starting ingredients

#### Scenario: Phase sequential transition
- **WHEN** current phase criteria are satisfied
- **THEN** the process increments its active phase index, resets phase elapsed ticks, and executes phase entry actions

#### Scenario: Complete recipe process with outputs
- **WHEN** the final phase of a process instance completes
- **THEN** the process transitions to `COMPLETED` and produces the configured recipe output item and amount into station storage

### Requirement: Phase Types and Advancement Triggers
The engine SHALL support diverse phase advancement types including `TIMED`, `MANUAL_INTERACTION`, and `ENVIRONMENTAL`, supporting linear duration ticking and thermal condition hold.

#### Scenario: Timed phase completion
- **WHEN** a `TIMED` phase reaches its target `duration_ticks` while conditions remain valid
- **THEN** the phase completes and transitions to the subsequent phase

#### Scenario: Timed phase condition pause
- **WHEN** a `TIMED` phase condition evaluates to false and condition pause is active
- **THEN** the phase elapsed duration is frozen and failure is deferred until the condition recovers or timeout ticks elapse

#### Scenario: Manual interaction advance
- **WHEN** a process is in an `AWAITING_INPUT` phase and a player interacts with the required item
- **THEN** the interaction is validated, item consumed if specified, and the process advances

#### Scenario: Environmental threshold advance
- **WHEN** an `ENVIRONMENTAL` phase's target condition expression evaluates to true
- **THEN** the phase transitions without requiring player action

### Requirement: Failure Policies and Timeouts
The process engine SHALL enforce timeouts and condition integrity, applying configured failure policies (`CANCEL`, `SPOIL`, `BYPRODUCT`) when violations occur.

#### Scenario: Interactive phase timeout spoil
- **WHEN** an interactive phase exceeds its `timeout_ticks` without player intervention
- **THEN** the process transitions to `FAILED` and converts contents into a spoiled byproduct according to policy

#### Scenario: Environmental condition failure
- **WHEN** a required condition fails continuously beyond allowable grace ticks
- **THEN** the process pauses or terminates depending on definition settings

### Requirement: Dynamic Output and Quality Resolution
The process engine SHALL evaluate completed processes to produce output items with quality tiers determined by ingredient inputs and execution accuracy.

#### Scenario: High quality ingredients produce high quality output
- **WHEN** all input ingredients used in a process have Gold quality rating
- **THEN** the output resolver assigns Gold or higher quality tier to the resulting product

#### Scenario: Successful execution bonus
- **WHEN** all timed and interactive phases are completed within optimal timing windows
- **THEN** the quality score receives a bonus modifier boosting the final item grade

### Requirement: Process Definition YAML Registry and Packaging
The system SHALL discover, parse, and register process definitions from `processes/*.yml` files into the `ProcessRegistry`, supporting both `prompt` and `prompt_message` as manual-interaction prompt keys, and unpack default bundled process configurations upon startup.

#### Scenario: Load process definition from YAML
- **WHEN** the plugin initializes or reloads with valid process configuration files in `processes/`
- **THEN** each file is parsed into a `ProcessDefinition` with structured phases and registered in `ProcessRegistry`

#### Scenario: Parse prompt_message alias in manual interaction phase
- **WHEN** a process YAML phase defines `prompt_message` without defining `prompt`
- **THEN** `YamlProcessLoader` populates `PhaseDefinition.promptMessage()` from `prompt_message`

#### Scenario: Precedence when both prompt and prompt_message are present
- **WHEN** a process YAML phase defines both `prompt` and `prompt_message`
- **THEN** `YamlProcessLoader` uses `prompt` without failing

#### Scenario: Unpack bundled default process files
- **WHEN** the server starts with missing default process files
- **THEN** default files for `tomato_soup_cook.yml`, `vegetable_stew_cook.yml`, and `fried_egg_cook.yml` are unpacked into the server's `processes/` directory

### Requirement: Configurable Phase Display and Placeholder Resolution
The system SHALL render customizable phase display status holograms using MiniMessage templates enriched with direct and inverted (`_left`) progress, time, and progress bar placeholders, delegating active rendering to the active phase template.

#### Scenario: Render formatted phase status with progress bar
- **WHEN** an active process is ticked during a `TIMED` phase
- **THEN** placeholders including `{progress_percent}`, `{progress_percent_left}`, `{progress_seconds_left}`, and `{progress_bar}` are resolved and displayed on the station hologram

#### Scenario: Render interaction prompt with remaining timeout
- **WHEN** an active process is in `AWAITING_INPUT` state
- **THEN** configured prompt text and remaining timeout placeholders are resolved and displayed on the station hologram

#### Scenario: Real-time progress and remaining time countdown
- **WHEN** an active process advances through game ticks
- **THEN** the station display component progress fraction is synchronized from elapsed duration divided by target duration, and remaining time countdown reflects remaining ticks rather than elapsed ticks

#### Scenario: Active phase template precedence over station default
- **WHEN** a cooking process with phase-defined display templates is actively running or awaiting input on a workstation
- **THEN** the active phase's MiniMessage template and bar styling take precedence over the station's default idle format

### Requirement: Phase Multi-Sensory Feedback
The system SHALL emit phase-specific ambient particles and periodic sound effects during active process execution.

#### Scenario: Active phase particle emission
- **WHEN** an active process phase defines particle effects and executes a simulation tick
- **THEN** the configured particle type, count, and offset are spawned around the station block

#### Scenario: Active phase periodic sound trigger
- **WHEN** an active process phase reaches its configured sound interval ticks
- **THEN** the configured sound is played at the station location with defined volume and pitch

### Requirement: Explicit Recipe-Key Process Initiation
The process engine SHALL support initiating a process for an explicitly specified recipe key on an idle station, validating its inputs and start conditions directly without ambiguity resolution across other matching recipes.

#### Scenario: Start explicitly chosen recipe when multiple recipes share inputs
- **WHEN** a station holds `minecraft:beef` and the system invokes process initiation with recipe key `croppy_cuisine:cut_vacio`
- **THEN** the engine validates `croppy_cuisine:cut_vacio` inputs and start conditions, consumes the matching inputs, and transitions the process to its initial phase for `croppy_cuisine:cut_vacio`

#### Scenario: Reject explicit recipe initiation when inputs or conditions fail
- **WHEN** explicit recipe initiation is requested for a recipe whose required inputs are absent or start conditions evaluate to false
- **THEN** no process starts and stored station inputs remain intact

### Requirement: Process Thermal Bounds Extraction
The system SHALL provide a pure-core extractor that inspects compiled `Expression` AST nodes in `ProcessDefinition.startConditions()` and `PhaseDefinition.condition()` to derive structured operating temperature constraints (`minTemp`, `maxTemp`, and inclusivity flags) for station temperature variables (`station.temperature` and `thermal.temp`).

#### Scenario: Extract lower-bound temperature requirement
- **WHEN** a process or phase condition is compiled from `"station.temperature >= 120"`
- **THEN** the thermal extractor returns a `ThermalRange` with `minTemp = 120.0`, `minInclusive = true`, and no upper bound

#### Scenario: Extract bounded temperature range
- **WHEN** a phase condition is compiled from `"station.temperature >= 70 && station.temperature <= 85"`
- **THEN** the thermal extractor returns a `ThermalRange` with `minTemp = 70.0`, `minInclusive = true`, `maxTemp = 85.0`, and `maxInclusive = true`

#### Scenario: Extract inverted comparison order
- **WHEN** a condition is compiled from `"120 <= station.temperature"`
- **THEN** the thermal extractor normalizes the operand order and returns `minTemp = 120.0` with `minInclusive = true`

#### Scenario: Combine start condition and phase thermal bounds
- **WHEN** a process defines `start_conditions` and one or more phase conditions with thermal bounds
- **THEN** extracting the overall process thermal range merges the constraints into a single effective thermal range (or returns empty if no thermal comparisons exist)

#### Scenario: Non-thermal condition yields empty range
- **WHEN** a process or phase condition is `Expression.ALWAYS_TRUE`, `"false"`, or compares only non-thermal variables
- **THEN** the thermal extractor returns `Optional.empty()`
