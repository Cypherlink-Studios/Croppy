# Tasks

## 1. Domain Contracts & Policy (`croppy-api` & `croppy-core`)

- [x] 1.1 Create `VanillaInteractionType` enum in `croppy-api` (`PLACE`, `THROW`, `TOOL_USE`, `ENTITY_INTERACT`, `UNDECLARED_CONSUME`) with `configKey()` and `fromConfigKey(String)` supporting kebab-case and snake_case, and verify with JUnit 5 tests in `croppy-core`.
- [x] 1.2 Extend `ItemDefinition` in `croppy-api` with an immutable `Map<VanillaInteractionType, Boolean> vanillaInteractionOverrides` component and backward-compatible constructors defaulting to `Map.of()`, and verify compilation and immutability with unit tests.
- [x] 1.3 Create immutable `VanillaInteractionPolicy` in `croppy-core` supporting safe-by-default global toggles (all `true`), per-item config overrides, and precedence resolution (`configOverrides > itemDefinitionOverrides > globalDefaults`), and verify all precedence and default scenarios with JUnit 5 unit tests.
- [x] 1.4 Update `YamlItemLoader` in `croppy-core` to parse optional `vanilla-interactions` / `vanilla_interactions` blocks (logging warnings for unknown keys without failing item load), and verify valid, omitted, and unknown-key YAML cases with JUnit 5 unit tests.

## 2. Configuration & Item Construction (`croppy-paper`)

- [x] 2.1 Add `items.vanilla-interactions` section (all five toggles defaulting to `true` plus `overrides: {}`) to `croppy-paper/src/main/resources/config.yml` and parse it into `VanillaInteractionPolicy` inside `PluginConfig`, verifying defaults and per-item overrides with a `PluginConfig` unit test.
- [x] 2.2 Wire `VanillaInteractionPolicy` into `ItemFactory` (updated on startup and reload) so custom items with neither static `ConsumableProperties` nor dynamic contributor consumable properties strip native `FOOD` and `CONSUMABLE` Data Components when `UNDECLARED_CONSUME` is blocked, and verify both stripped and overridden cases with unit tests.

## 3. Runtime Vanilla Interaction Guard (`croppy-paper`)

- [x] 3.1 Implement `VanillaItemInteractionListener` in `croppy-paper` (`EventPriority.HIGHEST`, `ignoreCancelled = true`) enforcing `PLACE` (with automatic exemptions for `SpeciesRegistry` seeds, `StationRegistry` stations, and custom paintings), `THROW`, `TOOL_USE` (preserving right-clicks on vanilla interactive blocks via `useItemInHand = DENY` where appropriate), `ENTITY_INTERACT`, and `UNDECLARED_CONSUME` (server-side safety net for legacy stacks), and verify each category and exemption with JUnit 5 unit tests.
- [x] 3.2 Register `VanillaItemInteractionListener` in `CroppyPlugin` and ensure `/croppy reload` refreshes the active `VanillaInteractionPolicy` across both `ItemFactory` and the listener, verifying wiring with existing plugin lifecycle tests.

## 4. End-to-End Verification

- [x] 4.1 Run `./gradlew.bat test` and `openspec validate --all` and confirm zero failures or validation errors across all modules.
