# Spec Delta

## ADDED Requirements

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
