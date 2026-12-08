# Design

## Context

See `proposal.md` for motivation and scope. Croppy already has:
- `ItemRegistry` and `ItemDefinition` (`croppy-api`) for declarative item definitions.
- `ItemMetadataContributor` (`croppy-api`) and `ItemFactory` (`croppy-paper`) providing `toStoredItem(ItemStack)` and `createBukkitItem(StoredItem)`.
- `SelectableTargetParser` and `CroppyTargetSelectors` (`croppy-paper`) for `@selector` parsing in Cloud 2.0 commands.
- `PaperMenuRenderer`, `PaperMenuHolder`, `PaperMenuListener`, and `ChatPromptService` (`croppy-paper`) for interactive inventory GUIs with chat input prompts.

Key constraints from the codebase:
- `croppy-api` MUST remain pure Java 21 with zero external dependencies (no Bukkit/Paper/Adventure).
- `ItemFactory.toStoredItem()` currently reads only `PersistentDataType.STRING` PDC tags, missing integer-typed stateful tags (`croppy:water_uses`, `croppy:water_level`, `croppy:durability`).
- `WateringCanService` manages watering can PDC tags and lore outside `ItemMetadataContributor`.
- Bukkit/Paper `ItemStack` and `Inventory` mutations MUST execute on the server main thread.

## Goals / Non-Goals

**Goals:**
- Provide a unified, extensible, state-preserving item update pipeline (`ItemUpdateService` + `PaperItemUpdateService`) that preserves runtime Croppy/addon state, vanilla enchantments/damage, and foreign third-party PDC entries.
- Extend `ItemMetadataContributor` in a 100% backwards-compatible way for typed PDC tags and declarative GUI editable fields.
- Unify core stateful items (watering cans, custom durability) as built-in contributors so no special-case update/edit hacks are needed.
- Deliver a safe, working-copy GUI item editor (`ItemEditorMenuController` + `ItemEditSession`) supporting both Croppy and vanilla items.
- Provide `/croppy item update` and `/croppy item edit` with full tab completion, localized feedback, and granular permissions.

**Non-Goals:**
- Updating items inside world containers (chests, barrels), crafting station storage, or offline player `.dat` files (deferred to a future phase).
- Implementing Brewery-specific editable field overrides inside the `Croppy-addons` repository as part of this change (the SPI is designed here so `Croppy-addons` can adopt it cleanly with zero breaking changes).

## Decisions

### 1. Typed PDC Abstraction (`PdcTagValue`) in `croppy-api`
- **Decision**: Introduce `PdcTagType` (`STRING`, `INTEGER`, `LONG`, `DOUBLE`, `FLOAT`, `BYTE`, `BOOLEAN`) and `PdcTagValue(PdcTagType type, Object value)` in `croppy-api`, with default methods `deserializeTypedMetadata(Key, Map<String, PdcTagValue>)` and `serializeTypedMetadata(StoredItem)` on `ItemMetadataContributor`.
- **Rationale**: Keeps `croppy-api` free of Bukkit's `PersistentDataType` while allowing contributors (such as watering cans and custom durability) to preserve exact numeric PDC types. Default implementations delegate to the existing `Map<String, String>` methods so existing addons like `BreweryItemMetadataContributor` continue working with zero code changes.
- **Alternative Considered**: Coercing all PDC tags to `STRING` and parsing back. Rejected because existing live items on servers already store `croppy:water_uses`, `croppy:water_level`, and `croppy:durability` as `PersistentDataType.INTEGER`, and existing listeners read them as `INTEGER`.

### 2. State-Preserving Update Pipeline & Foreign PDC Copy
- **Decision**: `PaperItemUpdateService.updateItemStack(ItemStack, ItemUpdateOptions)` executes a 5-stage pipeline on the main thread:
  1. Identify `croppy:item_id`. If absent -> `SKIPPED_NOT_CROPPY`. If not in `ItemRegistry` -> `SKIPPED_UNREGISTERED`.
  2. Snapshot runtime state: reconstruct `StoredItem` via `ItemFactory.toStoredItem(oldStack)` (capturing `croppy:quality` + all contributor typed/string metadata), capture vanilla enchantments and `Damageable` damage, and capture all foreign PDC keys (keys not in `croppy` static/managed keys and not emitted by matching contributors).
  3. Rebuild base `ItemStack` via `ItemFactory.createBukkitItem(storedItem)` using the latest `ItemDefinition` (material, display name, lore, `item_model`, `custom_model_data`, skull texture, `painting_variant`, consumables, max stack size, static YAML PDC, and re-rendered contributor metadata/lore/model/consumables).
  4. Re-apply preserved vanilla enchantments (using `addUnsafeEnchantment` so custom/unusual enchants survive material changes), apply vanilla damage if the new meta is `Damageable` (clamped to new max damage), and copy preserved foreign PDC entries onto the rebuilt stack's `PersistentDataContainer` preserving their original `PersistentDataType` (using `PersistentDataContainer` type-safe copy for all standard primitive/array/container types).
  5. Compare resulting stack against original (`equals`) to report `UPDATED` vs `UNCHANGED`.
- **Rationale**: Rebuilding from `createBukkitItem(storedItem)` guarantees that stale YAML PDC keys, outdated lore lines, changed materials, or old Paper Data Components (`FOOD`, `CONSUMABLE`, `ITEM_MODEL`) are cleanly refreshed, while explicitly restoring foreign PDC and vanilla state prevents data loss.
- **Alternative Considered**: Mutating the existing `ItemMeta` in place. Rejected because changing `Material`, removing obsolete YAML PDC entries, or clearing deprecated Data Components is error-prone in-place.

### 3. Unified Core Contributors (Watering Can & Custom Durability)
- **Decision**: Add `DurabilityMetadataContributor` (in `croppy-core`) and `WateringCanMetadataContributor` (in `croppy-paper`, delegating visual lore/tier rules to `WateringCanService`) registered into `ItemMetadataRegistry` during plugin startup.
- **Rationale**: Eliminates bespoke `if (wateringCan)` branches in `PaperItemUpdateService` and `ItemEditorMenuController`, and automatically exposes watering can uses and custom durability in the GUI editor's Addon/Core Data panel.

### 4. Working-Copy GUI Editor Architecture (`ItemEditSession` + `ItemEditorMenuController`)
- **Decision**: Represent each open editor as an `ItemEditSession` holding:
  - `UUID editorId`, `UUID targetPlayerId`, `InventorySlotRef slotRef` (resolving mainhand, offhand, armor, or numeric slot `0..40`),
  - `ItemStack originalSnapshot` (immutable clone taken on open),
  - `ItemStack workingCopy` (cloned and mutated on each edit),
  - `boolean overwriteConfirmPending` (reset whenever the working copy changes).
- **Sub-Menus**:
  - **Hub (54 slots)**: Live preview (slot 4), Display Name, Lore Editor, Visuals & Model, Amount/MaxStack, Croppy Core, Addon Data (dynamically populated from `EditableItemField`), Typed PDC Inspector, Vanilla Meta, plus bottom action bar: Sync/Update, Undo, Cancel, Save.
  - **Chat Input**: Extend `ChatPromptService` with a generic `startTextPrompt(Player, MessageKey, Consumer<String>, Runnable)` so editor prompts close the GUI, accept chat input (or `cancel`), and automatically reopen the editor screen on the main thread.
- **Conflict Safety**: On Save, if the target player is offline, notify and keep the session open (offering to cancel or keep editing). If the slot's current `ItemStack` no longer equals `originalSnapshot`, set `overwriteConfirmPending = true`, warn the admin, and require a second Save click to overwrite.

### 5. Target Selector & Item Selector Parsing
- **Decision**:
  - **Player target selector** (`CroppyTargetSelectors.playerSelectorParser` / `singlePlayerSelectorParser`): Supports `@a`, `@all` (all online players), `@s` (executing player), `@p` (nearest online player, or sender if player), `@r` (random online player), and online player name. Multi-player parser is used for `/croppy item update`; single-player parser (rejecting `@a`/`@all`) is used for `/croppy item edit`.
  - **Item filter selector** (`CroppyTargetSelectors.itemFilterParser`): Supports `namespace:id` (exact registered item key), `@all` (all Croppy items), `@hand` (only the main-hand slot), `@<category>` (matches `ItemDefinition.category()`, supporting both unqualified `@beverages` and qualified `@croppy:beverages`), and `@<namespace>` (matches `itemKey.namespace()`).
  - **Slot argument** (`inv_slot` in `/croppy item edit`): Optional string defaulting to `mainhand`; accepts `mainhand`, `offhand`, `helmet`, `chestplate`, `leggings`, `boots`, or integer `0..40`.

## Risks / Trade-offs

- **[Risk] Foreign PDC tag uses an exotic `PersistentDataType` (e.g., `TAG_CONTAINER_ARRAY` or `INT_ARRAY`)** → **Mitigation**: Copy foreign keys using Paper's `PersistentDataContainer.copyTo(target, false)` into a filtered temporary container or iterate over all standard `PersistentDataType` primitives/arrays/containers (`STRING`, `INTEGER`, `LONG`, `DOUBLE`, `FLOAT`, `SHORT`, `BYTE`, `BOOLEAN`, `BYTE_ARRAY`, `INTEGER_ARRAY`, `LONG_ARRAY`, `TAG_CONTAINER`, `LIST`) so no foreign data is dropped.
- **[Risk] Addon dynamically stores state in an external repository (e.g., Brewery `BatchRepository`)** → **Mitigation**: `ItemMetadataContributor.applyFieldEdit(StoredItem, String, Object)` lets the addon decide whether to mutate `StoredItem.properties()` or update/fork its repository entry, keeping Croppy decoupled from addon storage.
- **[Risk] Ambiguity between `@<category>` and `@<namespace>` in item selector** → **Mitigation**: Check registered category keys first, then registered item namespaces, and document/tab-complete both clearly (e.g., `@cat:<category>` or unambiguous `@<category>` / `@<namespace>` suggestions).
- **[Risk] Large player inventories on `@a @all` update** → **Mitigation**: Runs synchronously on the main thread as required by Bukkit API, scanning at most 41 slots per online player with O(1) `ItemRegistry` lookups; single-item exceptions are caught and logged per-slot so one malformed stack never aborts the batch.
