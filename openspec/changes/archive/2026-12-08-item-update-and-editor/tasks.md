# Tasks

## 1. Pure-Java API Contracts (`croppy-api`)

- [x] 1.1 Add `PdcTagType`, `PdcTagValue`, `EditableFieldType`, and `EditableItemField` records/enums in `croppy-api` with parameter validation and unit tests verifying type/value invariants (`./gradlew.bat :croppy-api:test`).
- [x] 1.2 Extend `ItemMetadataContributor` with backwards-compatible default methods (`deserializeTypedMetadata`, `serializeTypedMetadata`, `getEditableFields`, `applyFieldEdit`) and verify legacy string-only contributors remain source- and binary-compatible (`./gradlew.bat :croppy-api:test`).
- [x] 1.3 Add `ItemUpdateOptions`, `ItemUpdateStatus`, `ItemUpdateResult`, and `ItemUpdateService` port contracts in `croppy-api` with unit tests covering result aggregation and immutability (`./gradlew.bat :croppy-api:test`).

## 2. Core & Built-In Stateful Metadata Contributors

- [x] 2.1 Implement `DurabilityMetadataContributor` in `croppy-core` handling `croppy:durability` as a typed `INTEGER` PDC tag with an editable field descriptor, and add JUnit 5 tests verifying round-trip serialization and edits (`./gradlew.bat :croppy-core:test`).
- [x] 2.2 Implement `WateringCanMetadataContributor` in `croppy-paper` bridging `WateringCanService` (`croppy:watering_can_tier`, `croppy:water_uses`, `croppy:water_level`, water-level lore, editable water uses) and register both core contributors during plugin startup; verify round-trip preservation via unit tests (`./gradlew.bat :croppy-paper:test`).
- [x] 2.3 Extend `ItemFactory.toStoredItem` and `ItemFactory.applyStoredMetadataToMeta` to read/write typed PDC tags (`PdcTagValue`) for contributors while keeping string-only contributor compatibility, verified by `ItemFactory` unit tests (`./gradlew.bat :croppy-paper:test`).

## 3. State-Preserving Item Update Engine (`croppy-paper`)

- [x] 3.1 Implement `PaperItemUpdateService` executing the 5-stage update pipeline (definition lookup, runtime/contributor snapshot, `ItemFactory.createBukkitItem` rebuild, vanilla enchant/damage + foreign typed PDC preservation, change detection) and skipping vanilla/unregistered items safely.
- [x] 3.2 Add comprehensive unit tests for `PaperItemUpdateService` covering YAML definition changes, material changes, quality scaling, contributor runtime preservation (including simulated Brewery batch tags, watering cans, and custom durability), vanilla enchantments/damage, foreign typed PDC retention, and orphaned items (`./gradlew.bat :croppy-paper:test`).

## 4. Target Selectors, Commands, Permissions & Localization (`croppy-paper`)

- [x] 4.1 Add player target selector parsers (`@a`, `@all`, `@p`, `@s`, `@r`, online player name — multi-target and single-target variants), item filter selector parser (`namespace:id`, `@all`, `@hand`, `@<category>`, `@<namespace>`), and inventory slot resolver (`mainhand`, `offhand`, `helmet`, `chestplate`, `leggings`, `boots`, `0..40`) in `CroppyTargetSelectors` with unit tests (`./gradlew.bat :croppy-paper:test`).
- [x] 4.2 Register `/croppy item update <target> <itemSelector> [--silent]` and `/croppy item edit <target> [inv_slot]` in `CroppyCommands` with permissions `croppy.admin.item.update` and `croppy.admin.item.edit` in `plugin.yml` (children of `croppy.admin`), full inventory scanning, and localized `en-US.yml` / `es-ES.yml` messages; verify with command unit tests (`./gradlew.bat :croppy-paper:test`).

## 5. Interactive Working-Copy GUI Item Editor (`croppy-paper`)

- [x] 5.1 Extend `ChatPromptService` with generic localized text/value prompt support that cleanly restores the editor GUI on input or cancellation, verified by `ChatPromptService` unit tests (`./gradlew.bat :croppy-paper:test`).
- [x] 5.2 Implement `ItemEditSession` (working copy, original snapshot, undo/reset, target player online check, slot conflict detection with two-click overwrite confirmation) and unit tests covering save, discard, undo, offline target, and slot-conflict flows (`./gradlew.bat :croppy-paper:test`).
- [x] 5.3 Implement `ItemEditorMenuController` and sub-editors (Hub with live preview, Display Name, Lore Editor, Visuals & Model, Amount/MaxStack, Croppy Core, dynamic Addon Data from `EditableItemField`, Typed PDC Inspector, Vanilla Meta, and in-editor Sync/Update) supporting both Croppy and vanilla items, wired into `PaperMenuListener` and `CroppyPlugin`; verify controller/session behavior with unit tests (`./gradlew.bat :croppy-paper:test`).

## 6. Integration Verification & Documentation

- [x] 6.1 Run full Gradle verification (`./gradlew.bat test`) and OpenSpec validation (`openspec validate --all`) to confirm zero test failures and valid specs.
- [x] 6.2 Update `docs/en/commands-and-permissions.md`, `docs/es/commands-and-permissions.md`, `docs/en/items-and-tools.md`, and `docs/es/items-and-tools.md` documenting `/croppy item update`, `/croppy item edit`, selectors, permissions, and preservation behavior.
