---
title: Localization & i18n
description: Complete guide to Croppy's BCP-47 locale bundles, fallback resolution, MiniMessage formatting, and Crowdin integration.
sidebar:
  order: 19
---

# Croppy Localization & Internationalization (i18n)

This document describes the design, architecture, key conventions, and workflow for Croppy's internationalization (i18n) system and its integration with Crowdin.

---

## 1. Architectural Overview

Croppy follows a strict **Hexagonal Architecture (Ports and Adapters)** to decouple domain logic from Minecraft/Paper APIs and external translation tooling:

```text
+--------------------------------------------------------+
|                      croppy-api                        |
|   Pure Java 21 contracts, zero external dependencies   |
|   * MessageKey & LocaleRef                             |
|   * TranslationProvider (SPI query port)               |
|   * AddonTranslations & AddonMessenger                 |
|   * MessageRecipient, PrefixMode & ItemLocaleMode      |
+--------------------------+-----------------------------+
                           | implemented by
+--------------------------v-----------------------------+
|                      croppy-core                       |
|   Domain engine & pure in-memory message catalog       |
|   * DefaultMessageCatalog (per-namespace atomic map)   |
|   * YamlLocaleLoader (list flattening & key merging)   |
|   * I18nReferenceResolver (<i18n:...> & overrides)     |
|   * LocaleValidator & LocaleValidationReport           |
+--------------------------+-----------------------------+
                           | adapted by
+--------------------------v-----------------------------+
|                     croppy-paper                       |
|   Paper platform adapter (Paper 1.21.4–1.21.11)        |
|   * PaperMessageService (MiniMessage & Adventure)      |
|   * PaperAddonTranslations & PaperAddonMessenger       |
|   * ItemFactory & ResourcePackLangCompiler             |
|   * Per-player menus & per-viewer PacketEvents HUDs    |
+--------------------------------------------------------+
```

> [!NOTE]
> Java addon authors looking to consume or provide localized messages through `TranslationProvider`, `MessageKey`, `LocaleRef`, or `PaperMessageService#arg` should consult [Ports, Registries & Logging](./api/ports-and-registries.md).

---

## 2. Deterministic Fallback Resolution

When resolving a message for an audience (such as a `Player`), the catalog evaluates the following per-key fallback chain within the target namespace:

1. **Exact Player Locale Tag**: Matches the player's Minecraft client locale (e.g. `es-VE`).
2. **Base Language Fallback**: Checks the bare base language catalog (e.g. `es`).
3. **Configured Base-Language Primary Fallback**: Checks `locale.fallbacks.<lang>` in `config.yml` (e.g. `es: "es-ES"`).
4. **Same-Language Regional Sibling**: Deterministically resolves from another loaded variant sharing the same base language (e.g. `es-VE` → `es-ES`), allowing partial regional files (such as `es-AR.yml`) to inherit remaining keys per key.
5. **Configured Server Default Locale**: Configured via `locale.default` in `config.yml` (with legacy `messages.default-locale` fallback; defaults to `en-US`).
6. **Bundled Canonical Source Locale**: Canonical fallback `en-US` embedded in the plugin or owning addon JAR.
7. **Safe Missing Key Token**: If the key is missing from all catalogs within that namespace, returns `<missing:namespace:value>` without throwing exceptions or crashing the game tick. Missing keys are logged as warnings with rate-limiting to prevent log spam.

> [!TIP]
> In `HYBRID_RESOURCE_PACK` mode, `ResourcePackLangCompiler` also expands active languages into official Minecraft client regional `assets/<ns>/lang/<mc_locale>.json` files (such as `es_ar.json`, `es_ve.json`, `es_uy.json`, `es_ec.json`, `es_mx.json`, `es_cl.json`) unless disabled or overridden under `locale.resource-pack-variants` in `config.yml`.

---

## 3. Key Naming Taxonomy & Structure

All message keys use lowercase dot-delimited paths under semantic categories:

| Prefix | Scope | Examples |
|---|---|---|
| `general.*` | Common plugin messages & prefixes | `general.prefix`, `general.no-permission`, `general.reload-success` |
| `command.*` | Command feedback, arguments, and errors | `command.give.received`, `command.list.category-header` |
| `inspector.*` | Crop Inspection tool card, states, & lines | `inspector.title`, `inspector.species`, `inspector.progress` |
| `watering.*` | Watering cans and hydration feedback | `watering.refilled`, `watering.empty` |
| `fertilizer.*` | Fertilizers and soil enrichment feedback | `fertilizer.applied`, `fertilizer.already-applied` |
| `station.*` | Crafting stations, temperature, and action bars | `station.temperature`, `station.empty-feedback` |
| `prompt.*` | Interactive chat prompts (e.g. temperature input) | `prompt.temperature-prompt`, `prompt.temperature-bounds` |
| `content.*` | Optional content definition overrides | `content.item.croppy.wheat_seeds.name` |

### Content Localization Overrides

Croppy allows translating items, recipes, or stations without modifying or duplicating content YAML definitions. If a locale file defines:

```yaml
content:
  item:
    croppy:
      wheat_seeds:
        name: "<yellow>Golden Wheat Seeds</yellow>"
        lore:
          - "<gray>Plant these seeds on tilled farmland.</gray>"
          - "<gold>Guaranteed superior harvest quality.</gold>"
```

`PaperMessageService` evaluates declarative content fields using a strict 3-tier precedence order:

1. **Explicit `<i18n:...>` Reference**:
   * Full-value (`"<i18n:menu.grinder.title>"`) or inline (`"<gold><i18n:station.grill.title></gold> <gray>({slots.occupied}/4)</gray>"`), resolved recursively up to depth 3 before placeholder substitution.
   * Defaults to the owning addon or item namespace; `<i18n:croppy:general.cancel>` permits explicit read-only cross-namespace references.
2. **Implicit Convention Override (`content.*`)**:
   * Namespace-scoped keys: `content.item.<val>.(name|lore)`, `content.species.<val>.name`, `content.recipe.<val>.name`, `content.category.<val>.name`, `content.station.<val>.(name|hologram)`, `content.menu.<val>.title`, and `content.effect.<val>.name` (also supporting `content.item.<ns>.<val>.*` for legacy core keys).
   * YAML string lists (`List<?>`) flatten with `\n` line boundaries and expose ordered lines via `TranslationProvider#getTemplateList`.
3. **Literal YAML Value**: Falls back to the raw MiniMessage string declared directly in the content YAML file.

---

## 4. Placeholders & MiniMessage Tag Injection Safety

Croppy uses **Kyori Adventure MiniMessage** for all player-facing text formatting:

```yaml
command:
  give:
    received: "<green>You received <yellow><amount>x</yellow> <item>.</green>"
```

### Argument Sanitization

Untrusted dynamic inputs (such as player names, unvalidated text, or external inputs) MUST be passed using `PaperMessageService.arg(key, value)` or `PaperMessageService.args(...)`.

These methods wrap values in `Placeholder.unparsed(key, stringValue)`, preventing malicious users from injecting formatting tags (e.g., `<click:run_command:/op>`).

When intentional rich formatting is required (such as pre-formatted sub-components or gradients), pass a pre-built Adventure `Component` into `PaperMessageService.arg(key, component)`.

---

## 5. Adding a New Language

### Step 1: Create the Translation File

Create a new file in `croppy-paper/src/main/resources/locales/<locale-tag>.yml` (e.g., `fr-FR.yml` or `de-DE.yml`).

### Step 2: Copy Keys from Canonical Source

Copy all keys from `croppy-paper/src/main/resources/locales/en-US.yml` and translate the values using MiniMessage syntax.

### Step 3: Verify Integrity Locally

Execute the automated locale validator:

```powershell
.\gradlew.bat test --tests "dev.darkblade.croppy.platform.paper.i18n.LocaleResourcesIntegrityTest"
```

The test validates:
- Syntax correctness of YAML mappings.
- Non-empty values for all entries.
- 100% key synchronization between secondary locales and `en-US.yml`.

---

## 6. Crowdin Integration

Croppy integrates with [Crowdin](https://crowdin.com) for crowd-sourced translations.

### Configuration (`crowdin.yml`)

The root `crowdin.yml` maps the canonical English source to target translations:

```yaml
project_id_env: CROWDIN_PROJECT_ID
api_token_env: CROWDIN_PERSONAL_TOKEN
base_path: "."
base_url: "https://api.crowdin.com"

preserve_hierarchy: true

files:
  - source: /croppy-paper/src/main/resources/locales/en-US.yml
    translation: /croppy-paper/src/main/resources/locales/%locale%.yml
    update_option: update_as_unapproved
```

### GitHub Actions CI/CD Synchronization

- **`.github/workflows/build.yml`**: Runs on push and PR to verify compilation, test suites, and locale integrity.
- **`.github/workflows/crowdin-sync.yml`**: Automatically uploads updated `en-US.yml` source strings to Crowdin and creates pull requests with newly translated community contributions.
- **Required Repository Secrets**:
  - `CROWDIN_PROJECT_ID`: The numeric project ID from Crowdin.
  - `CROWDIN_PERSONAL_TOKEN`: A Crowdin personal access token with project permissions.

### Runtime Independence

Croppy is completely independent of Crowdin at runtime. Crowdin is strictly a development and CI/CD workflow reference; the plugin executes local `LocaleValidator` diagnostics at startup and `/croppy reload locales` with zero network access.

---

## 7. Multi-Namespace Addon Catalogs, Rendering Surfaces & Item Modes

### Strict Namespace Isolation & Key-Level Disk Merging

- `DefaultMessageCatalog` stores an isolated locale bucket per namespace (`croppy` plus each enabled addon's `namespace`).
- Core `/croppy reload` replaces only the `croppy` bucket without disturbing enabled addons, while `AddonDecommissioner` cleanly purges an addon's namespace bucket on `disable` / `unload`.
- When loading an addon's `locales/*.yml`, bundled JAR entries are merged at key level beneath any disk overrides placed in `plugins/Croppy/addons/<id>/locales/*.yml` (see `addons.extraction.locales` in `config.yml`).
- Lightweight runtime reloads are available via `/croppy reload locales` without unloading addon ClassLoaders.

### Per-Player GUIs & Per-Viewer Holograms

- **`PaperMenuRenderer` & `PaperMenuListener`**: Menu titles, slot display names/lore, conditional state templates, `SEND_MESSAGE` actions, and `StationActionContributor` feedback render per viewing `Player` locale.
- **`PacketStationDisplay`**: Workstation holograms (`text_display.format` and compact actionbar fallback) render server-side per viewer locale, grouped once per distinct active `LocaleRef` each tick to preserve full MiniMessage gradients without RP dependency.
- **Status Effects**: Custom status effects check `content.effect.<val>.name` and `CustomStatusEffect#getDisplayName(LocaleRef)`.

### Dual Item Localization Modes (`locale.item-mode`)

Items must maintain identical NBT/DataComponents across players with different client languages so cross-locale item stacking never breaks:

- **`SERVER_DEFAULT`** *(default)*: `ItemFactory` (and `ItemMetadataContributor#resolveDisplayName` / `formatLore(StoredItem, LocaleRef)`) renders item names and lore in `locale.default` with full MiniMessage styling.
- **`HYBRID_RESOURCE_PACK`**: `ResourcePackLangCompiler` runs during `/croppy pack build` to emit strict UTF-8 JSON bundles at `assets/<namespace>/lang/<mc_locale>.json` (using `<namespace>.<key>` entries and `.0`, `.1` indexed lines for multi-line lore). `ItemFactory` compiles templates into style-preserving `Component.translatable` components with `%s` arguments—degrading per-character tags like `<gradient>`/`<rainbow>` to their leading color—for native client-side translation with deterministic item stacking.
