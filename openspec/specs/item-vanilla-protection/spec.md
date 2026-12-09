# item-vanilla-protection Specification

## Purpose

TBD - created by archiving change item-vanilla-interaction-guard. Update Purpose after archive.

## Requirements

### Requirement: Granular Safe-By-Default Vanilla Interaction Policy
The system SHALL evaluate vanilla interaction protection for custom Croppy items using a granular policy configured in `config.yml` under `items.vanilla-interactions`, with five independent categories that all default to `true` (blocked) when omitted:
- `block-place`
- `block-throw`
- `block-tool-use`
- `block-entity-interact`
- `block-undeclared-consume`

#### Scenario: Default policy blocks all five categories when config section is omitted
- **WHEN** `config.yml` omits `items.vanilla-interactions` or any individual toggle key
- **THEN** the resolved policy treats every omitted category as `true` (blocked by default)

#### Scenario: Admin disables a single category globally in config.yml
- **WHEN** `config.yml` sets `items.vanilla-interactions.block-entity-interact: false` while leaving other categories unset
- **THEN** the resolved policy allows vanilla entity interactions on custom items while continuing to block `block-place`, `block-throw`, `block-tool-use`, and `block-undeclared-consume`

### Requirement: Deterministic Policy Precedence with Per-Item Overrides
The system SHALL resolve whether a vanilla interaction category is blocked for a custom item using strict precedence (highest to lowest): mechanical Croppy exceptions, `config.yml` per-item overrides (`items.vanilla-interactions.overrides.<item_id>`), item YAML overrides (`vanilla-interactions`), and `config.yml` global defaults. Non-Croppy vanilla items MUST remain unaffected.

#### Scenario: Config.yml item override takes precedence over item YAML override
- **WHEN** an item YAML declares `vanilla-interactions.block-place: false` and `config.yml` declares `items.vanilla-interactions.overrides.<item_id>.block-place: true`
- **THEN** the resolved policy blocks `PLACE` for that item

#### Scenario: Item YAML override takes precedence over global config default
- **WHEN** `config.yml` has `items.vanilla-interactions.block-place: true` with no per-item override for `myaddon:decorative_pot`, and `myaddon:decorative_pot`'s item YAML declares `vanilla-interactions.block-place: false`
- **THEN** the resolved policy allows `PLACE` for `myaddon:decorative_pot`

#### Scenario: Non-Croppy vanilla items are never affected
- **WHEN** a player interacts with a standard vanilla `ItemStack` that does not carry Croppy item identification metadata
- **THEN** the vanilla interaction guard ignores the event and leaves vanilla behavior unchanged

### Requirement: Automatic Preservation of Registered Croppy Mechanics
The system SHALL automatically exempt registered crop seeds (`SpeciesRegistry`) and crafting stations (`StationRegistry`) from `block-place`, custom paintings (`paintingVariant`) from hanging placement blocking, and declared or dynamic consumables from `block-undeclared-consume`, while allowing existing Croppy and addon listeners to handle events before the guard runs.

#### Scenario: Registered crop seed remains plantable
- **WHEN** a player plants a custom seed item registered in `SpeciesRegistry` (such as `brewery:grape_seeds` or `croppy:wheat_seeds`) on valid soil while `block-place: true`
- **THEN** the guard allows placement to proceed so the crop planting listener registers the crop

#### Scenario: Non-seed fruit item backed by a plantable vanilla material is blocked from planting
- **WHEN** a player attempts to place `brewery:grape` (`minecraft:sweet_berries`), `croppy_cuisine:garlic` (`minecraft:potato`), or `croppy_cuisine:soybean` (`minecraft:beetroot_seeds`) on dirt or farmland while `block-place: true`
- **THEN** the guard cancels the block placement so no vanilla bush or crop is planted and the custom item is not consumed

#### Scenario: Registered crafting station remains placeable
- **WHEN** a player places a custom item registered in `StationRegistry` (such as `croppy:cooking_pot` or `brewery:fermentation_barrel`) while `block-place: true`
- **THEN** the guard allows placement to proceed so the station placement listener registers the station

#### Scenario: Custom item interaction with a Croppy station is not blocked
- **WHEN** a player right-clicks a Croppy crafting station holding `brewery:grape` (`minecraft:sweet_berries`) while `block-place: true` and `block-tool-use: true`
- **THEN** the station interaction listener handles the item normally and the vanilla guard does not interfere

### Requirement: Runtime Enforcement of Blocked Vanilla Interaction Categories
The system SHALL cancel unhandled vanilla `PLACE`, `THROW`, `TOOL_USE`, `ENTITY_INTERACT`, and `UNDECLARED_CONSUME` events on custom Croppy items on the server main thread whenever the resolved policy blocks that category, without interfering with already-cancelled events or vanilla interactive block access.

#### Scenario: Throwable dish cannot be thrown as a snowball
- **WHEN** a player attempts to throw `croppy_cuisine:affogato` (backed by `minecraft:snowball`) while `block-throw: true`
- **THEN** the projectile launch is cancelled and the item is not lost

#### Scenario: Custom fertilizer does not apply vanilla bone meal to grass
- **WHEN** a player right-clicks a vanilla grass block or vanilla wheat crop holding `croppy:growth_fertilizer` (`minecraft:bone_meal`) while `block-tool-use: true`
- **THEN** the guard cancels the vanilla bone meal action while still allowing `FertilizerListener` to fertilize Croppy crops and farmland

#### Scenario: Custom glass-bottle ingredient does not fill with water
- **WHEN** a player right-clicks a water source block or filled cauldron holding `croppy_cuisine:olive_oil` (`minecraft:glass_bottle`) while `block-tool-use: true`
- **THEN** the guard cancels the vanilla water-filling interaction and preserves the custom item

#### Scenario: Custom wheat or berry item does not feed or breed animals
- **WHEN** a player right-clicks a cow with `brewery:barley` (`minecraft:wheat`) or a fox with `brewery:grape` (`minecraft:sweet_berries`) while `block-entity-interact: true`
- **THEN** the guard cancels the entity interaction and preserves the custom item

#### Scenario: Legacy non-consumable custom item cannot be eaten
- **WHEN** a player attempts to consume a pre-existing `brewery:grape` (`minecraft:sweet_berries`) that still has vanilla food components while `block-undeclared-consume: true`
- **THEN** the server-side consumption guard cancels the consumption event and preserves the item
