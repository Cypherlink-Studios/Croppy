# item-registry Specification

## Purpose
Provides a centralized, categorized custom item registry with declarative YAML definitions, standardized namespaced PersistentDataContainer tagging, and item generation services.

## Requirements

### Requirement: Declarative Item Definition Schema
The system SHALL represent custom items using an immutable `ItemDefinition` identified by a namespaced `Key`, belonging to a category, specifying Minecraft material, optional custom model data integer, optional native item model `Key`, optional skull texture string, MiniMessage display name, lore lines, custom PersistentDataContainer (PDC) metadata key-value pairs, and optional `ConsumableProperties` (food, consumption behavior, and effect entries).

#### Scenario: Parse valid item configuration from YAML
- **WHEN** an item YAML definition is loaded from `items/<category>/<item_id>.yml`
- **THEN** the system parses the item into an `ItemDefinition` with its category, material, display name, lore, and custom PDC mappings

#### Scenario: Parse native item model key from YAML
- **WHEN** an item YAML definition specifies `item-model` or `item_model` (e.g., `croppy:copper_can` or `croppy:item/copper_can`)
- **THEN** the system parses the value into a namespaced `Key` stored in `ItemDefinition#itemModel()`

#### Scenario: Parse custom skull texture from YAML
- **WHEN** an item YAML definition specifies `texture: "<base64_or_url>"` or `skull-texture: "<base64_or_url>"`
- **THEN** the system stores the texture string in `ItemDefinition#skullTexture()`

#### Scenario: Parse optional consumable properties from YAML
- **WHEN** an item YAML definition specifies `food` (or `nutrition`), `consumable`, or `effects` sections
- **THEN** the system parses them into `ItemDefinition#consumableProperties()`, returning empty when omitted

#### Scenario: Reject item definition with invalid or missing material
- **WHEN** an item YAML definition specifies an invalid or null Minecraft material
- **THEN** the system logs a descriptive validation warning and rejects the definition from the registry

### Requirement: Categorized In-Memory Item Registry
The system SHALL maintain a thread-safe registry of item definitions, allowing items to be registered, retrieved by unique Key, and queried or listed by category.

#### Scenario: Retrieve item definition by namespaced key
- **WHEN** an item definition is queried with its unique Key
- **THEN** the system returns an `Optional` containing the `ItemDefinition` if present, or empty if absent

#### Scenario: Query all items within a category
- **WHEN** items are requested for a specific category (e.g., `seeds`, `fertilizers`, `watering_cans`, `tools`)
- **THEN** the system returns an unmodifiable collection of all definitions belonging to that category

### Requirement: Standardized Persistent Data Container Tagging
The system SHALL tag every custom item stack created from an `ItemDefinition` with PersistentDataContainer keys `croppy:item_id` (String representation of the Key), `croppy:category` (String name of the category), and all defined custom PDC entries.

#### Scenario: Generate item stack with standardized tags
- **WHEN** an `ItemStack` is produced from an `ItemDefinition`
- **THEN** its `ItemMeta` PDC contains `croppy:item_id` equal to the definition key and `croppy:category` equal to its category

#### Scenario: Identify custom item from ItemStack
- **WHEN** an `ItemStack` is inspected by an item service or listener
- **THEN** the system determines its item definition key and category by reading the PDC tags `croppy:item_id` and `croppy:category`

### Requirement: Native Item Model Application
The system SHALL set the native `item_model` Data Component on the item stack's `ItemMeta` whenever an `ItemDefinition` specifies an `itemModel` key, while preserving `custom_model_data` if also defined.

#### Scenario: Apply native item model to ItemStack
- **WHEN** an `ItemStack` is constructed from an `ItemDefinition` with an `itemModel` key
- **THEN** the resulting `ItemMeta` has its item model set to the corresponding Bukkit `NamespacedKey`

#### Scenario: Coexistence with custom model data
- **WHEN** an `ItemDefinition` defines both `customModelData` and `itemModel`
- **THEN** the resulting `ItemMeta` sets both `custom_model_data` and the native item model without conflict

### Requirement: Custom Head Texture Application
The system SHALL apply custom skin textures to `player_head` items and placed skull blocks when an `ItemDefinition` specifies a base64 texture string or Mojang texture URL.

#### Scenario: Apply base64 texture to player head item
- **WHEN** an `ItemStack` is constructed for an item definition specifying `material: "minecraft:player_head"` and a base64 texture string
- **THEN** its `SkullMeta` receives a `PlayerProfile` containing the decoded texture property with a deterministic UUID

#### Scenario: Apply Mojang texture URL to player head item
- **WHEN** an `ItemStack` is constructed for an item definition specifying a Mojang texture URL (`http://textures.minecraft.net/texture/...`)
- **THEN** the system encodes the URL into a valid skin texture payload and sets the corresponding `PlayerProfile` on the `SkullMeta`

#### Scenario: Synchronize head texture to in-world skull block
- **WHEN** a custom station with a player head base block is placed in the world
- **THEN** the target block's `Skull` tile state is updated with the definition's texture `PlayerProfile`

### Requirement: Item Category Registry Port
The system SHALL provide an extensible `ItemCategoryRegistry` port in `croppy-api` implemented by `DefaultItemCategoryRegistry` in `croppy-core`, maintaining categorized metadata including category key, display icon material, optional native item model, display name, and sorting priority.

#### Scenario: Lookup registered item category
- **WHEN** querying the category registry with a registered category key
- **THEN** the system returns the corresponding `ItemCategory` instance containing its icon, display name, and priority.

#### Scenario: Default category initialization
- **WHEN** the item registry subsystem initializes
- **THEN** default categories (`all`, `seeds`, `fertilizers`, `watering_cans`, `tools`, `ingredients`, `stations`, `misc`) are registered with configured icons and localized display names.

#### Scenario: Register custom addon category
- **WHEN** an addon registers a custom item category via `ItemCategoryRegistry`
- **THEN** the category is added to the registry and made available for catalog navigation and tab filtering.

### Requirement: Complete Starter Pack Model Binding
The system SHALL ensure every bundled starter-pack item definition in `items/` declares an explicit, valid `item-model` or `item_model` key corresponding to a dedicated native model definition in the companion resource pack, avoiding unconfigured fallback materials.

#### Scenario: Verify item model binding across starter pack
- **WHEN** all bundled starter-pack YAML item definitions are parsed and registered by `ItemRegistry`
- **THEN** every item definition (including fertilizers, seeds, produce, tools, and watering cans) possesses a non-null `itemModel` key targeting a valid `croppy:*` model definition

#### Scenario: Support green and purple grape disambiguation
- **WHEN** the item registry loads fruit ingredients
- **THEN** `croppy:green_grapes` and `croppy:purple_grapes` are registered as independent item definitions with their respective item models

### Requirement: Native Consumable Data Component Application
The system SHALL apply Paper native `FOOD`, `CONSUMABLE` (with empty vanilla consume-effects), `USE_REMAINDER`, and `USE_COOLDOWN` Data Components when constructing an `ItemStack` from an `ItemDefinition` (or `StoredItem` with quality) that declares consumable properties.

#### Scenario: Materialize custom drink on non-food base material
- **WHEN** an `ItemStack` is created for an item with `material: "POTION"`, `food` nutrition, `animation: "DRINK"`, `consume-seconds: 0.8`, and `remainder: "minecraft:glass_bottle"`
- **THEN** the resulting item carries native `FOOD`, `CONSUMABLE` (0.8s DRINK animation with empty native consume-effects), and `USE_REMAINDER` components

#### Scenario: Apply deterministic Data Components for item stacking
- **WHEN** two `ItemStack` instances are created from the same `ItemDefinition` and identical `StoredItem` quality
- **THEN** both stacks receive identical Data Components and remain stackable up to the material stack limit

### Requirement: Optional Consumable Auto-Lore Formatting
The system SHALL optionally append localized nutrition and effect summary lore lines when `consumables.auto-lore` is enabled in configuration, preserving manual YAML lore when disabled.

#### Scenario: Preserve manual lore when auto-lore is disabled
- **WHEN** `consumables.auto-lore` is false and an item defines custom lore and `food` attributes
- **THEN** the constructed `ItemStack` displays only the declared YAML lore and metadata contributor lines

### Requirement: Dynamic Consumable Properties via Metadata Contributors
The system SHALL allow registered `ItemMetadataContributor` implementations to optionally resolve `ConsumableProperties` for a `StoredItem`, applying native `FOOD`, `CONSUMABLE` (with empty vanilla consume-effects), `USE_REMAINDER`, and `USE_COOLDOWN` Data Components during item stack construction while overriding or supplementing static item definition defaults.

#### Scenario: Materialize dynamic consumable components for stateful StoredItem
- **WHEN** `ItemFactory` builds an `ItemStack` from a `StoredItem` whose base `ItemDefinition` omits `consumable` attributes, and a supporting `ItemMetadataContributor` returns `ConsumableProperties`
- **THEN** the constructed `ItemStack` receives native `FOOD`, `CONSUMABLE`, `USE_REMAINDER`, and `USE_COOLDOWN` Data Components derived from the contributor's `ConsumableProperties` and the `StoredItem` quality

#### Scenario: Empty container without contributor metadata remains non-consumable
- **WHEN** `ItemFactory` builds an `ItemStack` from an `ItemDefinition` or `StoredItem` with a non-consumable base material and no supporting contributor returns `ConsumableProperties`
- **THEN** the constructed `ItemStack` receives no `FOOD` or `CONSUMABLE` Data Components

#### Scenario: Preserve fallback to static ItemDefinition consumable properties
- **WHEN** `ItemFactory` builds an `ItemStack` from a `StoredItem` whose `ItemDefinition` declares static `ConsumableProperties` and no contributor returns an override
- **THEN** the constructed `ItemStack` retains the static `ItemDefinition` consumable Data Components scaled by `StoredItem` quality

### Requirement: Dynamic Max Stack Size via Metadata Contributors
The system SHALL allow registered `ItemMetadataContributor` implementations to optionally resolve a dynamic max stack size for a `StoredItem`, applying Paper's `MAX_STACK_SIZE` Data Component (clamped between `1` and `99`) during item stack construction when provided.

#### Scenario: Enforce non-stackable state on filled stateful container
- **WHEN** `ItemFactory` builds an `ItemStack` from a `StoredItem` whose base material normally stacks to `64` and a supporting `ItemMetadataContributor` returns `Optional.of(1)` from `resolveMaxStackSize`
- **THEN** the constructed `ItemStack` receives `MAX_STACK_SIZE` equal to `1`

#### Scenario: Preserve default stack size when contributor returns empty
- **WHEN** `ItemFactory` builds an `ItemStack` from a `StoredItem` and no supporting `ItemMetadataContributor` returns a max stack size override
- **THEN** the constructed `ItemStack` retains the base material or `ItemDefinition` default stack limit

### Requirement: Custom Painting Variant Item Binding
The system SHALL support an optional `painting-variant` (or `painting_variant`) namespaced key on `ItemDefinition` (`items/*.yml`) and persist it onto constructed `minecraft:painting` `ItemStack` instances via PDC metadata (`croppy:painting_variant`), allowing custom items, catalogs, and crafting recipes to produce placeable custom paintings across Minecraft 1.21.4 through 1.21.11.

#### Scenario: Parsing and building an item bound to a custom painting variant
- **WHEN** an item definition specifies `material: "PAINTING"` and `painting-variant: "winery:vineyard_harvest"`
- **THEN** `ItemFactory` constructs a `minecraft:painting` stack carrying `croppy:painting_variant = "winery:vineyard_harvest"` in its `PersistentDataContainer` alongside its display name, lore, and optional `item-model`

#### Scenario: Backward compatibility for items without painting variant
- **WHEN** an item definition omits `painting-variant`
- **THEN** `ItemDefinition.getPaintingVariant()` returns `Optional.empty()` and `ItemFactory` attaches no `croppy:painting_variant` PDC entry

### Requirement: Typed Persistent Data Tag Support in ItemMetadataContributor
The system SHALL extend `ItemMetadataContributor` in `croppy-api` with pure-Java typed PDC value contracts (`PdcTagValue` supporting `STRING`, `INTEGER`, `LONG`, `DOUBLE`, `FLOAT`, `BYTE`, and `BOOLEAN`) and optional default methods for typed deserialization and serialization, maintaining full backwards compatibility with existing string-based contributors.

#### Scenario: Deserialize integer and string PDC tags in ItemFactory
- **WHEN** `ItemFactory` reconstructs a `StoredItem` from an `ItemStack` containing both `STRING` and `INTEGER` PDC tags
- **THEN** contributors receive all typed tags via the typed deserialization hook while legacy contributors overriding only `deserializeMetadata(Key, Map<String, String>)` continue receiving string tags unchanged

#### Scenario: Serialize typed PDC tags onto ItemStack
- **WHEN** a contributor returns typed PDC entries (such as `INTEGER` for `croppy:water_uses` or `croppy:durability`)
- **THEN** `ItemFactory` writes each tag using its matching Bukkit `PersistentDataType` instead of coercing it to `STRING`

### Requirement: Declarative Editable Field Hooks on ItemMetadataContributor
The system SHALL provide optional default methods on `ItemMetadataContributor` (`getEditableFields(StoredItem)` and `applyFieldEdit(StoredItem, String, Object)`) using pure-Java `EditableItemField` descriptors in `croppy-api` so addons and core contributors can expose editable runtime properties without depending on Bukkit or Paper.

#### Scenario: Backwards compatibility for contributors without editable fields
- **WHEN** an existing `ItemMetadataContributor` does not override `getEditableFields`
- **THEN** it returns an empty list by default and continues functioning identically during item creation and update

#### Scenario: Contributor declares and applies an editable field
- **WHEN** a contributor returns an `EditableItemField` (e.g., an integer field with min/max bounds) and `applyFieldEdit` is invoked with a valid value
- **THEN** the contributor returns the updated `StoredItem` reflecting the new property value

### Requirement: Built-In Core Contributors for Stateful Items
The system SHALL register built-in `ItemMetadataContributor` implementations for Croppy watering cans (`croppy:watering_can_tier`, `croppy:water_uses`, `croppy:water_level`, dynamic water lore) and custom PDC durability (`croppy:durability`) so their runtime state is preserved during item updates and editable through the unified contributor pipeline.

#### Scenario: Watering can round-trips through StoredItem without losing water uses
- **WHEN** a watering can with remaining water uses is converted via `toStoredItem` and rebuilt via `createBukkitItem`
- **THEN** its tier, remaining water uses, and formatted water-level lore are preserved accurately

#### Scenario: Custom durability round-trips through StoredItem
- **WHEN** a Croppy item carrying `croppy:durability` (INTEGER) is converted via `toStoredItem` and rebuilt via `createBukkitItem`
- **THEN** its `croppy:durability` integer tag is preserved with its exact remaining value

### Requirement: Per-Item Vanilla Interaction Overrides in Item Definitions
The system SHALL support an optional `vanilla-interactions` (or `vanilla_interactions`) mapping in `items/*.yml` and store it as an immutable `Map<VanillaInteractionType, Boolean>` on `ItemDefinition`, preserving backward-compatible constructors that default to an empty map.

#### Scenario: Parse valid vanilla-interactions overrides from item YAML
- **WHEN** an item YAML file defines `vanilla-interactions` with valid category keys (such as `block-place: false` or `block_entity_interact: false`)
- **THEN** `YamlItemLoader` parses the entries into `ItemDefinition#vanillaInteractionOverrides()` mapped to their corresponding `VanillaInteractionType` enum values

#### Scenario: Omitted vanilla-interactions defaults to empty overrides
- **WHEN** an item YAML file omits `vanilla-interactions`
- **THEN** `ItemDefinition#vanillaInteractionOverrides()` returns an empty immutable map

#### Scenario: Unknown vanilla-interactions key logs a warning without failing item load
- **WHEN** an item YAML file contains an unrecognized key under `vanilla-interactions`
- **THEN** `YamlItemLoader` logs a descriptive warning and ignores the unknown entry while loading the remaining valid entries

### Requirement: Undeclared Consumable Component Stripping on Custom Item Construction
The system SHALL strip native vanilla `FOOD` and `CONSUMABLE` Data Components when constructing or updating a custom `ItemStack` in `ItemFactory` if the item has neither static `ConsumableProperties` nor dynamic contributor consumable properties AND `block-undeclared-consume` resolves to `true` for that item.

#### Scenario: Non-consumable item backed by vanilla food strips FOOD and CONSUMABLE components
- **WHEN** `ItemFactory` constructs `brewery:grape` (`minecraft:sweet_berries`) which declares no `food`, `consumable`, or `effects` section, and `block-undeclared-consume` resolves to `true`
- **THEN** the resulting `ItemStack` has its native `FOOD` and `CONSUMABLE` Data Components removed so players cannot initiate the vanilla eating animation

#### Scenario: Declared consumable item retains its configured FOOD and CONSUMABLE components
- **WHEN** `ItemFactory` constructs `croppy_cuisine:garlic` (`minecraft:potato`) which declares a `food:` section, or an item with dynamic contributor consumable properties
- **THEN** `ItemFactory` applies the declared `FOOD` and `CONSUMABLE` Data Components normally and does not strip them

#### Scenario: Undeclared consumable stripping is skipped when overridden to false
- **WHEN** `block-undeclared-consume` resolves to `false` for an item without `ConsumableProperties` (via `config.yml` or item YAML override)
- **THEN** `ItemFactory` leaves the base material's native `FOOD` and `CONSUMABLE` Data Components intact
