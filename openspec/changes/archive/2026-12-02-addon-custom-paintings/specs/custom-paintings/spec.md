# custom-paintings Specification

## Purpose

Provides declarative custom painting variant registration (`PAINTING_VARIANT`) for Croppy and its addons using Paper's bootstrap Registry API, supporting per-variant `placeable` tag control, companion resource pack textures, and targeted `minecraft:painting` item placement across Minecraft 1.21.4 through 1.21.11.

## ADDED Requirements

### Requirement: Custom Painting Definition Model and Validation
The system SHALL model each custom painting variant with a unique namespaced key (`id`), an asset texture identifier (`asset-id` / `asset_id`, defaulting to `id` when omitted), integer dimensions (`width` and `height`, each bounded inclusively between `1` and `16` blocks), optional `title` and `author` MiniMessage strings, and a configurable `placeable` boolean flag (defaulting to `false`).

#### Scenario: Parsing a valid custom painting definition
- **WHEN** a YAML file in `paintings/` defines `id: "vineyard_harvest"`, `width: 2`, `height: 2`, `asset-id: "winery:vineyard_harvest"`, `title: "<gold>Vineyard Harvest"`, `author: "<gray>Winery"`, and `placeable: true`
- **THEN** the parser produces an immutable painting definition with key `winery:vineyard_harvest`, asset key `winery:vineyard_harvest`, dimensions `2x2`, MiniMessage title/author metadata, and `placeable = true`

#### Scenario: Defaulting optional painting fields
- **WHEN** a painting YAML omits `asset-id`, `title`, `author`, and `placeable`
- **THEN** `asset-id` defaults to the painting's namespaced `id`, `title` and `author` default to empty/absent, and `placeable` defaults to `false`

#### Scenario: Rejecting out-of-range painting dimensions
- **WHEN** a painting YAML specifies `width: 0` or `height: 17`
- **THEN** validation fails with a descriptive `IllegalArgumentException` identifying the source file and invalid dimension bounds (`1..16`) without attempting registry registration

### Requirement: Bootstrap Painting Variant Registration
The system SHALL discover and validate custom painting definitions from host (`plugins/Croppy/paintings/`) and addon (`plugins/Croppy/addons/`) sources during Paper plugin bootstrap, registering valid entries into `RegistryKey.PAINTING_VARIANT` (supporting Paper 1.21.4–1.21.5 `freeze()` and Paper 1.21.6–1.21.11 `compose()`) without allowing malformed YAML or duplicate keys to crash server startup.

#### Scenario: Registering custom paintings during server bootstrap
- **WHEN** the server starts with valid painting YAML definitions in host or addon `paintings/` folders
- **THEN** `CroppyBootstrap` registers each variant in `RegistryKey.PAINTING_VARIANT` with its `assetId`, `width`, `height`, and optional MiniMessage-deserialized `title` and `author`, and makes the variants queryable via `RegistryAccess`

#### Scenario: Skipping invalid or duplicate painting entries safely during bootstrap
- **WHEN** a painting YAML file during bootstrap has invalid syntax, out-of-range dimensions, or a key colliding with an already-queued painting
- **THEN** the bootstrap scanner logs a diagnostic warning identifying the offending source and key, skips that entry, and completes registration for all remaining valid paintings without aborting server startup

### Requirement: Per-Variant Placeable Tag Configuration
The system SHALL honor each painting variant's `placeable` setting during bootstrap tag resolution by adding variants with `placeable: true` to `PaintingVariantTagKeys.PLACEABLE` (`#minecraft:placeable`) and excluding variants with `placeable: false`.

#### Scenario: Variant configured as placeable enters random vanilla placement pool
- **WHEN** a custom painting variant defines `placeable: true`
- **THEN** the bootstrap registers its typed key into `PaintingVariantTagKeys.PLACEABLE` so placing a regular vanilla painting item can randomly select it when wall space permits

#### Scenario: Variant configured as non-placeable stays excluded from random placement
- **WHEN** a custom painting variant defines `placeable: false` (or omits `placeable`)
- **THEN** the variant is registered in `RegistryKey.PAINTING_VARIANT` without adding it to `PaintingVariantTagKeys.PLACEABLE`, preventing random survival selection from standard vanilla paintings

### Requirement: Runtime Painting Registry Synchronization and Reload Diagnostics
The system SHALL populate `PaintingRegistry` during plugin enable from the variants committed at bootstrap and SHALL log a restart-required warning during `/croppy reload` whenever on-disk painting definitions differ from the bootstrap-committed set.

#### Scenario: Querying custom paintings at runtime
- **WHEN** Croppy completes `onEnable`
- **THEN** `PaintingRegistry` contains every painting variant registered during bootstrap and exposes them to commands, item placement, and addons

#### Scenario: Detecting modified painting definitions during runtime reload
- **WHEN** an administrator edits, adds, or removes a painting YAML file on disk and executes `/croppy reload`
- **THEN** the system preserves the active bootstrap-committed `PaintingRegistry` and logs a warning explaining that painting registry changes require a full server restart

### Requirement: Targeted Custom Painting Item Placement
The system SHALL allow `minecraft:painting` items carrying a configured custom painting variant identifier to place that exact painting variant onto a wall if space permits, canceling placement and notifying the player with a localized MiniMessage warning if the target wall cannot fit the variant's `width x height` dimensions.

#### Scenario: Placing a targeted custom painting item with sufficient wall space
- **WHEN** a player places an item stack of `minecraft:painting` bound to `winery:vineyard_harvest` (`2x2`) on a wall with at least `2x2` unobstructed space
- **THEN** the spawned `Painting` entity is assigned the `winery:vineyard_harvest` `Art` variant

#### Scenario: Canceling placement when wall space is insufficient
- **WHEN** a player attempts to place a `minecraft:painting` bound to a `2x2` custom variant on a `1x1` wall space
- **THEN** the placement is cancelled without consuming the item (or spawning a fallback vanilla painting), and the player receives a localized MiniMessage diagnostic message
