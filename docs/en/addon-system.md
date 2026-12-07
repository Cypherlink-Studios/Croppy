---
title: Addon System & Extensibility
description: Complete architectural and practical guide to Croppy's decoupled Addon System, supporting declarative content packs, Java bytecode expansions, DAG ClassLoader graphs, and safe hot-swapping.
sidebar:
  order: 21
---

# Addon System & Extensibility

Croppy features an official, decoupled **Addon Engine** that enables both server administrators and Java developers to extend the plugin's simulation, crops, items, culinary stations, and recipes without modifying the core codebase.

The system is designed with strict boundaries:
- **Declarative Content Packs**: Pure YAML definitions and resource pack assets without requiring Java compilation.
- **Java Code Addons**: Modular JARs providing a `CroppyAddon` entrypoint inside isolated `AddonClassLoader` environments with DAG dependency delegation and safe 5-phase hot-swapping — see [Java Addon Development](./api/addon-development.md).
- **Extensible Variables & Contracts**: Addons can register custom `DataType<T>` persistence schemas, `VariableProvider` namespaces, and `GrowthModifier` hooks — see the [API Reference](./api/index.md).
- **Automated Resource Pack Merging**: Addon assets located under `assets/<namespace>/` are automatically aggregated into the server's companion resource pack.

---

## 1. Architectural Model & Layering

Croppy implements a three-tier content layering model:

```text
+-------------------------------------------------------------------------------+
|                       CONTENT & LIFECYCLE HIERARCHY                           |
+-------------------------------------------------------------------------------+
|                                                                               |
|  [ 1. LOCAL SERVER OVERRIDES ] (plugins/Croppy/crops/, items/, etc.)          |
|     * Highest Priority: Overrides any addon or core definition.               |
|     * Fast server-admin tweaks without packaging or recompiling.              |
|                                                                               |
|  [ 2. ADDON LAYER ] (plugins/Croppy/addons/*.jar or folders)                  |
|     * Distributable units with their own namespace and addon.yml manifest.    |
|     * May contain declarative YAMLs, custom 3D models/textures, or Java code. |
|                                                                               |
|  [ 3. CROPPY DEFAULT CORE ] (Internal factory defaults)                       |
|     * Base agricultural and culinary assets shipped with Croppy.              |
|                                                                               |
+-------------------------------------------------------------------------------+
```

---

## 2. The Addon Manifest (`addon.yml`)

Every addon must declare an `addon.yml` manifest at its root:

```yaml
# Unique addon identifier (lowercase alphanumeric, dashes, dots, underscores)
id: arcane-farming

# Human-readable display name
name: "Arcane Farming"

# Semantic version
version: "1.0.0"

# Primary resource namespace owned by this addon
namespace: arcane

# Optional Java entrypoint implementing CroppyAddon.
# If omitted or left empty, Croppy treats this as a Declarative Content Pack!
main: dev.darkblade.croppy.arcane.ArcaneFarmingAddon

# Optional author metadata
authors:
  - DarkBladeDev
  - ContributorOne

# Optional brief description
description: "Magical crops, moon phases, and altar infusion mechanics."

# Optional list of required addon dependencies (topologically resolved)
dependencies:
  - croppy

# Optional list of soft dependencies (loaded before this addon if present)
softDependencies:
  - exotic-fruits
```

### Validation Constraints
* `id` and `namespace`: Must strictly match regex `^[a-z0-9_.-]+$`.
* `main`: Must point to a public class with a no-arg constructor implementing `dev.darkblade.croppy.api.addon.CroppyAddon`.
* Circular dependencies (e.g. `A -> B -> A`) are detected via Kahn's algorithm and rejected during startup.

---

## 3. Java Developer API

Java code addons interact with Croppy exclusively through `croppy-api` contracts (with optional Paper platform bridging via `PaperAddonContext`). All technical specifications—classloader graph delegation, the 5-phase decommissioning protocol, typed custom variables, expression providers, and SPI ports—now live in the dedicated API Reference:

- **[API Overview & Core Contracts](./api/index.md)**: Hexagonal architecture, Gradle setup, package map, and `Key` / `BlockPosition` value types.
- **[Java Addon Development](./api/addon-development.md)**: `CroppyAddon`, `AddonContext`, `PaperAddonContext`, `AddonConfig`, `AddonClassLoader` DAG delegation, 5-phase hot-swapping, dormant crop safety, and growth hooks.
- **[Typed Custom Variables](./api/typed-variables.md)**: Custom `DataType<T>` schemas, `DataTypeRegistry`, `TypedVariableStore`, `VariableOperation<T>`, and `VariableStoreBinaryCodec`.
- **[Expressions & Variable Providers](./api/expressions-and-providers.md)**: Component `VariableProvider` namespaces, `EvaluationContext`, Pratt AST compilation, and `ContextualTextFormatter`.
- **[Ports, Registries & Logging](./api/ports-and-registries.md)**: `Registry<T>`, domain registries, `CroppyLogger`, `ProtectionPort`, `EconomyPort`, and `TranslationProvider`.

---

## 4. Content Creator Guide: Declarative Packs

A Declarative Content Pack requires zero Java knowledge. Simply place your files in `plugins/Croppy/addons/<your-pack>/`:

```text
plugins/Croppy/addons/exotic-fruits/
├── addon.yml
├── locales/
│   ├── en-US.yml
│   └── es-ES.yml
├── crops/
│   └── dragonfruit.yml
├── items/
│   ├── seeds/
│   │   └── dragonfruit_seeds.yml
│   └── ingredients/
│       └── dragonfruit.yml
├── recipes/
│   └── dragonfruit_smoothie.yml
├── glyphs/
│   └── guides.yml
├── guides/
│   └── dragonfruit_guide.yml
├── sounds/
│   └── dragonfruit_sounds.yml
└── assets/
    └── exotic_fruits/
        ├── models/item/dragonfruit.json
        └── textures/item/dragonfruit.png
```

Croppy will automatically:
1. Parse `addon.yml`.
2. Load `locales/*.yml` into an isolated `exotic_fruits` message catalog namespace (supporting `<i18n:...>` tags and `content.*` overrides).
3. Load all crop species, items, recipes, glyphs (`glyphs/*.yml`), Compendium guide chapters (`guides/*.yml`), and declarative sound catalogs (`sounds/*.yml`) into core registries.
4. Collate `assets/exotic_fruits/` (including `sounds.json` and Mono 44.1 kHz `.ogg` audio) into the server's companion resource pack and compile registered glyphs into `assets/croppy/font/glyphs.json`.

### Declarative Glyphs (`glyphs/*.yml`)

Addons can declare reusable bitmap icons and diagrams under `glyphs/*.yml` (single-glyph or `glyphs:` map) without managing manual Unicode codepoints:

```yaml
glyphs:
  guide/dragonfruit:
    texture: "exotic_fruits:item/dragonfruit" # assets/exotic_fruits/textures/item/dragonfruit.png
    height: 16                                # 1..256 px (default: 8)
    ascent: 12                                # must satisfy ascent <= height
    fallback: "<light_purple>[Dragonfruit]</light_purple>"
```

- Codepoints are assigned deterministically in sorted `Key` order (`U+E000–U+F6FF`, skipping reserved shift blocks `U+F700–U+F8FF`) and compiled into `assets/croppy/font/glyphs.json` during `/croppy pack build`, with automated ZIP PNG validation.
- Reference glyphs in messages, menus, or guide pages via `<glyph:exotic_fruits:guide/dragonfruit>` (or `<glyph:guide/dragonfruit>` inside the same namespace) and center graphics using `<shift:N>` (`-1024..1024` px).

### Declarative Guides (`guides/*.yml`)

Addons can register illustrated Written Book chapters directly into `/croppy guide`:

```yaml
id: "exotic_fruits:dragonfruit_guide"
category: "exotic_fruits:exotic_farming"
order: 50
icon: "exotic_fruits:dragonfruit"
title: "<i18n:guide.dragonfruit.title>"
subtitle: "<i18n:guide.dragonfruit.subtitle>"
author: "Exotic Fruits"
pages:
  - |
    <shift:44><glyph:exotic_fruits:guide/dragonfruit>

    <dark_purple><bold>Growing Dragonfruit</bold></dark_purple>
    <black>Plant seeds in warm soil and check recipes anytime:</black>
    <click:run_command:'/croppy recipes'><dark_blue><underlined>Open Recipes</underlined></dark_blue></click>
```

### Declarative Sounds (`sounds/*.yml`)

Addons can register custom sound definitions paired with vanilla fallbacks under `sounds/*.yml` (single-sound or `sounds:` map), tracked automatically by `AddonContext#getSoundRegistry()` and cleaned up during Phase 4 decommissioning:

```yaml
sounds:
  station.press.squeeze:
    sound: "exotic_fruits:station.press.squeeze"
    fallback: "minecraft:block.composter.fill_success"
    category: "BLOCKS"
    volume: 0.9
    pitch: 1.0
    pitch_variance: 0.06
    spatial: true
```

- Bundle matching Mono 44.1 kHz `.ogg` files under `assets/<namespace>/sounds/` and declare them in `assets/<namespace>/sounds.json`. `/croppy pack build` validates every `sounds.json` entry against `.ogg` files in the compiled ZIP and activates custom playback automatically in `resource-pack.sound-mode: AUTO`.

### Granular Extraction & Disk Overrides for JAR Addons

Administrators can configure `addons.extraction` in `config.yml` across 15 resource categories (`config`, `locales`, `assets`, `crafting`, `crops`, `glyphs`, `guides`, `interactions`, `items`, `menus`, `paintings`, `processes`, `recipes`, `sounds`, `stations`) globally or per addon (`overrides.<addon-id>`):
- Bundled files are copied to `plugins/Croppy/addons/<id>/<category>/` **only when absent** on disk (never overwriting admin edits).
- Extracted/placed files on disk take precedence over bundled JAR entries (`locales/` uses key-level merge; `assets/` overlays bundled pack assets during `/croppy pack build`; YAML categories replace same-path JAR entries and allow new disk files).

---

## 5. Command Reference

All addon management commands require the `croppy.admin.addon` permission:

| Command | Description |
|---|---|
| `/croppy addon list` | Lists all discovered addons, their version, type (Java / Pack), and state (`ON_DISK`, `LOADED`, `ENABLED`). |
| `/croppy addon status <addonId>` | Displays detailed metadata, loaded classes, registered species/items, active listeners, and task metrics. |
| `/croppy addon load <addonId \| all>` | Loads manifest and initializes ClassLoader into memory (`LOADED` state). |
| `/croppy addon enable <addonId \| all>` | Activates the addon, invokes `onEnable`, and registers its domain content (`ENABLED` state). |
| `/croppy addon disable <addonId \| all>` | Executes the 5-phase decommissioning protocol, unregistering listeners and registries (`LOADED` state). |
| `/croppy addon unload <addonId \| all>` | Completely closes ClassLoaders and detaches memory references (`ON_DISK` state). |
