# Spec Delta

## ADDED Requirements

### Requirement: Dynamic Max Stack Size via Metadata Contributors
The system SHALL allow registered `ItemMetadataContributor` implementations to optionally resolve a dynamic max stack size for a `StoredItem`, applying Paper's `MAX_STACK_SIZE` Data Component (clamped between `1` and `99`) during item stack construction when provided.

#### Scenario: Enforce non-stackable state on filled stateful container
- **WHEN** `ItemFactory` builds an `ItemStack` from a `StoredItem` whose base material normally stacks to `64` and a supporting `ItemMetadataContributor` returns `Optional.of(1)` from `resolveMaxStackSize`
- **THEN** the constructed `ItemStack` receives `MAX_STACK_SIZE` equal to `1`

#### Scenario: Preserve default stack size when contributor returns empty
- **WHEN** `ItemFactory` builds an `ItemStack` from a `StoredItem` and no supporting `ItemMetadataContributor` returns a max stack size override
- **THEN** the constructed `ItemStack` retains the base material or `ItemDefinition` default stack limit
