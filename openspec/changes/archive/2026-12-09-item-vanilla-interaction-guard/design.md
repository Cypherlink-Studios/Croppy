# Design

## Context

See `proposal.md` for motivation and scope. Across `Croppy` and `Croppy-addons`, more than 150 custom items reuse vanilla base materials (`minecraft:sweet_berries`, `minecraft:potato`, `minecraft:carrot`, `minecraft:cocoa_beans`, `minecraft:kelp`, `minecraft:brown_mushroom`, `minecraft:flower_pot`, `minecraft:beetroot_seeds`, `minecraft:snowball`, `minecraft:glass_bottle`, `minecraft:bone_meal`, `minecraft:shears`, `minecraft:wooden_hoe`, etc.) as visual carriers for 1.21.4+ `item-model` definitions.

Croppy's existing architecture already provides:
- `ItemDefinition` (`croppy-api`) and `YamlItemLoader` (`croppy-core`) for declarative item definitions.
- `AddonExtractionPolicy` (`croppy-core`) + `PluginConfig` (`croppy-paper`) as an established pattern for granular `config.yml` policies with per-key overrides.
- `ItemFactory` (`croppy-paper`) using Paper 1.21.4+ `DataComponentTypes` (`FOOD`, `CONSUMABLE`, `USE_REMAINDER`, `USE_COOLDOWN`, `MAX_STACK_SIZE`) and `PaperItemUpdateService` which delegates rebuilding to `ItemFactory`.
- Dedicated Croppy listeners (`CropPlantListener`, `StationBlockListener`, `StationInteractListener`, `WateringListener`, `FertilizerListener`, `PlateWashListener`, `RecipeBookItemListener`, `InspectionToolListener`, `PaperPaintingListener`, `CroppyConsumptionListener`) running at `NORMAL`/`HIGH` (with `StationBlockListener` at `MONITOR`).

## Goals / Non-Goals

**Goals:**
- Provide a pure-Java, immutable, thread-safe policy model in `croppy-api` / `croppy-core` with zero Bukkit/Paper coupling.
- Support safe-by-default granular toggles in `config.yml` plus deterministic override precedence (`Croppy mechanical exceptions > config.yml item overrides > item YAML overrides > config.yml global defaults`).
- Enforce all five categories (`PLACE`, `THROW`, `TOOL_USE`, `ENTITY_INTERACT`, `UNDECLARED_CONSUME`) in `croppy-paper` without breaking any existing Croppy or addon mechanics.
- Prevent client-side eating animations on non-consumable items backed by vanilla food materials by stripping native `FOOD`/`CONSUMABLE` Data Components in `ItemFactory`.

**Non-Goals:**
- Blocking custom items in vanilla crafting tables, furnaces, brewing stands, or villagers (`vanilla-crafting` / `vanilla-smelting`).
- Modifying existing `Croppy-addons` item YAMLs (safe-by-default automatically protects them out of the box).
- Adding player-facing chat/actionbar messages when vanilla interactions are silently blocked (preventing spam during normal gameplay).

## Decisions

### 1. Pure-Java Policy & Enum Placement (Hexagonal Boundaries)
- **`croppy-api`**: Add `VanillaInteractionType` enum (`PLACE`, `THROW`, `TOOL_USE`, `ENTITY_INTERACT`, `UNDECLARED_CONSUME`) with `configKey()` helper (`block-place`, `block-throw`, `block-tool-use`, `block-entity-interact`, `block-undeclared-consume`) and `fromConfigKey(String)` supporting both kebab-case and snake_case.
- **`croppy-api`**: Add `Map<VanillaInteractionType, Boolean> vanillaInteractionOverrides` to `ItemDefinition` with backward-compatible constructor overloads defaulting to `Map.of()`.
- **`croppy-core`**: Add immutable `VanillaInteractionPolicy` (mirroring `AddonExtractionPolicy`) holding global defaults (`EnumMap<VanillaInteractionType, Boolean>`, all `true` by default) and `Map<Key, Map<VanillaInteractionType, Boolean>> configOverrides`, with `isBlocked(Key itemKey, ItemDefinition definition, VanillaInteractionType type)` implementing precedence:
  1. `configOverrides.get(itemKey).get(type)` (if present)
  2. `definition.vanillaInteractionOverrides().get(type)` (if definition != null and present)
  3. `globalDefaults.getOrDefault(type, true)`
- *Alternative considered*: Putting policy resolution inside `PluginConfig` in `croppy-paper`. Rejected because `croppy-core` unit tests should verify precedence and YAML parsing without Bukkit mocks.

### 2. Event Priority & Mechanical Exemption Strategy
- Register a dedicated `VanillaItemInteractionListener` in `croppy-paper` using `@EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)`.
- **Why `HIGHEST` + `ignoreCancelled = true`**: All Croppy and addon listeners (`StationInteractListener`, `WateringListener`, `FertilizerListener`, `PlateWashListener`, `RecipeBookItemListener`, `InspectionToolListener`, etc.) run at `LOW`/`NORMAL`/`HIGH`. If they handle an interaction, they cancel the event, so the vanilla guard never interferes. Only unhandled vanilla fallbacks reach `HIGHEST`.
- **Special case for `BlockPlaceEvent`**: `StationBlockListener` listens at `MONITOR` (and `CropPlantListener` at `NORMAL`), so `VanillaItemInteractionListener.onBlockPlace` explicitly exempts items when:
  - `speciesRegistry.findBySeedItem(itemKey.asString().toLowerCase(Locale.ROOT)).isPresent()`, OR
  - `stationRegistry.get(itemKey).isPresent()`.
- **Special case for `HangingPlaceEvent`**: Paintings with `itemFactory.extractPaintingVariant(item).isPresent()` are exempted.
- **Special case for `THROW` (`snowball`-backed consumables like `affogato`)**:
  - Listen to Paper's `PlayerLaunchProjectileEvent` (or `ProjectileLaunchEvent` fallback) at `EventPriority.HIGHEST`. When cancelled for a `snowball`-backed custom item that has `block-throw: true`, the snowball is not thrown and the item is not lost.
  - Note: For `snowball`-backed items that ALSO declare `ConsumableProperties`, verify during testing whether MC 1.21.4+ client/server triggers `PlayerLaunchProjectileEvent` before `CONSUMABLE` eating; if `snowball`'s `use()` preempts eating on `RIGHT_CLICK_AIR`, cancelling the projectile launch preserves the item (and `PlayerInteractEvent` handling should be verified in unit/server tests).

### 3. `TOOL_USE` Detection Scope
- On `PlayerInteractEvent` (`RIGHT_CLICK_BLOCK` or `RIGHT_CLICK_AIR`, `HIGHEST`, `ignoreCancelled = true`), only cancel vanilla tool/block uses when the base `Material` and target block actually have a vanilla item-use side effect, rather than cancelling all right-clicks blindly (which would prevent opening chests, doors, buttons, or interacting with vanilla utility blocks while holding a custom item!).
- Specifically, cancel `PlayerInteractEvent` (`useItemInHand = DENY`, leaving `useInteractedBlock` intact when clicking interactive blocks like chests/doors unless the item itself consumes the click) for:
  - `BONE_MEAL` on any block
  - `*_HOE`, `*_SHOVEL`, `*_AXE` on tillable/flattenable/strippable blocks (or always deny `useItemInHand` for custom hoes/shovels/axes on `RIGHT_CLICK_BLOCK`)
  - `SHEARS` on shearable blocks (`PUMPKIN`, `BEEHIVE`, `BEE_NEST`, etc.)
  - `GLASS_BOTTLE` when clicking water / waterlogged blocks / water cauldrons (or raycasting water on `RIGHT_CLICK_AIR`)
  - `BUCKET` / `WATER_BUCKET` / `LAVA_BUCKET` / `POWDER_SNOW_BUCKET`
  - `FLINT_AND_STEEL` / `FIRE_CHARGE`
  - Any custom item right-clicking a `COMPOSTER` (when `Material` is compostable)
- Using `event.setUseItemInHand(Event.Result.DENY)` (instead of `event.setCancelled(true)` when clicking an interactive block like a chest or door) ensures players can still open doors/chests while holding a custom item!

### 4. Dual-Layer `UNDECLARED_CONSUME` Protection
- **Layer 1 (Preventive, `ItemFactory`)**: Inject/set `VanillaInteractionPolicy` on `ItemFactory` (updated on startup and `/croppy reload`). When `createItemStack` / `createBukkitItem` builds a custom item with NO static `ConsumableProperties` AND NO dynamic contributor `ConsumableProperties`, and `policy.isBlocked(key, def, UNDECLARED_CONSUME)` is `true`, call `item.unsetData(DataComponentTypes.FOOD)` and `item.unsetData(DataComponentTypes.CONSUMABLE)` (wrapped in `try-catch` matching existing `ItemFactory` DataComponent guards for MockBukkit/unit-test safety).
- **Layer 2 (Reactive, `VanillaItemInteractionListener`)**: On `PlayerItemConsumeEvent` (`HIGHEST`, `ignoreCancelled = true`), if the item is a Croppy item with neither static nor dynamic `ConsumableProperties` and `policy.isBlocked(key, def, UNDECLARED_CONSUME)` is `true`, cancel the event. This protects legacy stacks already in player inventories prior to `/croppy item update`.

## Risks / Trade-offs

- **[Risk] Over-blocking right-clicks on vanilla interactive blocks (chests, doors, crafting tables) while holding a custom item** → Mitigation: In `TOOL_USE`, prefer `event.setUseItemInHand(Event.Result.DENY)` over full `event.setCancelled(true)` when the clicked block is interactable, and target specific vanilla item-use materials/blocks rather than blanket-denying every right-click.
- **[Risk] Future addons introducing custom placeable items that aren't in `SpeciesRegistry` or `StationRegistry`** → Mitigation: Addons can declare `vanilla-interactions: { block-place: false }` directly in their item YAML (`items/*.yml`), or handle placement in their own listener at `NORMAL`/`HIGH` and cancel the vanilla event.
- **[Risk] Server reload (`config.yml` change) leaving stale `VanillaInteractionPolicy` reference in `ItemFactory` or listener** → Mitigation: Update the `VanillaInteractionPolicy` reference on `ItemFactory` and `VanillaItemInteractionListener` (or read via a shared `Supplier<VanillaInteractionPolicy>` / `PluginConfig` accessor) so `/croppy reload` takes effect immediately.
- **[Risk] `DataComponentTypes.unsetData` unavailable or throwing in mocked unit test environments** → Mitigation: Wrap `unsetData` in the same `try-catch (Throwable)` guard pattern already used in `ItemFactory.applyConsumableDataComponents`, and test policy evaluation + listener logic directly in JUnit 5.
