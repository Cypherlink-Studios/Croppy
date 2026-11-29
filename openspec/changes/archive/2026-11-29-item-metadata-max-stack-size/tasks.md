# Tasks

## 1. Croppy API & Paper Stack Size Override

- [x] 1.1 Add `default Optional<Integer> resolveMaxStackSize(StoredItem item)` returning `Optional.empty()` to `ItemMetadataContributor` in `croppy-api` and verify `:croppy-api:compileJava` passes.
- [x] 1.2 Wire `ItemMetadataContributor#resolveMaxStackSize(StoredItem)` into `ItemFactory#createBukkitItem(StoredItem)` in `croppy-paper` (clamping to `[1, 99]` via a testable `applyMaxStackSizeComponent` helper) and verify in `ItemFactoryTest` covering `MAX_STACK_SIZE = 1` overrides and empty defaults.
- [x] 1.3 Run `.\gradlew.bat test :croppy-api:publishToMavenLocal` and `openspec validate "item-metadata-max-stack-size" --strict` in `Croppy`, verifying all tests pass.
