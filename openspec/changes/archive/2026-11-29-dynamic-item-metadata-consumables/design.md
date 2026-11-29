# Design

## Context

See `proposal.md` for motivation and scope. Currently:
- `ItemMetadataContributor` (`croppy-api`) exposes `serializeMetadata`, `formatLore`, `deserializeMetadata`, `resolveItemModel`, and `resolveDisplayName`.
- `ItemFactory` (`croppy-paper`) applies `DataComponentTypes` (`FOOD`, `CONSUMABLE`, `USE_REMAINDER`, `USE_COOLDOWN`) only from `ItemDefinition#getConsumableProperties()` inside `createItemStack` and `createBukkitItem` (when `stored.quality() > 0`).
- In `Croppy-addons/addons/brewery`, containers (`small_bottle.yml`, `large_bottle.yml`) used `minecraft:potion` with a static `consumable:` block, making empty containers drinkable while station-produced filled bottles lacked `FOOD` components (unlike `/brewery mix` and `/brewery split` built via `BottleItemHelper`).

## Goals / Non-Goals

**Goals:**
- Extend `ItemMetadataContributor` in `croppy-api` with a pure-Java default hook `Optional<ConsumableProperties> resolveConsumableProperties(StoredItem item)` that preserves binary/source compatibility for existing contributors.
- Refactor `ItemFactory` in `croppy-paper` to apply `ConsumableProperties` cleanly from either `ItemDefinition` or `ItemMetadataContributor` overrides (taking contributor overrides last so stateful items win).
- Keep `Croppy` 100% addon-neutral (zero references to Brewery or container semantics).
- Coordinate the 4 Brewery v0.1 / 0.14.0 stabilization fixes in `Croppy-addons`: non-consumable empty `minecraft:glass_bottle` containers, unified `BreweryItemMetadataContributor` + `BottleItemHelper` consumables returning empty `brewery:small_bottle` / `brewery:large_bottle`, `config.yml` simulation wiring, and eliminating orphan batches on `apple_must` / `grape_must`.

**Non-Goals:**
- Multi-sip partial consumption of `large_bottle`, cellar/barrel `AGING` tickers, new recipes, or localization (`locales/`) — all deferred to Brewery v0.2.
- Modifying `StationBinaryCodec` or `DatabaseService`.

## Decisions

1. **Extend `ItemMetadataContributor` instead of adding an addon-side inventory listener**
   - **Decision**: Add `default Optional<ConsumableProperties> resolveConsumableProperties(StoredItem item)` returning `Optional.empty()` in `croppy-api`, and extract `ItemFactory#applyConsumableDataComponents(ItemStack, ConsumableProperties, Key fallbackCooldownGroup, int quality)` in `croppy-paper`.
   - **Rationale**: `ItemFactory` is already the single choke point for station outputs, GUI synchronization, and catalog item generation. Adding `resolveConsumableProperties` completes the existing contributor contract alongside `resolveItemModel` and `resolveDisplayName` without leaking any addon domain logic into `Croppy`.
   - **Alternative considered**: Keeping `Croppy` untouched and patching `ItemStack`s via Bukkit inventory/pickup listeners inside `croppy-brewery`. Rejected because it is fragile, misses direct `ItemFactory.createBukkitItem` callers, and splits item construction responsibilities.

2. **Empty bottle base material (`minecraft:glass_bottle`) + reusable `USE_REMAINDER`**
   - **Decision**: Change `small_bottle.yml` and `large_bottle.yml` from `minecraft:potion` (which carries vanilla `CONSUMABLE` component by default in 1.21.8) to `minecraft:glass_bottle` with no `consumable:` section, and set `ConsumableProperties#remainderItemKey` to `brewery:small_bottle` or `brewery:large_bottle` on filled beverages.
   - **Rationale**: Empty bottles become strictly non-drinkable, while finishing any Brewery drink returns the matching empty `brewery:*_bottle` ready for reuse in `brewery:bottling_station` (`ItemFactory.resolveItemStack("brewery:small_bottle", 1)` resolves the clean empty `ItemDefinition`).
   - **Alternative considered**: Stripping `DataComponentTypes.CONSUMABLE` via `unsetData` on `minecraft:potion`. Rejected because `minecraft:glass_bottle` natively has no `CONSUMABLE` component and requires no defensive component removal.

3. **Explicit `recipe_key` guard in `BreweryProcessBridge#resolveBrewingRecipe`**
   - **Decision**: When `ProcessInstance` carries a `"recipe_key"` context variable, look up that exact `Key` in Brewery's `recipeRegistry`; if absent (e.g., `brewery:apple_must`, `brewery:grape_must` which produce ingredient items rather than packaged beverages), return `Optional.empty()` instead of falling back by `processKey`. Retain the `processKey` fallback only when `"recipe_key"` is null.
   - **Rationale**: Prevents intermediate non-beverage recipes sharing `brewery:fruit_extraction` from creating unused `apple_juice` batches in SQLite.

4. **Wiring `config.yml` simulation keys**
   - **Decision**: Read `simulation.evolution-interval-ticks` (converted via `Math.max(1L, ticks) * 50L`) in `CroppyBreweryAddon` and pass it into `BreweryProcessBridge`; read `simulation.unloaded-fermentation` and `simulation.unloaded-thermal` (`UnloadedBehavior`) and pass them into `BreweryMvpCatalog.registerAll(...)` (defaulting safely on invalid enum strings).

## Risks / Trade-offs

- **Risk**: `ItemFactory#applyConsumableDataComponents(ItemStack, ConsumableProperties, Key, int)` uses `resolveItemStack` for `USE_REMAINDER`, which logs a warning if an unknown key is passed -> **Mitigation**: Brewery's `BreweryResourcesIntegrityTest` and unit tests verify `brewery:small_bottle` / `brewery:large_bottle` exist, and `CroppyBreweryAddon` uses `SMALL_BOTTLE` / `LARGE_BOTTLE` constants.
- **Risk**: `BottleItemHelper#buildBukkitBottle` (used by `/brewery mix` and `/brewery split`) does not receive `ItemFactory` directly -> **Mitigation**: Update `BottleItemHelper#buildBukkitBottle` to use `Material.GLASS_BOTTLE`, invoke `BreweryItemMetadataContributor#resolveConsumableProperties`, and build the empty `USE_REMAINDER` stack via `ItemRegistry` (`context.getItemRegistry()`) or consistent container `ItemStack` construction so both paths match identically.
- **Risk**: `simulation.unloaded-aging` in `config.yml` has no active `AGING` process spec in v0.1 -> **Mitigation**: Parse and validate it cleanly in `CroppyBreweryAddon` (ready for v0.2) without breaking existing configs.
