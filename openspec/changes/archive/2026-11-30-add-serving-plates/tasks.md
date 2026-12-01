# Tasks

## 1. Companion Resource Pack Assets

- [x] 1.1 Copy `plate_clean` 2D and 3D assets (`items/plate_clean.json`, `items/display/plate_clean.json`, `models/item/plate_clean.json`, `models/display/plate_clean.json`, `textures/item/plate_clean.png`, `textures/item/display/plate_clean.png`) into `resourcepack/assets/croppy/` with `croppy:` texture references and `display.fixed.translation: [0, 8, 0]`, and verify strict JSON syntax and lowercase paths.
- [x] 1.2 Import v4 `plate_dirty` textures and 38-element 3D model from `Brewery-ResourcePack_4.zip` into `resourcepack/assets/croppy/` (`items/plate_dirty.json`, `items/display/plate_dirty.json`, `models/item/plate_dirty.json`, `models/display/plate_dirty.json` with `croppy:item/display/plate_dirty` texture and `display.fixed.translation: [0, 8, 0]`, `textures/item/plate_dirty.png`, `textures/item/display/plate_dirty.png`), and verify strict JSON parsing and normalized UV bounds (`0.0` to `16.0`).

## 2. Plate Items, Crafting, and Plated Fried Egg Cycle

- [x] 2.1 Add `croppy-paper/src/main/resources/items/misc/plate_clean.yml` and `items/misc/plate_dirty.yml` (`category: "misc"`, `item-model: "croppy:plate_clean"` / `"croppy:plate_dirty"`), wire default extraction in `CroppyPlugin`, and verify loading via unit tests in `YamlItemLoader` / `ItemFactoryTest`.
- [x] 2.2 Add carpet-style shaped recipe `croppy-paper/src/main/resources/crafting/misc/plate_clean.yml` (`shape: ["QQ"]`, `Q: "minecraft:quartz_block"`, `result: { item: "croppy:plate_clean", amount: 3 }`), wire extraction in `CroppyPlugin`, and verify parsing and registration in `YamlCraftingRecipeLoaderTest` / `PaperCraftingRecipeServiceTest`.
- [x] 2.3 Update `croppy-paper/src/main/resources/recipes/fried_egg.yml` to require `croppy:plate_clean` alongside `minecraft:egg`, update `items/ingredients/fried_egg.yml` with `consumable.remainder: "croppy:plate_dirty"`, and verify recipe loading and remainder resolution in `CroppyConsumptionTest`.

## 3. Water & Cauldron Plate Washing Mechanics

- [x] 3.1 Extract shared water-source detection/raytracing (`WaterSourceResolver`) for `WATER`, `WATER_CAULDRON`, and `Waterlogged` blocks so `WateringListener` and plate washing reuse identical logic, and verify existing `WateringListenerTest` cases pass.
- [x] 3.2 Implement `PlateWashListener` in `croppy-paper`, wire it in `CroppyPlugin`, and add MiniMessage locale keys (`plate.washed`) in `locales/en-US.yml` and `locales/es-ES.yml`, verifying single-plate vs sneak-stack washing, `WATER_CAULDRON` level decrement/emptying, `ProtectionAction.WATER` denial, splash particles, and sound in unit tests.

## 4. Optional DecorAte 3D Plate Integration

- [x] 4.1 Add `mavenLocal()` to root `build.gradle.kts`, register `:croppy-integrations:decorate` in `settings.gradle.kts` with `compileOnly("dev.decorate:decorate-api:0.6.0")`, and add `integrations.decorate.enabled: true` to `croppy-paper/src/main/resources/config.yml` and `PluginConfig`.
- [x] 4.2 Implement `DecorAteIntegration`, `CroppyDecorAteProfileSource` (`croppy:plate_clean` and `croppy:plate_dirty`, scale `0.85`, upright, `normalOffset = 0.0`, hitbox `0.68 x 0.20`), and `CroppyDisplayItemTransformer` (`croppy:<id>` -> `croppy:display/<id>`), wire into `CroppyPlugin` (`IntegrationManager`), and add JUnit 5 tests verifying profile matching, display key resolution, and safe no-op behavior when DecorAte is absent.

## 5. Cross-Module & OpenSpec Verification

- [x] 5.1 Run `.\gradlew.bat test` across all Croppy modules and `openspec validate --all`, confirming zero test failures and zero OpenSpec validation errors.
