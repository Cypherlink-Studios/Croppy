## MODIFIED Requirements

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

## ADDED Requirements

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
