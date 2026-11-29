# Design

## Context

See `proposal.md`. `ItemMetadataContributor` (`croppy-api`) currently supports `serializeMetadata`, `formatLore`, `deserializeMetadata`, `resolveItemModel`, `resolveDisplayName`, and `resolveConsumableProperties`. Paper 1.21.8 exposes `DataComponentTypes.MAX_STACK_SIZE` (integer `1..99`) on `ItemStack`.

## Goals / Non-Goals

**Goals:**
- Provide a pure-Java default method `Optional<Integer> resolveMaxStackSize(StoredItem item)` on `ItemMetadataContributor` returning `Optional.empty()`.
- Apply `DataComponentTypes.MAX_STACK_SIZE` in `ItemFactory#createBukkitItem(StoredItem)` (clamped to `[1, 99]`) when a matching contributor returns a value.

**Non-Goals:**
- Changing `DefaultStorageComponent` internal `MAX_STACK_SIZE = 64` or adding static `max-stack-size` YAML parsing to `ItemDefinition`.

## Decisions

1. **Contributor-driven `MAX_STACK_SIZE` vs static YAML field**
   - **Decision**: Expose `resolveMaxStackSize(StoredItem)` on `ItemMetadataContributor`.
   - **Rationale**: Empty vessels (e.g. empty `small_bottle`, `large_bottle`, `wine_glass`) should remain stackable in inventories, while filled vessels holding a unique `batch_id` or partial volume must not stack. A dynamic per-`StoredItem` hook handles both cleanly and stays addon-neutral.

## Risks / Trade-offs

- **Risk**: Headless JUnit tests without a booted Paper server lack live `DataComponentTypes` registries -> **Mitigation**: Guard `item.setData(DataComponentTypes.MAX_STACK_SIZE, ...)` cleanly and extract a testable helper/hook in `ItemFactory` analogous to `applyConsumableDataComponents`.
