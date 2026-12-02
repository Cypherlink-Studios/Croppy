# Spec Delta: companion-resource-pack

## MODIFIED Requirements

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

## ADDED Requirements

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
