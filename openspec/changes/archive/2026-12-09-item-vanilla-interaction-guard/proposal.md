# Proposal

## Why

Custom Croppy and addon items rely on vanilla Minecraft base materials (such as `minecraft:sweet_berries`, `minecraft:potato`, `minecraft:carrot`, `minecraft:snowball`, `minecraft:glass_bottle`, `minecraft:bone_meal`, `minecraft:shears`, and `minecraft:kelp`) as visual carriers for custom `item-model` assets. Because no generic vanilla-interaction guard exists, players can accidentally trigger unintended vanilla behaviors—such as planting `brewery:grape` as a vanilla sweet berry bush, throwing `croppy_cuisine:affogato` as a snowball, filling `olive_oil` with water, feeding custom ingredients to animals, or eating non-consumable ingredients—breaking gameplay immersion and losing custom items.

## What Changes

- Introduce a granular, safe-by-default vanilla interaction protection policy configured in `config.yml` under `items.vanilla-interactions`, covering five interaction categories:
  - `block-place` (blocking placement of custom items that are not registered crop seeds or crafting stations)
  - `block-throw` (blocking projectile launching of custom items such as `snowball`-backed dishes)
  - `block-tool-use` (blocking vanilla block/tool actions such as `bone_meal`, `glass_bottle` water filling, `hoe` tilling, `shears`, and `composter` insertion when not handled by Croppy)
  - `block-entity-interact` (blocking vanilla mob feeding, breeding, shearing, or entity interactions with custom items)
  - `block-undeclared-consume` (blocking vanilla eating/drinking of custom items that do not declare `food`, `consumable`, or `effects` properties, both via Paper 1.21.4+ Data Component stripping in `ItemFactory` and a server-side `PlayerItemConsumeEvent` safety net)
- Support per-item overrides in both `config.yml` (`items.vanilla-interactions.overrides.<item_id>`) and individual item YAML definitions (`items/*.yml` under `vanilla-interactions:`), with deterministic precedence: Croppy mechanical exceptions > `config.yml` item overrides > item YAML overrides > `config.yml` global defaults.
- Preserve all legitimate Croppy mechanics automatically: registered crop seeds (`SpeciesRegistry`), registered crafting stations (`StationRegistry`), custom paintings (`paintingVariant`), declared/dynamic consumables, and all existing Croppy and addon listeners (by evaluating world-interaction guards at `EventPriority.HIGHEST` with `ignoreCancelled = true`).
- Out of scope: blocking custom items in vanilla crafting table or furnace recipes (`vanilla-crafting` / `vanilla-smelting`), which remain unaffected.

## Capabilities

### New Capabilities
- `item-vanilla-protection`: Granular, safe-by-default policy and runtime enforcement preventing unintended vanilla world, projectile, tool, entity, and undeclared consumption interactions on custom Croppy items while preserving Croppy mechanics and supporting hierarchical overrides.

### Modified Capabilities
- `item-registry`: Extend `ItemDefinition` and `YamlItemLoader` with optional per-item `vanilla-interactions` overrides, and update `ItemFactory` to strip native `FOOD`/`CONSUMABLE` Data Components when `block-undeclared-consume` applies to an item without consumable properties.

## Impact

- **`croppy-api`**: New `VanillaInteractionType` enum and backward-compatible `vanillaInteractionOverrides` map on `ItemDefinition`.
- **`croppy-core`**: New immutable `VanillaInteractionPolicy` domain policy; `YamlItemLoader` extended to parse optional `vanilla-interactions` blocks in `items/*.yml`.
- **`croppy-paper`**:
  - `config.yml` and `PluginConfig`: new `items.vanilla-interactions` configuration section and parser.
  - `ItemFactory`: strips `DataComponentTypes.FOOD` and `DataComponentTypes.CONSUMABLE` for non-consumable custom items when `block-undeclared-consume` is active (also automatically applied during `/croppy item update` via `PaperItemUpdateService`).
  - New `VanillaItemInteractionListener` registered in `CroppyPlugin` to enforce `PLACE`, `THROW`, `TOOL_USE`, `ENTITY_INTERACT`, and `UNDECLARED_CONSUME` guards.
- **Backwards Compatibility**: Fully backward-compatible with existing item YAMLs, addon APIs, and `config.yml` files (missing keys default to `true` for safe-by-default protection).
