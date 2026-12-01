# Proposal

## Why

Serving plate assets (`plate_clean` and `plate_dirty`) currently reside in the Brewery addon (`Croppy-addons`) without item definitions, crafting recipes, or gameplay mechanics, and `Brewery-ResourcePack_4.zip` introduces an updated v4 visual design for `plate_dirty`. Because culinary dishes belong to Croppy's core ecosystem rather than beverage production, migrating and implementing reusable serving plates in Croppy enables a complete farm-to-table dishware cycle (`plate_clean` -> plated dish -> `plate_dirty` -> washed `plate_clean`) across core cooking stations and recipes.

## What Changes

- Add `croppy:plate_clean` and `croppy:plate_dirty` item definitions, textures, 2D item models, and 3D DecorAte display assets (incorporating the v4 `plate_dirty` textures and model) to Croppy's core resource pack and `croppy-paper` resources.
- Add a bundled carpet-style shaped crafting recipe (`croppy:plate_clean`) using 2 `minecraft:quartz_block` (`"QQ"`) yielding 3 clean plates.
- Update `croppy:fried_egg` (`recipes/fried_egg.yml` and `items/ingredients/fried_egg.yml`) so cooking requires `croppy:plate_clean` and eating returns `croppy:plate_dirty` via `consumable.remainder`.
- Implement right-click plate washing for `croppy:plate_dirty` on `WATER_CAULDRON` (decrementing 1 water level per wash), `WATER` sources, and waterlogged blocks, with splash particles, wash sound, spatial claim checks, and localized feedback (`en-US` / `es-ES`).
- Add an isolated optional DecorAte integration (`croppy-integrations:decorate` and lifecycle wiring in `croppy-paper`) so `croppy:plate_clean` and `croppy:plate_dirty` place on surfaces with calibrated 3D `croppy:display/*` models even when the Brewery addon is not installed.

## Capabilities

### New Capabilities
- `serving-plates`: Reusable serving plate items (`croppy:plate_clean`, `croppy:plate_dirty`), carpet-style quartz crafting, plated dish consumption remainder cycle (`croppy:fried_egg`), water/cauldron washing mechanics, and optional DecorAte 3D surface placement.

### Modified Capabilities
- `companion-resource-pack`: Include core `croppy:plate_clean` and v4 `croppy:plate_dirty` 2D item definitions/models/textures and 3D `display/` assets under `assets/croppy/`.

## Impact

- **Resource Pack (`resourcepack/assets/croppy/`)**: New `items/`, `items/display/`, `models/item/`, `models/display/`, `textures/item/`, and `textures/item/display/` files for `plate_clean` and `plate_dirty`.
- **Core Resources (`croppy-paper/src/main/resources/`)**: New `items/misc/plate_clean.yml`, `items/misc/plate_dirty.yml`, `crafting/misc/plate_clean.yml`, updated `recipes/fried_egg.yml`, `items/ingredients/fried_egg.yml`, `locales/en-US.yml`, `locales/es-ES.yml`, and `config.yml` (`integrations.decorate.enabled`).
- **Java Modules**:
  - `croppy-paper`: Default resource extraction updates in `CroppyPlugin`, new `PlateWashListener`, and wiring for optional DecorAte integration.
  - `croppy-integrations:decorate` (new submodule registered in `settings.gradle.kts`): Optional adapter compiling against `dev.decorate:decorate-api:0.6.0` (`mavenLocal()`) with `ProfileSource` and `DisplayItemTransformer` for `croppy:plate_clean` / `croppy:plate_dirty`.
- **Cross-Repo Coordination**: Paired with `migrate-plates-to-croppy` in `Croppy-addons` to remove duplicate `brewery:plate_*` assets and DecorAte profiles from `addons/brewery`.
