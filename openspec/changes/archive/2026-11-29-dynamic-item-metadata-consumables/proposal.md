# Proposal

## Why

`ItemMetadataContributor` in `croppy-api` already allows addons to dynamically contribute PDC tags, lore, display names, and `item_model` overrides per `StoredItem` instance, but it lacks a hook for dynamic `ConsumableProperties`. As a result, addons with stateful containers (such as `croppy-brewery`) must either declare `consumable:` on the empty base container YAML (making empty containers drinkable) or duplicate Paper Data Component logic outside `ItemFactory` (causing station-crafted items and command-built items to diverge in native `FOOD` / `USE_REMAINDER` components).

## What Changes

- **`croppy-api`**: Add a default method `Optional<ConsumableProperties> resolveConsumableProperties(StoredItem item)` on `ItemMetadataContributor` so addons can dynamically provide `ConsumableProperties` (`FOOD`, `CONSUMABLE`, `USE_REMAINDER`, `USE_COOLDOWN`) for stateful `StoredItem` instances while keeping `Croppy` completely addon-agnostic.
- **`croppy-paper`**: Refactor `ItemFactory.applyConsumableDataComponents` to accept `ConsumableProperties` directly alongside `ItemDefinition` overloads, and invoke `ItemMetadataContributor#resolveConsumableProperties(StoredItem)` inside `ItemFactory.createBukkitItem(StoredItem)` (and `applyStoredMetadata` flow) when a contributor supplies dynamic consumable attributes.
- **Coordinated downstream `Croppy-addons` (`croppy-brewery`) v0.1 / 0.14.0 stabilization**:
  - Switch `brewery:small_bottle` and `brewery:large_bottle` base definitions to `minecraft:glass_bottle` without base `consumable:` so empty bottles are not drinkable.
  - Implement `BreweryItemMetadataContributor#resolveConsumableProperties(StoredItem)` and align `BottleItemHelper#buildBukkitBottle` so all filled bottles (station outputs, `/brewery mix`, `/brewery split`) carry unified native `FOOD`, `CONSUMABLE`, and `USE_REMAINDER` (returning empty `brewery:small_bottle` / `brewery:large_bottle`).
  - Wire `config.yml` (`simulation.evolution-interval-ticks` and `unloaded-*` policies) into `CroppyBreweryAddon`, `BreweryProcessBridge`, and `BreweryMvpCatalog`.
  - Prevent `BreweryProcessBridge#resolveBrewingRecipe` from falling back by `processKey` when an explicit `recipe_key` (such as `brewery:apple_must` or `brewery:grape_must`) is not a registered `BrewingRecipe`, eliminating orphan batches in SQLite.

## Capabilities

### New Capabilities

### Modified Capabilities
- `item-registry`: Extend `ItemMetadataContributor` and `ItemFactory` item construction so registered metadata contributors can dynamically resolve native `ConsumableProperties` (`FOOD`, `CONSUMABLE`, `USE_REMAINDER`, `USE_COOLDOWN`) for a `StoredItem`.

## Impact

- **Affected `Croppy` modules**: `croppy-api` (`ItemMetadataContributor`), `croppy-paper` (`ItemFactory`, unit tests). Purely additive and backward-compatible.
- **Zero domain coupling**: `Croppy` remains strictly neutral with no knowledge of Brewery or any specific addon.
- **Downstream consumer (`Croppy-addons/addons/brewery`)**: Enables unified, clean container consumption, config-driven simulation intervals/unloaded policies, and clean intermediate must processing.
