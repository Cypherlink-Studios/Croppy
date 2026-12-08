---
title: Ports, Logging & Registries
description: Reference for Registry<T>, AddonContext domain registries, CroppyLogger channels, and SPI ports (ProtectionPort, EconomyPort, TranslationProvider).
sidebar:
  order: 5
---

# Ports, Logging & Domain Registries

This reference documents Croppy's generic registry contract, the domain registries accessible from `AddonContext`, the structured `CroppyLogger` port, and the SPI ports bridging third-party integrations and localization.

---

## 1. Generic `Registry<T extends Keyed>` (`dev.darkblade.croppy.api.registry`)

All domain registries implement `Registry<T extends Keyed>`:

| Method | Signature | Description |
|---|---|---|
| `register` | `void register(T entry)` | Registers a `Keyed` entry (throws `IllegalStateException` on duplicate keys). |
| `get` | `Optional<T> get(Key key)` | Retrieves an entry by key without returning `null`. |
| `contains` | `boolean contains(Key key)` | Checks whether a key is registered. |
| `values` / `stream` | `Collection<T>` / `Stream<T>` | Unmodifiable view or stream of all entries. |
| `size` / `isEmpty` | `int` / `boolean` | Current entry count. |
| `unregister` | `boolean unregister(Key key)` | Removes an entry by key. |
| `unregisterAll` | `int unregisterAll(Predicate<T> filter)` | Batch-removes entries matching a predicate (used during addon Phase 4 purge). |
| `clear` | `void clear()` | Clears all registered entries. |

---

## 2. Domain Registries via `AddonContext`

Enabled addons can query or register domain definitions through `AddonContext`:

| Accessor on `AddonContext` | Registry Interface | Package |
|---|---|---|
| `getSpeciesRegistry()` | `SpeciesRegistry` | `api.species` |
| `getItemRegistry()` | `ItemRegistry` | `api.item` |
| `getItemCategoryRegistry()` | `ItemCategoryRegistry` | `api.item` |
| `getFertilizerRegistry()` | `FertilizerRegistry` | `api.fertilizer` |
| `getRecipeRegistry()` | `RecipeRegistry` | `api.recipe` |
| `getCraftingRecipeRegistry()` | `CraftingRecipeRegistry` | `api.crafting` |
| `getRecipeCategoryRegistry()` | `RecipeCategoryRegistry` | `api.recipe` |
| `getProcessRegistry()` | `ProcessRegistry` | `api.process` |
| `getStationRegistry()` | `StationRegistry` | `api.station` |
| `getInteractionRegistry()` | `InteractionRegistry` | `api.interaction` |
| `getRuleRegistry()` | `RuleRegistry` | `api.rule` |
| `getMenuRegistry()` | `MenuRegistry` | `api.menu` |
| `getPaintingRegistry()` | `PaintingRegistry` | `api.painting` |
| `getGlyphRegistry()` | `GlyphRegistry` | `api.glyph` |
| `getGuideRegistry()` | `GuideRegistry` | `api.guide` |
| `getSoundRegistry()` | `SoundRegistry` | `api.sound` |
| `getItemMetadataRegistry()` | `ItemMetadataRegistry` | `api.item` |
| `getStationActionRegistry()` | `StationActionRegistry` | `api.station` |
| `getConsumeEffectRegistry()` | `ConsumeEffectRegistry` | `api.consumable` |
| `getStatusEffectRegistry()` | `StatusEffectRegistry` | `api.effect` |
| `getPlayerEffectService()` | `PlayerEffectService` | `api.effect` |
| `getStationService()` | `StationService` | `api.station` |

`DataTypeRegistry` (`api.variable`) additionally exposes `getTyped(Key key, Class<T> valueClass)` for typed variable contracts.

> [!IMPORTANT]
> When registering custom entries programmatically from a Java addon, track the registered `Key` via `PaperAddonContext#trackSpecies`, `trackItem`, `trackRecipe`, etc., so Croppy's 5-phase decommissioning protocol unregisters them cleanly on disable/unload.

---

## 3. Structured Logging (`CroppyLogger`)

`dev.darkblade.croppy.api.logging.CroppyLogger` decouples domain logging from JUL/Paper and avoids string allocation on disabled debug/trace paths:

* **Severity levels (`LogLevel`)**: `TRACE` (0), `DEBUG` (1), `INFO` (2), `WARN` (3), `ERROR` (4) (`isAtLeast`, `allows`, `fromString`).
* **Subsystem channels (`LogChannel`)**: `CORE`, `LOADER`, `GROWTH`, `STATION`, `DISPLAY`, `PACKET`, `STORAGE`, `ADDON`, `PACK`, `INTEGRATION`, `UPDATE`, `I18N`, `COMMAND`.
* **Lazy suppliers**: Overloads such as `debug(LogChannel.ADDON, () -> "Loaded " + count)` invoke the `Supplier<String>` only when `isEnabled(level, channel)` is `true`.
* **Scoped child loggers**: `logger.scoped("Addon:" + id)` prefixes all emitted messages with `[<scope>] `.
* **Addon access**: `context.getCroppyLogger()` returns a scoped `CroppyLogger`; calls to `context.getLogger()` (JUL) are automatically bridged into the same structured pipeline on Paper.

---

## 4. SPI Ports

### Protection (`ProtectionPort` & `ProtectionAction`)

`dev.darkblade.croppy.api.protection.ProtectionPort` abstracts claim and region protection (implemented by `WorldGuardProtectionAdapter` or a `NoOp` fallback; see [Third-Party Integrations](../integrations.md)):

```java
boolean allowed = protectionPort.canInteract(
        playerUuid,
        BlockPosition.of("world", x, y, z),
        ProtectionAction.HARVEST
);
```

`ProtectionAction` values: `PLANT`, `HARVEST`, `BREAK`, `WATER`, `FERTILIZE`, `STATION_USE`, `STATION_FUEL`.

### Economy (`EconomyPort`)

`dev.darkblade.croppy.api.economy.EconomyPort` abstracts currency transactions (implemented by `VaultEconomyAdapter` or `NoOpEconomyAdapter`):

* `boolean has(UUID playerId, double amount)`
* `boolean withdraw(UUID playerId, double amount)`
* `boolean deposit(UUID playerId, double amount)`
* `String format(double amount)`

### Localization (`TranslationProvider`, `AddonTranslations`, `AddonMessenger`)

`dev.darkblade.croppy.api.i18n.TranslationProvider` queries raw MiniMessage templates across Croppy's 5-tier fallback chain within isolated namespaces (see [Localization & i18n](../localization.md)):

* `Optional<String> getTemplate(LocaleRef locale, MessageKey key)` & `Optional<List<String>> getTemplateList(LocaleRef locale, MessageKey key)`
* `boolean hasTranslation(LocaleRef locale, MessageKey key)`
* `Set<LocaleRef> getSupportedLocales()` / `LocaleRef getDefaultLocale()`
* **`MessageKey`**: Immutable `<namespace>:<key>` record (`MessageKey.of("croppy", "inspector.title")` or `MessageKey.of("inspector.title")`).
* **`LocaleRef`**: Normalized BCP-47 language/country record (`LocaleRef.EN_US`, `LocaleRef.ES_ES`, `LocaleRef.parse("es-MX")`, `baseLanguage()`, `toLanguageTag()`).
* **`AddonTranslations` & `AddonMessenger`**: Exposed via `AddonContext#getTranslations()` and `AddonContext#getMessenger()`, automatically scoped to the addon's namespace. Supports `MessageRecipient.player(UUID)` / `MessageRecipient.console()`, `PrefixMode` (`ADDON_OR_CORE`, `CORE`, `NONE` — preventing stacked prefixes), positional (`{0}`) and named (`<arg>`) placeholders, chat, action bars, and titles.
* **`ItemLocaleMode`**: Enum (`SERVER_DEFAULT`, `HYBRID_RESOURCE_PACK`) controlling deterministic cross-locale item rendering.

On Paper, untrusted dynamic placeholders passed to `PaperMessageService.arg(key, value)` or `PaperMessageService.args(...)` are wrapped via `Placeholder.unparsed(...)` to prevent MiniMessage tag injection, while rich formatting uses pre-built Adventure `Component` arguments.

### Resource Pack, Glyphs, Guides & Sounds (`ResourcePackService`, `GlyphRegistry`, `GuideRegistry`, `SoundRegistry`, `SoundService`)

* **`ResourcePackService`** (`dev.darkblade.croppy.api.resourcepack`): Exposes `hasLoadedPack(UUID playerUniqueId)` reflecting live `PlayerResourcePackStatusEvent` state on Paper, and `hasAvailableSound(Key soundKey)` indicating whether a custom sound's `sounds.json` entry and `.ogg` files were verified in the active compiled pack.
* **`GlyphRegistry` & `GlyphDefinition`** (`dev.darkblade.croppy.api.glyph`): Assigns deterministic BMP PUA codepoints (`getCodepoint(Key)`, `getAssignedCodepoints()`) in `U+E000–U+F6FF` for strict JSON compilation into `assets/croppy/font/glyphs.json`. Controlled via `GlyphDisplayMode` (`AUTO`, `ALWAYS_GLYPH`, `ALWAYS_FALLBACK`).
* **`GuideRegistry` & `GuideDefinition`** (`dev.darkblade.croppy.api.guide`): Manages ordered Compendium Written Book chapters (`getOrdered()`, `getByCategory(Key)`), automatically tracked per addon via `AddonContext#getGuideRegistry()`.
* **`SoundRegistry`, `SoundDefinition` & `SoundService`** (`dev.darkblade.croppy.api.sound`): Registers declarative sound definitions (`sound`, optional vanilla `fallback`, `SoundCategory`, `volume`, `pitch`, `pitchVariance`, `spatial`) tracked per addon via `AddonContext#getSoundRegistry()`, and dispatches spatial/personal audio through `SoundService` under `SoundPlaybackMode` (`AUTO`, `ALWAYS_CUSTOM`, `ALWAYS_FALLBACK`).

* **`ItemUpdateService`, `ItemUpdateOptions` & `ItemUpdateResult`** (`dev.darkblade.croppy.api.item`): Synchronizes existing Croppy item stacks in online player inventories against current `ItemDefinition`s while preserving `croppy:quality`, `ItemMetadataContributor` runtime state, vanilla enchantments/damage, and foreign third-party PDC entries.
* **Typed PDC & Editable Field SPI on `ItemMetadataContributor`** (`dev.darkblade.croppy.api.item`): Optional backwards-compatible default methods (`serializeTypedMetadata`, `deserializeTypedMetadata` via `PdcTagValue` / `PdcTagType`, and `getEditableFields` / `applyFieldEdit` via `EditableItemField`) enabling core and addon contributors to preserve typed PDC tags and expose declarative fields in `/croppy item edit`.
