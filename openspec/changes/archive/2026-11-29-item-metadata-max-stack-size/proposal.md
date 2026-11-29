# Proposal

## Why

Stateful custom items built on stackable vanilla base materials (such as `minecraft:glass_bottle`, which stacks to `64`) can stack together in player inventories when they share identical metadata, causing partial consumption replacements or single-vessel operations to overwrite or misbehave across a stack. Allowing `ItemMetadataContributor` to optionally specify a dynamic max stack size per `StoredItem` instance lets addons keep empty containers stackable while enforcing stack size `1` on filled or unique stateful instances without embedding addon rules into `Croppy`.

## What Changes

- **`croppy-api`**: Add a default method `Optional<Integer> resolveMaxStackSize(StoredItem item)` on `ItemMetadataContributor` returning `Optional.empty()`.
- **`croppy-paper`**: Invoke `ItemMetadataContributor#resolveMaxStackSize(StoredItem)` inside `ItemFactory#createBukkitItem(StoredItem)` and apply Paper's `DataComponentTypes.MAX_STACK_SIZE` (clamped to `[1, 99]`) when present, keeping static base items untouched when absent.

## Capabilities

### New Capabilities

### Modified Capabilities
- `item-registry`: Allow `ItemMetadataContributor` implementations to optionally override the constructed `ItemStack`'s `MAX_STACK_SIZE` Data Component per `StoredItem` instance.

## Impact

- **Affected modules**: `croppy-api` (`ItemMetadataContributor`), `croppy-paper` (`ItemFactory`, `ItemFactoryTest`). Purely additive and backward-compatible.
- **Addon neutrality**: `Croppy` remains completely unaware of specific addon containers or beverages.
