# Design

## Context

See `proposal.md` for motivation. Currently, `plate_clean` and `plate_dirty` exist only as unused 2D/3D assets and DecorAte profiles inside `Croppy-addons` (`brewery` addon), while Croppy core already has:
- `YamlItemLoader` + `ItemFactory` support for `consumable.remainder` (`DataComponentTypes.USE_REMAINDER`) resolving any `croppy:*` item key.
- `YamlCraftingRecipeLoader` supporting compact shaped patterns such as 1x2 `"QQ"` rows (`ShapedRecipe.shape("QQ")`).
- `WateringListener` fluid raytracing (`FluidCollisionMode.ALWAYS`), `WATER_CAULDRON` / `WATER` / `Waterlogged` detection, and `ProtectionPort` checks.
- `IntegrationManager` lifecycle management in `croppy-integrations:common` and `CroppyPlugin` (`paper-plugin.yml` already soft-depends `DecorAte`).

However, `Croppy` does not yet declare `mavenLocal()` in root `build.gradle.kts` or have a `croppy-integrations:decorate` submodule compiling against `dev.decorate:decorate-api:0.6.0`.

## Goals / Non-Goals

**Goals:**
- Move serving plate items (`croppy:plate_clean`, `croppy:plate_dirty`) and their 2D + 3D assets (updated to v4 `plate_dirty`) into Croppy core so dishes are self-contained without requiring the Brewery addon.
- Provide a complete loop: quartz crafting -> plated cooking (`croppy:fried_egg`) -> consumption returning `croppy:plate_dirty` -> right-click water/cauldron washing -> `croppy:plate_clean`.
- Isolate optional `dev.decorate:decorate-api:0.6.0` usage in a dedicated `croppy-integrations:decorate` module following the same pattern as `worldguard`, `papi`, and `vault`.

**Non-Goals:**
- Converting soup/stew items (`tomato_soup`, `vegetable_stew`) from `minecraft:bowl` to `croppy:plate_clean` (bowls remain bowls).
- Building a custom dishwashing workstation block or sink furniture; washing uses vanilla water cauldrons and water blocks.
- Adding a separate `ProtectionAction.WASH` enum constant or new WorldGuard custom flag; reuse `ProtectionAction.WATER` for spatial claim checks at water blocks/cauldrons.

## Decisions

### 1. Core `croppy` Namespace + `misc` Category for Plates
- **Choice**: Register `croppy:plate_clean` and `croppy:plate_dirty` in `items/misc/` (material `minecraft:paper` or `minecraft:brick` with `item-model: "croppy:plate_clean"` / `"croppy:plate_dirty"`).
- **Rationale**: Keeps culinary tableware in Croppy core where food recipes live, avoids forcing Croppy core to depend on `croppy-brewery`, and matches existing utility items (`items/misc/recipe_book.yml`, `items/misc/burnt_food.yml`).
- **Alternative Considered**: Leaving plates in `brewery:*`. Rejected because core dishes like `croppy:fried_egg` cannot require addon items cleanly.

### 2. Carpet-Style Quartz Crafting (`"QQ"` -> 3x `croppy:plate_clean`)
- **Choice**: Author `crafting/misc/plate_clean.yml` as `type: "shaped"`, `shape: ["QQ"]`, `ingredients: { Q: "minecraft:quartz_block" }`, `result: { item: "croppy:plate_clean", amount: 3 }`.
- **Rationale**: Matches vanilla carpet ergonomics (usable in both 2x2 player inventory and 3x3 crafting tables) and fits the white ceramic plate visual.

### 3. Plated `croppy:fried_egg` Lifecycle Using Existing `USE_REMAINDER`
- **Choice**: Add `{ item: "croppy:plate_clean", amount: 1 }` to `recipes/fried_egg.yml` inputs and set `consumable.remainder: "croppy:plate_dirty"` on `items/ingredients/fried_egg.yml`.
- **Rationale**: Reuses Croppy's existing `ConsumableProperties.remainderItemKey` -> `DataComponentTypes.USE_REMAINDER` pipeline without custom eating listeners. Note: update `CroppyConsumptionTest` (or add recipe/remainder assertions) to verify `fried_egg` resolves `croppy:plate_dirty` remainder cleanly.

### 4. `PlateWashListener` + Shared Water-Source Detection
- **Choice**: Extract or share water-source raytracing/block detection (`WATER` level 0, `WATER_CAULDRON`, `Waterlogged`) between `WateringListener` and a new `PlateWashListener` (e.g., via a small package/platform helper `WaterSourceResolver` in `croppy-paper`).
  - Normal right-click washes 1 dirty plate from the held stack; sneak right-click washes the whole held stack (for open water sources) or up to what the cauldron can hold? Wait: for `WATER_CAULDRON`, each single wash decrements `Levelled.level` by 1 (and sets `Material.CAULDRON` when reaching 0); if sneaking on a cauldron, cap washed plates by available cauldron levels (1..3) so water is conserved accurately, and return clean plates via inventory `addItem` with natural ground drop overflow.
  - Check `protectionPort.canInteract(playerId, pos, ProtectionAction.WATER)` before modifying cauldron or plates.
  - Use localized `MessageKey` entries (`plate.washed` / `plate.washed-stack` or `plate.washed` with `{count}`) in `en-US.yml` and `es-ES.yml` (MiniMessage only), plus `Particle.SPLASH` and `entity.generic.splash` / `item.bucket.fill` sound.
- **Alternative Considered**: Crafting-table shapeless wash with water bucket. Rejected per design discussion in favor of direct world water/cauldron interaction.

### 5. Isolated `croppy-integrations:decorate` Adapter
- **Choice**: Add `mavenLocal()` to root `build.gradle.kts`, register `croppy-integrations:decorate` in `settings.gradle.kts` with `compileOnly("dev.decorate:decorate-api:0.6.0")`, and implement `DecorAteIntegration` (`CroppyIntegration`) + `CroppyDecorAteProfileSource` (`croppy:plate_clean`, `croppy:plate_dirty`, priority 620, `TOP_ONLY`, `UPRIGHT`, `FIXED`, scale `0.85`, `normalOffset = 0.0`, hitbox `0.68 x 0.20`) + `CroppyDisplayItemTransformer` (`croppy:<id>` -> `croppy:display/<id>` when `/assets/croppy/items/display/<id>.json` exists on classpath/pack).
- **Rationale**: Preserves strict modular isolation (zero DecorAte imports in `croppy-api`, `croppy-core`, or core `croppy-paper` gameplay classes), mirrors `worldguard`/`papi`/`vault` under `IntegrationManager`, and handles late plugin enable (`PluginEnableEvent` if needed or load-order `BEFORE` in `paper-plugin.yml`).
- **Asset Layout Note**: In `Brewery-ResourcePack_4.zip`, display textures sit at `textures/display/*.png` and `models/display/plate_dirty.json` has `fixed.translation: [0, 0, 0]`. When importing into `resourcepack/assets/croppy/`, relocate display textures to `textures/item/display/plate_*.png`, update `models/display/plate_*.json` texture keys to `croppy:item/display/plate_*` and `fixed.translation` to `[0, 8, 0]`, and also ensure `croppy-paper` packages or exposes `/assets/croppy/items/display/*.json` if `CroppyDisplayItemTransformer` checks classpath or `resourcepack/` directory.

## Risks / Trade-offs

- **[Risk] `decorate-api:0.6.0` is resolved from `mavenLocal()`** -> Document `mavenLocal()` in root `build.gradle.kts` and verify `./gradlew.bat test` passes offline; keep `DecorAteIntegration.isAvailable()` guarded with `PluginManager.isPluginEnabled("DecorAte")` + `Class.forName` so runtime never fails if DecorAte is absent.
- **[Risk] Server `plugins/Croppy/items/ingredients/fried_egg.yml` or `recipes/fried_egg.yml` already extracted on existing servers** -> `saveResourceIfNotExists` does not overwrite customized server configs; document in migration notes that existing deployments should refresh `fried_egg.yml` files or merge the new `croppy:plate_clean` input and `remainder`.
- **[Risk] `CroppyDisplayItemTransformer` classpath check vs external `resourcepack/` folder** -> In `Croppy`, the resource pack currently lives in `resourcepack/` at repo root (copied/mounted into `plugins/Croppy/resourcepack/`), not inside `croppy-paper/src/main/resources/assets/`. Rather than duplicating assets in two places, `CroppyDisplayItemTransformer` should check the registered display key set (or `Path` under `resourcepack/assets/croppy/items/display/`) injected at construction time, keeping unit tests trivial and avoiding stale classpath copies.
- **[Risk] Simultaneous duplicate profiles during transition with `Croppy-addons`** -> Pair deployment with `migrate-plates-to-croppy` in `Croppy-addons` so `addons/brewery` removes `brewery:plate_*` assets and DecorAte entries.
