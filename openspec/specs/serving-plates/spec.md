# serving-plates Specification

## Purpose

Defines reusable serving plate items (`croppy:plate_clean` and `croppy:plate_dirty`), quartz carpet-style crafting, plated food remainder cycling, water/cauldron plate washing, and optional 3D surface placement via DecorAte.

## Requirements

### Requirement: Clean and Dirty Serving Plate Items
The system SHALL register `croppy:plate_clean` and `croppy:plate_dirty` as bundled core items in category `misc`, extracting their default definitions on startup and rendering their respective custom item models.

#### Scenario: Extract and register plate items on startup
- **WHEN** the plugin initializes with missing plate item files
- **THEN** default item definitions for `croppy:plate_clean` and `croppy:plate_dirty` are extracted and registered in the item catalog under category `misc`

#### Scenario: Render distinct clean and dirty plate visuals
- **WHEN** a player holds or inspects `croppy:plate_clean` and `croppy:plate_dirty`
- **THEN** each item carries its Croppy item identity and resolves its distinct `croppy:plate_clean` or `croppy:plate_dirty` item model

### Requirement: Carpet-Style Clean Plate Crafting
The system SHALL provide a bundled shaped crafting recipe for `croppy:plate_clean` matching a 1x2 horizontal row of `minecraft:quartz_block` (`"QQ"`) that yields 3 `croppy:plate_clean` items.

#### Scenario: Craft clean plates in 2x2 or 3x3 crafting grid
- **WHEN** a player places two `minecraft:quartz_block` items side by side horizontally in any crafting grid
- **THEN** the crafting result produces 3 `croppy:plate_clean` items with valid Croppy metadata

### Requirement: Plated Dish Consumption Cycle
The system SHALL integrate serving plates into plated culinary recipes by requiring `croppy:plate_clean` as an input ingredient for `croppy:fried_egg` and returning `croppy:plate_dirty` as the consumption remainder when the dish is eaten.

#### Scenario: Cook fried egg with a clean plate
- **WHEN** a player cooks `croppy:fried_egg` on the skillet
- **THEN** the recipe requires 1 `minecraft:egg` and 1 `croppy:plate_clean` to yield 1 `croppy:fried_egg`

#### Scenario: Return dirty plate after eating fried egg
- **WHEN** a player finishes eating a `croppy:fried_egg`
- **THEN** the player receives 1 `croppy:plate_dirty` via the item's consumption remainder

### Requirement: Water and Cauldron Plate Washing
The system SHALL allow players holding `croppy:plate_dirty` to wash plates into `croppy:plate_clean` by right-clicking a water cauldron, water source block, or waterlogged block, subject to spatial claim protection.

#### Scenario: Wash single dirty plate in a water cauldron
- **WHEN** a player holding a stack of `croppy:plate_dirty` right-clicks a water cauldron without sneaking and has region permission
- **THEN** 1 `croppy:plate_dirty` is converted to 1 `croppy:plate_clean`, the cauldron water level decreases by 1 (becoming empty at level 0), splash particles and wash sound play, and localized MiniMessage feedback is shown

#### Scenario: Wash full stack while sneaking at an open water source
- **WHEN** a player holding multiple `croppy:plate_dirty` items sneak-right-clicks a water source or waterlogged block and has region permission
- **THEN** the entire held stack converts into `croppy:plate_clean` without depleting the water block, emitting splash particles, wash sound, and localized feedback

#### Scenario: Deny washing inside a protected region
- **WHEN** a player without permission in a protected region right-clicks a water source or cauldron with `croppy:plate_dirty`
- **THEN** the wash interaction is cancelled and no plate or cauldron state changes

### Requirement: Optional DecorAte 3D Plate Placement
When DecorAte is enabled, the system SHALL register an optional integration providing calibrated upright tabletop placement profiles and `croppy:display/plate_clean` / `croppy:display/plate_dirty` 3D display model mapping while preserving clean startup when DecorAte is absent.

#### Scenario: Place clean or dirty plate on a block surface with DecorAte
- **WHEN** DecorAte is enabled and a player places `croppy:plate_clean` or `croppy:plate_dirty` onto the top face of a block
- **THEN** DecorAte renders the corresponding 3D `croppy:display/plate_*` model upright flush on the surface and restores the exact `croppy:plate_*` item stack on pickup

#### Scenario: Server starts without DecorAte installed
- **WHEN** Croppy boots on a server where DecorAte is absent or disabled
- **THEN** plate crafting, cooking, consumption remainder, and washing remain fully operational without errors
