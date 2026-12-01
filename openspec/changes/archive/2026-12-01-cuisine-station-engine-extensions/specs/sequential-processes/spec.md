# Spec Delta

## ADDED Requirements

### Requirement: Explicit Recipe-Key Process Initiation
The process engine SHALL support initiating a process for an explicitly specified recipe key on an idle station, validating its inputs and start conditions directly without ambiguity resolution across other matching recipes.

#### Scenario: Start explicitly chosen recipe when multiple recipes share inputs
- **WHEN** a station holds `minecraft:beef` and the system invokes process initiation with recipe key `croppy_cuisine:cut_vacio`
- **THEN** the engine validates `croppy_cuisine:cut_vacio` inputs and start conditions, consumes the matching inputs, and transitions the process to its initial phase for `croppy_cuisine:cut_vacio`

#### Scenario: Reject explicit recipe initiation when inputs or conditions fail
- **WHEN** explicit recipe initiation is requested for a recipe whose required inputs are absent or start conditions evaluate to false
- **THEN** no process starts and stored station inputs remain intact
