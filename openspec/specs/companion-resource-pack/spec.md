# companion-resource-pack Specification

## Purpose
Provides an official Minecraft Java 1.21.8 companion resource pack (pack_format 64) for Croppy, managing item model definitions, negative-space GUI fonts, spatial audio, and asset quality validation.

## Requirements

### Requirement: Cross-Version Pack Metadata
The companion resource pack SHALL declare bridge metadata in `pack.mcmeta` compatible with both pre-1.21.9 clients (`pack_format: 46` and `supported_formats: [46, 68]`) and 1.21.9 through 1.21.11 clients (`min_format: [46, 0]` and `max_format: [75, 0]`), covering Minecraft Java 1.21.4 through 1.21.11 without compatibility warnings.

#### Scenario: Validating pack format
- **WHEN** a Minecraft 1.21.4 through 1.21.11 client inspects `pack.mcmeta`
- **THEN** the client recognizes a compatible pack format within 46 through 75 without compatibility warnings

#### Scenario: Validating pack format on 1.21.4 through 1.21.8 clients
- **WHEN** a Minecraft 1.21.4 through 1.21.8 client inspects `pack.mcmeta`
- **THEN** the client evaluates `pack_format` and `supported_formats` (46 through 68) and loads the pack without compatibility warnings

#### Scenario: Validating pack format on 1.21.9 through 1.21.11 clients
- **WHEN** a Minecraft 1.21.9 through 1.21.11 client inspects `pack.mcmeta`
- **THEN** the client evaluates `min_format` (`[46, 0]`) and `max_format` (`[75, 0]`) and loads the pack without compatibility warnings

### Requirement: Namespaced Asset Hierarchy and Path Compliance
All resource pack assets SHALL be contained under `assets/<namespace>/`, where `<namespace>` is `croppy` or any registered addon namespace. Every directory and filename within the assets tree MUST strictly adhere to the lowercase regex `^[a-z0-9_.-]+$`.

#### Scenario: Auditing asset paths
- **WHEN** the asset directory tree is traversed across core and addon namespaces
- **THEN** all path segments contain only lowercase alphanumeric characters, dots, underscores, and dashes

#### Scenario: Supporting multi-namespace asset trees
- **WHEN** an addon declares namespace "winery" and provides assets in `assets/winery/`
- **THEN** the system validates paths under `assets/winery/` against regex `^[a-z0-9_.-]+$` without requiring assets to live under `assets/croppy/`

### Requirement: Modern Item Model Definitions
The resource pack SHALL declare custom item models inside `assets/croppy/items/<item>.json` utilizing modern dispatch trees (`minecraft:model`, `minecraft:select`, `minecraft:range_dispatch`), providing synchronized item definitions for neutral vanilla-tiered tools, crops, and workstations without orphaned, unreferenced, or non-neutral assets. Item models MUST NOT declare legacy `overrides` arrays in `models/item/`.

#### Scenario: Resolving item definition for custom items
- **WHEN** a player holds an item stack whose `item_model` component points to a registered item definition
- **THEN** the client resolves the model geometry via `assets/croppy/items/<item>.json` matching the valid item model target

#### Scenario: Validating model definitions for watering can tiers
- **WHEN** the resource pack compiles item definitions for watering cans
- **THEN** item models for native Minecraft material tiers (`wooden_can`, `copper_can`, `iron_can`, `golden_can`, `diamond_can`, `netherite_can`) SHALL exist under `assets/croppy/items/`

### Requirement: Negative-Space Unicode Font Providers
The resource pack SHALL define font providers in `assets/croppy/font/default.json` with a `space` provider declaring binary negative advances (`\uF801` through `\uF880`).

#### Scenario: Shifting inventory titles for borderless GUIs
- **WHEN** a menu title contains `\uF808` followed by a custom glyph
- **THEN** the rendered cursor shifts 8 pixels to the left to align with the inventory boundary

### Requirement: Automated Strict Quality Audit Gate
The companion resource pack SHALL pass the `audit_pack_1218.py` validation script with zero critical errors, guaranteeing strict JSON parsing compliance without trailing commas or unquoted keys.

#### Scenario: Running pre-commit asset audit
- **WHEN** `audit_pack_1218.py` evaluates the `resourcepack/` root
- **THEN** the script terminates with exit code 0 and zero critical errors

### Requirement: Normalized Model UV Bounds
The companion resource pack SHALL declare all element face UV coordinates in custom block and item models within the normalized bounds of 0.0 to 16.0 on both axes, preventing texture atlas oversampling and adjacent sprite bleeding across multi-block heights and non-square textures.

#### Scenario: Validating model face UV coordinates
- **WHEN** a custom block or item model JSON in `assets/croppy/models/` is evaluated
- **THEN** all UV coordinate values across every element face are greater than or equal to 0.0 and less than or equal to 16.0

#### Scenario: Rendering multi-block crop stages
- **WHEN** a 2-block crop model with a 16x32 texture renders in the world
- **THEN** the model samples the full vertical sprite within the normalized 0.0 to 16.0 UV range without bleeding into neighboring atlas textures

### Requirement: Automated Addon Asset Merging
The companion resource pack compiler SHALL discover `assets/` subdirectories inside enabled addons (overlaying any disk-extracted overrides in `plugins/Croppy/addons/<id>/assets/` on top of bundled JAR assets) and merge their models, textures, sounds, and language files into the compiled companion resource pack output file at `plugins/Croppy/exports/croppy-unified-pack.zip`, computing its SHA-1 checksum upon completion.

#### Scenario: Merging addon models and textures
- **WHEN** an addon containing `assets/custom/models/item/wand.json` is enabled
- **THEN** the compiled resource pack output includes `assets/custom/models/item/wand.json` alongside base Croppy assets

#### Scenario: Disk-extracted addon asset override precedence
- **WHEN** a JAR addon bundles `assets/custom/textures/item/wand.png` and an administrator provides an edited file at `plugins/Croppy/addons/<id>/assets/custom/textures/item/wand.png`
- **THEN** `ResourcePackMerger` copies the bundled JAR assets first and overlays the disk file so the compiled resource pack ships the administrator's customized asset.

#### Scenario: Addon asset cleanup on disable
- **WHEN** an addon is disabled or unloaded
- **THEN** its asset tree is excluded from subsequent resource pack builds without corrupting base Croppy assets

#### Scenario: Computing SHA-1 checksum
- **WHEN** the resource pack compilation finishes successfully
- **THEN** the system generates an exact 40-character hexadecimal SHA-1 digest matching the ZIP archive contents

### Requirement: Embedded Resource Pack HTTP Server
The system SHALL provide an embedded HTTP server using standard Java 21 runtime facilities (`jdk.httpserver`) that binds to a configurable host and port, serving the active unified resource pack archive over HTTP with proper `Content-Type: application/zip`, `Content-Length`, and `ETag` headers.

#### Scenario: Serving the compiled pack over HTTP
- **WHEN** a client performs an HTTP `GET` request to the configured pack endpoint
- **THEN** the server streams the resource pack ZIP archive with status 200, matching content length, and an ETag header corresponding to the SHA-1 checksum

#### Scenario: Graceful shutdown without thread leaks
- **WHEN** the plugin is disabled or reloaded
- **THEN** the embedded HTTP server terminates immediately, closing listening sockets and releasing executor threads

### Requirement: In-Game Resource Pack Dispatch and Delivery
The system SHALL support dispatching the compiled companion resource pack to connected players using Paper's resource pack delivery API, prompting players with a configurable MiniMessage prompt, and evaluating connected client protocol versions for compatibility with the 1.21.4+ `item_model` pack.

#### Scenario: Auto-sending pack on player join
- **WHEN** a player running Minecraft 1.21.4 through 1.21.11 joins the server (directly or via a protocol translator) and `resource-pack.delivery.auto-send-on-join` is enabled
- **THEN** the system automatically prompts the player to download the active resource pack URL with its SHA-1 hash

#### Scenario: Handling incompatible pre-1.21.4 client on join
- **WHEN** a player running a client version older than Minecraft 1.21.4 connects via a protocol translator
- **THEN** the system logs a diagnostic compatibility warning identifying the unsupported client protocol version without disrupting other connected players

#### Scenario: Logging resource pack status telemetry
- **WHEN** a player accepts, successfully downloads, or declines the resource pack prompt
- **THEN** the system captures the event telemetry and logs diagnostic status without interrupting player gameplay

### Requirement: Cross-Version Item Definition Schema Compatibility
The companion resource pack SHALL maintain strict JSON schema compatibility across Minecraft 1.21.4 through 1.21.11 clients in `assets/croppy/items/*.json`, omitting redundant `oversized_in_gui: false` fields and isolating `1.21.6+`-only properties when required by earlier clients.

#### Scenario: Loading item definitions on 1.21.4 and 1.21.5 clients
- **WHEN** a Minecraft 1.21.4 or 1.21.5 client parses `assets/croppy/items/*.json`
- **THEN** item definitions omit redundant `oversized_in_gui: false` fields and load without strict JSON parsing failures or missing model fallbacks

### Requirement: Neutral Starter Pack Assets and Vinery Isolation
The companion resource pack SHALL isolate viticulture and grape-specific assets (`plant/grape`, `purple_grapes`, `green_grapes`) into `.internal/resourcepack/` to maintain aesthetic neutrality, and SHALL supply dedicated textures and model geometries for all base starter-pack items (watering cans, fertilizers, tools, seeds, harvested produce, and miscellaneous culinary items) under `assets/croppy/models/item/` and `assets/croppy/textures/item/`.

#### Scenario: Isolating vinery assets from core pack
- **WHEN** the companion resource pack is inspected for theme neutrality
- **THEN** grape plant stages and grape item assets are relocated to `.internal/resourcepack/vinery/` and are absent from `resourcepack/assets/croppy/`

#### Scenario: Verifying dedicated custom assets for base items
- **WHEN** a client renders any registered base starter-pack item
- **THEN** the client resolves a custom pixel-art texture and model under `croppy:*` rather than falling back to vanilla hoes, sticks, or coal

### Requirement: Serving Plate Item and 3D Display Assets
The companion resource pack SHALL include 2D inventory item assets and 3D DecorAte display assets for `croppy:plate_clean` and v4 `croppy:plate_dirty` under `assets/croppy/` with atlas-compliant texture paths and strict JSON compliance across Minecraft 1.21.4 through 1.21.11.

#### Scenario: Resolving 2D plate item models in inventory
- **WHEN** a client renders `croppy:plate_clean` or `croppy:plate_dirty` in an inventory or hand
- **THEN** `assets/croppy/items/plate_clean.json` and `assets/croppy/items/plate_dirty.json` resolve to `assets/croppy/models/item/plate_*.json` and 16x16 `assets/croppy/textures/item/plate_*.png` (using the v4 `plate_dirty` texture)

#### Scenario: Resolving 3D plate display models for DecorAte
- **WHEN** a client renders `croppy:display/plate_clean` or `croppy:display/plate_dirty` on a world surface
- **THEN** `assets/croppy/items/display/plate_*.json` resolve to `assets/croppy/models/display/plate_*.json` (using the v4 38-element `plate_dirty` geometry with `display.fixed.translation: [0, 8, 0]`) and 64x64 `assets/croppy/textures/item/display/plate_*.png`

### Requirement: Hybrid Resource Pack Language Compilation
The companion resource pack build pipeline (`/croppy pack build`) SHALL compile active core (`croppy`) and enabled addon message catalog entries into strict Minecraft JSON language files at `assets/<namespace>/lang/<mc_locale>.json` whenever `locale.item-mode` is set to `HYBRID_RESOURCE_PACK`.

#### Scenario: Compiling core and addon locales to Minecraft lang JSON
- **WHEN** `locale.item-mode` is `HYBRID_RESOURCE_PACK`, core and an enabled addon (`namespace: croppy_cuisine`) provide `en-US` and `es-ES` catalogs, and `/croppy pack build` executes
- **THEN** the compiler generates valid UTF-8 JSON files `assets/croppy/lang/en_us.json`, `assets/croppy/lang/es_es.json`, `assets/croppy_cuisine/lang/en_us.json`, and `assets/croppy_cuisine/lang/es_es.json` containing plain-text entries keyed as `<namespace>.<key>` (with indexed `.0`, `.1` suffixes for multi-line lore).

#### Scenario: Preserving valid asset path compliance for generated lang files
- **WHEN** language files are compiled into `assets/<namespace>/lang/`
- **THEN** every generated path segment strictly complies with lowercase `^[a-z0-9_.-]+$` and passes strict JSON validation without trailing commas or raw MiniMessage tags in client-rendered values.

#### Scenario: Skipping lang compilation in SERVER_DEFAULT mode
- **WHEN** `locale.item-mode` is `SERVER_DEFAULT` and `/croppy pack build` executes
- **THEN** the compiler skips generating synthetic `lang/*.json` files while continuing to merge any explicit addon `assets/` normally.

### Requirement: Custom Painting Texture Merging and Validation
The companion resource pack pipeline SHALL merge painting textures located at `assets/<namespace>/textures/painting/<asset_id>.png` from host and addon asset sources into the compiled unified pack, and SHALL emit diagnostic warnings during pack compilation when a registered custom painting variant's `assetId` lacks a corresponding texture file in the merged pack.

#### Scenario: Merging addon painting textures into unified pack
- **WHEN** an enabled addon provides `assets/winery/textures/painting/vineyard_harvest.png` and `/croppy pack build` (or startup pack build) executes
- **THEN** the compiled pack ZIP contains `assets/winery/textures/painting/vineyard_harvest.png` matching the painting variant's `assetId` (`winery:vineyard_harvest`)

#### Scenario: Reporting missing painting texture during pack build
- **WHEN** `PaintingRegistry` contains a registered painting with `assetId: "winery:missing_art"` and neither the base pack nor any enabled addon provides `assets/winery/textures/painting/missing_art.png`
- **THEN** the resource pack service logs a clear diagnostic warning naming the painting key and expected texture path without aborting pack compilation

### Requirement: Glyph Font Compilation and Texture Validation
The companion resource pack build pipeline (`/croppy pack build` and startup builds) SHALL compile active core and addon `GlyphRegistry` definitions into `assets/croppy/font/glyphs.json` via `GlyphFontCompiler`, merge the generated font into the unified pack ZIP, and emit diagnostic warnings naming the glyph key and expected texture path whenever a registered glyph's PNG texture is missing from the compiled ZIP.

#### Scenario: Compiling glyph font into unified pack ZIP
- **WHEN** `GlyphRegistry` contains registered glyphs and `PaperResourcePackService.buildPackAsync()` executes
- **THEN** the compiled pack ZIP contains valid strict JSON at `assets/croppy/font/glyphs.json` declaring the `space` shift provider and every registered glyph's `bitmap` provider

#### Scenario: Warning on missing glyph PNG texture during pack build
- **WHEN** `GlyphRegistry` contains `croppy:guide/missing` pointing to texture `croppy:gui/guides/missing` and `assets/croppy/textures/gui/guides/missing.png` is absent from the merged ZIP
- **THEN** the resource pack service logs a clear diagnostic warning naming `croppy:guide/missing` and `assets/croppy/textures/gui/guides/missing.png` without aborting pack compilation

### Requirement: Per-Player Resource Pack Load Status Tracking
The resource pack service SHALL track which online players have successfully loaded the companion resource pack via `PlayerResourcePackStatusEvent` and expose `ResourcePackService.hasLoadedPack(UUID)`, clearing player state on decline, download failure, or disconnect.

#### Scenario: Recording successful resource pack load
- **WHEN** a player fires `PlayerResourcePackStatusEvent` with status `SUCCESSFULLY_LOADED`
- **THEN** `ResourcePackService.hasLoadedPack(player.getUniqueId())` returns `true`

#### Scenario: Clearing resource pack state on decline, failure, or quit
- **WHEN** a player declines or fails to load the resource pack, or disconnects (`PlayerQuitEvent`)
- **THEN** `ResourcePackService.hasLoadedPack(player.getUniqueId())` returns `false` and no stale UUID entries are retained

### Requirement: Custom Sound Manifest Validation and Pack Availability Tracking
The companion resource pack build pipeline (`/croppy pack build` and startup builds) SHALL inspect every `assets/<namespace>/sounds.json` file inside the compiled unified pack ZIP, verify that each referenced `.ogg` sound file exists at `assets/<namespace>/sounds/<path>.ogg`, emit diagnostic warnings naming the sound event key and missing `.ogg` path without aborting compilation, and expose the set of valid available sound keys via `ResourcePackService.hasAvailableSound(Key)`.

#### Scenario: Indexing valid custom sound events from compiled pack ZIP
- **WHEN** the compiled unified pack ZIP contains `assets/croppy/sounds.json` declaring event `"station.skillet.sizzle"` referencing `"croppy:station/skillet/sizzle"` and `assets/croppy/sounds/station/skillet/sizzle.ogg` exists in the ZIP
- **THEN** `ResourcePackService.hasAvailableSound(Key.of("croppy", "station.skillet.sizzle"))` returns `true`

#### Scenario: Warning on missing OGG file and excluding broken sound from availability index
- **WHEN** `assets/croppy/sounds.json` declares event `"station.cooking_pot.boil"` referencing `"croppy:station/cooking_pot/boil"` and `assets/croppy/sounds/station/cooking_pot/boil.ogg` is absent from the compiled ZIP
- **THEN** `PaperResourcePackService` logs a clear diagnostic warning naming `croppy:station.cooking_pot.boil` and `assets/croppy/sounds/station/cooking_pot/boil.ogg` without failing pack compilation, and `hasAvailableSound(Key.of("croppy", "station.cooking_pot.boil"))` returns `false`

#### Scenario: Supporting addon namespaces in sounds.json validation
- **WHEN** an enabled addon with namespace `croppy_cuisine` provides `assets/croppy_cuisine/sounds.json` and matching `.ogg` files under `assets/croppy_cuisine/sounds/`
- **THEN** the compiled ZIP includes both files and `ResourcePackService.hasAvailableSound(Key.of("croppy_cuisine", "<event>"))` returns `true`

#### Scenario: Reporting zero available custom sounds when no sounds.json exists
- **WHEN** the compiled unified pack ZIP contains no `sounds.json` files (e.g., before custom `.ogg` assets are bundled)
- **THEN** pack compilation succeeds cleanly with zero errors and `ResourcePackService.hasAvailableSound(...)` returns `false` for custom keys so `AUTO` mode falls back to vanilla sounds

### Requirement: Build-Time Vanilla Icon Extraction for Preview Synthesis
The `croppy-paper` Gradle build SHALL extract vanilla Minecraft item and block 16×16 PNG textures from the cached official Mojang client JAR into internal `vanilla_icons/` plugin resources without committing Mojang assets to version control.

#### Scenario: Extracting vanilla icons during Gradle build
- **WHEN** `croppy-paper` runs its build-time vanilla icon extraction task with the Minecraft 1.21.8 client JAR available in the Gradle cache or via Piston Meta
- **THEN** required vanilla `item/*.png` and `block/*.png` textures are packaged under `vanilla_icons/` inside the `croppy-paper` JAR without being committed to Git or copied loosely into the exported resource pack

### Requirement: Automatic 3x3 Crafting Preview Glyph Generation
During companion resource pack assembly, the system SHALL composite a 3×3 crafting grid preview PNG (9 input slots, arrow, and output slot) for every shaped and shapeless recipe registered in `CraftingRecipeRegistry` across core and addons, write it to `assets/croppy/textures/font/craft_preview/<ns>/<recipe_id>.png`, and register its `GlyphDefinition` into `GlyphRegistry` before `GlyphFontCompiler` runs.

#### Scenario: Compositing a shaped recipe with mixed vanilla and custom items
- **WHEN** `CraftingPreviewGlyphGenerator` processes a shaped recipe containing both `minecraft:*` ingredients and `croppy:*` / addon custom items
- **THEN** the generator stamps each custom texture from the merged resource pack and each vanilla texture from `vanilla_icons/` into its 3×3 slot plus the result slot, emits a valid PNG under `assets/croppy/textures/font/craft_preview/`, and registers `<ns>:craft_preview/<recipe_id>` in `GlyphRegistry`

#### Scenario: Handling Bukkit tag ingredients and missing textures safely
- **WHEN** a recipe references a material tag (such as `#minecraft:planks`) or an ingredient whose PNG texture cannot be resolved
- **THEN** the generator resolves a deterministic representative icon for known tags or draws a safe placeholder icon without failing resource pack compilation

#### Scenario: Generating previews automatically for addon crafting recipes
- **WHEN** an addon registers crafting recipes in `CraftingRecipeRegistry` and provides its item PNGs in its addon resource pack assets
- **THEN** `CraftingPreviewGlyphGenerator` generates `assets/croppy/textures/font/craft_preview/<addon_ns>/<recipe_id>.png` and registers `<addon_ns>:craft_preview/<recipe_id>` automatically during resource pack build

### Requirement: Automatic Inline Item and 3D Station Icon Glyph Generation
During companion resource pack assembly, `ItemIconGlyphGenerator` SHALL resolve a 16×16 PNG (flat 2D sprite or 3D isometric Blockbench render via `PreviewIconResolver`) for every registered item in `ItemRegistry` across core and addons, emit `assets/croppy/textures/font/item_icon/<ns>/<id>.png`, and register both inline (`height: 10`, `ascent: 8`) and large (`height: 16`, `ascent: 12`) `GlyphDefinition`s into `GlyphRegistry` prior to `GlyphFontCompiler`.

#### Scenario: Generating inline and large icon glyphs for 2D items and 3D stations
- **WHEN** `ItemIconGlyphGenerator` runs against an `ItemRegistry` containing a 2D item (`croppy:wooden_can`) and a 3D Blockbench station (`croppy:cooking_pot`)
- **THEN** one 16×16 PNG per item is written under `assets/croppy/textures/font/item_icon/croppy/`, both `item_icon/*` and `item_icon_lg/*` glyphs register in `GlyphRegistry` referencing that shared PNG, and `GlyphFontCompiler` includes them in `assets/croppy/font/glyphs.json`

#### Scenario: Clearing stale auto-generated item icons on rebuild
- **WHEN** `ItemIconGlyphGenerator` runs again after an item is removed from `ItemRegistry`
- **THEN** stale `item_icon/*` and `item_icon_lg/*` entries are unregistered before current items are registered
