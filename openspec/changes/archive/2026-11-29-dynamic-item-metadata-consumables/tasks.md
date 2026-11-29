# Tasks

## 1. Croppy Engine SPI (`croppy-api` & `croppy-paper`)

- [x] 1.1 Add `default Optional<ConsumableProperties> resolveConsumableProperties(StoredItem item)` returning `Optional.empty()` to `ItemMetadataContributor` in `croppy-api` and verify `:croppy-api:compileJava` passes.
- [x] 1.2 Refactor `ItemFactory#applyConsumableDataComponents` in `croppy-paper` to accept `(ItemStack, ConsumableProperties, Key fallbackCooldownGroup, int quality)` and invoke `ItemMetadataContributor#resolveConsumableProperties(StoredItem)` inside `ItemFactory#createBukkitItem(StoredItem)` (falling back to `ItemDefinition#getConsumableProperties()` when no contributor supplies an override); verify with a JUnit 5 test in `croppy-paper` covering contributor override, empty container non-consumable behavior, and static `ItemDefinition` fallback.
- [x] 1.3 Run `.\gradlew.bat test` and `.\gradlew.bat :croppy-api:publishToMavenLocal` in `Croppy` and verify all tests pass with zero failures.

## 2. Croppy Brewery Container & Consumable Parity (`Croppy-addons/addons/brewery`)

- [x] 2.1 Update `addons/brewery/src/main/resources/items/containers/small_bottle.yml` and `large_bottle.yml` to use `material: "minecraft:glass_bottle"` and remove their static `consumable:` block; verify `BreweryResourcesIntegrityTest` passes and empty bottles are non-consumable.
- [x] 2.2 Implement `BreweryItemMetadataContributor#resolveConsumableProperties(StoredItem)` returning quality-scaled `ConsumableProperties` (`FOOD` with `0` nutrition when `SPOILED` or `freshness <= 0.1`, `DRINK` animation, `1.6s`, `hasConsumeParticles = false`, and `remainderItemKey = brewery:small_bottle | brewery:large_bottle`) and add unit tests verifying both fresh and spoiled beverages.
- [x] 2.3 Align `BottleItemHelper#buildBukkitBottle` (and its callers in `BreweryCommand`) with `Material.GLASS_BOTTLE`, `BreweryItemMetadataContributor#resolveConsumableProperties`, and reusable empty `brewery:small_bottle` / `brewery:large_bottle` `USE_REMAINDER`, verifying `BreweryConsumptionListenerTest` and packaging metadata tests pass.

## 3. Brewery Config Wiring & Must Orphan Batch Fix (`Croppy-addons/addons/brewery`)

- [x] 3.1 Wire `simulation.evolution-interval-ticks` and `simulation.unloaded-*` (`unloaded-fermentation`, `unloaded-aging`, `unloaded-thermal`) from `config.yml` in `CroppyBreweryAddon` into `BreweryProcessBridge` and `BreweryMvpCatalog`, adding a unit test verifying custom interval and unloaded behavior parsing/application.
- [x] 3.2 Update `BreweryProcessBridge#resolveBrewingRecipe` so an explicit `recipe_key` not present in Brewery's `recipeRegistry` (such as `brewery:apple_must` or `brewery:grape_must`) returns `Optional.empty()` without falling back by `processKey`, and verify with a test in `BreweryProcessBridgeTest` that no orphan batch is created in `BatchRepository`.

## 4. Cross-Repo Build & Validation

- [x] 4.1 Run `.\gradlew.bat test` and `.\gradlew.bat :addons:croppy-brewery:shadowJar` in `Croppy-addons`, plus `openspec validate "dynamic-item-metadata-consumables" --strict` in `Croppy`, verifying zero test failures and strict OpenSpec validation pass.
