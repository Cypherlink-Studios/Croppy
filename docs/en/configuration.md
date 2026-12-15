---
title: Configuration Guide
description: In-depth reference for Croppy's main config.yml, growth rates, storage backends (PDC vs SQLite), and default locale settings.
sidebar:
  order: 3
---

# Configuration Guide

The primary configuration for Croppy is located at `plugins/Croppy/config.yml`. This file controls core simulation loops, storage engine selection, and server default locale resolution.

---

## 1. Simulation & Growth Settings (`growth`)

The `growth` block defines the master frequency and rules for the domain growth ticker:

```yaml
growth:
  # Frequency of simulation cycles in server ticks (20 ticks = 1 second)
  tick-interval: 20

  # Base progress percentage gained each cycle when all conditions are satisfied
  base-progress: 1.0

  # Horizontal search radius in blocks for detecting water sources (4 blocks = 9x9 area)
  water-search-radius: 4
```

### Explanations
* **`tick-interval`**: Lower values make growth checks more responsive to changing environmental conditions (light, rain), while higher values (e.g., `40` or `100`) reduce server CPU overhead. Default: `20` ticks (1 second).
* **`base-progress`**: The standard growth points awarded per cycle. A crop requiring 100 points will take 100 seconds of optimal conditions at `1.0` points/second.
* **`water-search-radius`**: Standard Minecraft water search radius for hydrating farmland. Set to `4` blocks to match vanilla farmland hydration logic.

---

## 2. Storage Engines (`storage`)

Croppy supports two high-performance storage architectures:

```yaml
storage:
  # Storage engine backend type: "pdc" (recommended) or "sqlite"
  type: "pdc"

  sqlite:
    # SQLite database filename inside the plugin directory
    file: "crops.db"
    pool:
      maximum-pool-size: 5
      connection-timeout: 30000
```

### Comparing Storage Engines

| Feature | PDC (`pdc`) | SQLite (`sqlite`) |
|---|---|---|
| **Underlying Mechanism** | Paper Chunk `PersistentDataContainer` | Embedded SQLite via HikariCP connection pool |
| **I/O Overhead** | Zero disk I/O outside normal chunk saves | Asynchronous batch writes to disk |
| **External Dependencies** | None (pure native Paper API) | Dynamically loaded SQLite JDBC driver |
| **World Backups** | Seamlessly bundled within world region files | Separate `.db` file in `plugins/Croppy/` |
| **Best Used For** | Most servers; optimal chunk lifecycle alignment | Cross-chunk queries, analytics, or external tools |

> **Recommendation**: Leave `type: "pdc"` for zero-configuration, native world-synced chunk persistence. If you select `sqlite`, the SQLite JDBC driver and HikariCP pool are downloaded automatically at first boot via Libby.

---

## 3. Localization & Default Locale (`locale`)

Croppy features a multi-namespace internationalization system. The server default locale and item rendering behavior are configured under `locale` in `config.yml`:

```yaml
locale:
  # Default server locale when a player's client language is unavailable or for console logs.
  # Bundled locales: en-US, es-ES (see plugins/Croppy/locales/)
  default: "en-US"
  # Item display name and lore localization mode:
  # - "SERVER_DEFAULT" (default): Renders items in locale.default with full MiniMessage fidelity.
  # - "HYBRID_RESOURCE_PACK": Compiles locale bundles to companion resource pack lang/*.json
  #   files on /croppy pack build and renders items via Component.translatable (leading color
  #   applied for per-character tags like <gradient>) for native per-client translation.
  item-mode: "SERVER_DEFAULT"
  # Optional base-language -> primary regional fallback mapping (e.g., es-VE/es-AR -> es-ES).
  # Useful when multiple variants of the same language are loaded.
  fallbacks:
    es: "es-ES"
  # Regional variant expansion for HYBRID_RESOURCE_PACK lang/*.json compilation.
  # Expands each active language to official Minecraft client regional locales (e.g. es_ar, es_ve).
  resource-pack-variants:
    enabled: true
    overrides: {}
```

* **`default`**: The BCP-47 locale tag used when a player's client language is not translated or when messages are dispatched to the server console. Default: `en-US`.
* **`item-mode`**: Controls how custom item display names and lore are encoded on `ItemStack`s while keeping stack metadata identical across players so cross-locale stacking always works:
  * `SERVER_DEFAULT` (default): Renders item metadata in `locale.default` with full MiniMessage gradients and formatting.
  * `HYBRID_RESOURCE_PACK`: Emits `Component.translatable` backed by `assets/<namespace>/lang/<mc_locale>.json` generated during `/croppy pack build`.
* **Backward Compatibility**: If an existing installation defines `messages.default-locale`, the plugin automatically reads it as a fallback.
* **Customizing Messages & Prefixes**: Core bundles live in `plugins/Croppy/locales/`, while addon overrides (when extracted or placed manually) live in `plugins/Croppy/addons/<id>/locales/`. For complete details, see the [Localization Guide](./localization.md).

---

## 4. Third-Party Integrations (`integrations`)

Croppy supports seamless, modular integrations with WorldGuard, PlaceholderAPI, Vault, and DecorAte:

```yaml
integrations:
  worldguard:
    # Enables land claim and region protection checks via WorldGuard
    enabled: true
    # Registers custom WorldGuard flags (croppy-plant, croppy-harvest, croppy-water, croppy-fertilize, croppy-cook)
    use-custom-flags: true

  papi:
    # Enables PlaceholderAPI expansion for live telemetry
    enabled: true
    # Maximum raycast distance in blocks to resolve targeted crops and workstations
    raycast-distance: 5

  vault:
    # Enables currency operations and transaction validations via Vault
    enabled: true

  decorate:
    # Enables 3D surface placement profiles for serving plates via DecorAte
    enabled: true
```

* **`worldguard`**: Enforces land claims and registers custom agricultural/cooking state flags.
* **`papi`**: Provides live crop, soil, workstation, and player compendium placeholders with configurable raycast range.
* **`vault`**: Connects to the server's economy provider for recipe and cooking transactions.
* **`decorate`**: Registers optional 3D tabletop placement profiles for `croppy:plate_clean` and `croppy:plate_dirty` when DecorAte is installed.

For in-depth details on flags, placeholders, and adapter behavior, see the [Third-Party Integrations Guide](./integrations.md).

---

## 5. Crafting Table Recipes (`crafting`)

Croppy supports native Bukkit crafting table recipes for cookware, tools, watering cans, and fertilizers:

```yaml
crafting:
  # Automatically discover all registered custom recipes in the player's recipe book upon joining
  auto-discover-recipes: true
```

* **`auto-discover-recipes`**: When set to `true`, players automatically unlock all registered Croppy crafting table recipes in their recipe book upon joining the server. For crafting recipe declarations, see the [Crafting Table Recipes Guide](./crafting-recipes.md).

---

## 6. Custom Items & Inspection Tool Customization

The Crop Inspector tool (`croppy:inspection_tool`) is defined through Croppy's centralized **Item Registry** in `plugins/Croppy/items/tools/inspector.yml` (using base material `minecraft:stick` to avoid conflicts with administrative navigation wands). To customize its material, display name, item model, or lore, edit its YAML definition directly or consult the [Items & Tools Guide](./items-and-tools.md).

### Vanilla Interaction Protection (`items.vanilla-interactions`)

Custom Croppy and addon items often reuse vanilla base materials (such as `minecraft:sweet_berries`, `minecraft:potato`, `minecraft:snowball`, or `minecraft:glass_bottle`) as visual carriers for 1.21.4+ `item-model` assets. Croppy enforces a **safe-by-default** guard so these items do not trigger unintended vanilla behaviors:

```yaml
items:
  vanilla-interactions:
    block-place: true
    block-throw: true
    block-tool-use: true
    block-entity-interact: true
    block-undeclared-consume: true
    overrides: {}
    # Example:
    # overrides:
    #   brewery:grape:
    #     block-place: false
```

* **`block-place`**: Prevents placing custom items as vanilla blocks or plants (registered crop seeds, crafting stations, and custom paintings are automatically exempted).
* **`block-throw`**: Prevents launching projectiles from throwable base materials (e.g., `snowball`-backed dishes).
* **`block-tool-use`**: Prevents unhandled vanilla tool/block side effects (bone meal, hoe tilling, shears, glass bottle water filling, and composter insertion) while preserving Croppy listeners and chest/door access.
* **`block-entity-interact`**: Prevents feeding, breeding, or shearing mobs with custom items.
* **`block-undeclared-consume`**: Strips native `FOOD`/`CONSUMABLE` Data Components in `ItemFactory` (and cancels legacy consumption events) for custom items that do not declare `food`, `consumable`, or `effects`.
* **`overrides`**: Per-item boolean overrides keyed by namespaced item ID. Precedence: **Croppy mechanical exceptions > `config.yml` overrides > `items/*.yml` overrides > global defaults**.

---

## 7. Custom Consumables & Status Effects (`consumables`)

Controls opt-in auto-lore generation, custom status effect tick intervals, HUD output, and alcohol intoxication parameters:

```yaml
consumables:
  auto-lore: false
  effect-tick-interval: 20
  hud:
    enabled: false
  alcohol:
    decay-per-second: 0.25
    milk-reduction: 0.5
    stages:
      tipsy: 20.0
      drunk: 45.0
      heavily-drunk: 70.0
      blackout: 90.0
    nausea-pulse-interval-seconds: 12
    chat-slurring: false
    sway-enabled: false
    hangover:
      enabled: true
      trigger-threshold: 70.0
      duration-seconds: 60
```

---

## 8. Granular Addon Resource Extraction (`addons.extraction`)

Controls which bundled resources from JAR addons are non-destructively copied into `plugins/Croppy/addons/<addon-id>/` on enable. Existing files on disk are **never overwritten**, and files present on disk take precedence over bundled JAR entries during loading and resource pack merging:

```yaml
addons:
  extraction:
    config: true
    locales: false
    assets: false
    crafting: false
    crops: false
    glyphs: false
    guides: false
    interactions: false
    items: false
    menus: false
    paintings: false
    processes: false
    recipes: false
    sounds: false
    stations: false
    # Per-addon overrides keyed by addon id (e.g., croppy-cuisine: { locales: true })
    overrides: {}
```

* **`config`**: Defaults to `true` so addon `config.yml` files extract automatically.
* **Content & Asset Categories (`locales`, `assets`, `crafting`, `crops`, `glyphs`, `guides`, `interactions`, `items`, `menus`, `paintings`, `processes`, `recipes`, `sounds`, `stations`)**: Default to `false` to keep `plugins/Croppy/addons/` clean until an administrator opts in globally or per addon under `overrides`.
* **Key-Level Locale Merging**: For `locales/*.yml`, Croppy loads the bundled JAR catalog first and overlays keys defined on disk, so new keys introduced in addon updates remain available even when a partial override file exists on disk.

---

## 9. Companion Resource Pack Glyph Mode (`resource-pack.glyph-mode`)

Controls when declarative `<glyph:...>` bitmap icons and `<shift:N>` pixel shifts render using the compiled `assets/croppy/font/glyphs.json` font versus text fallbacks:

```yaml
resource-pack:
  # Bitmap glyph & pixel-shift (<glyph:...>, <shift:N>) rendering mode:
  # - "AUTO" (default): Renders custom glyphs for players who have loaded the companion resource pack,
  #   falling back to text for console audiences and players without the pack.
  # - "ALWAYS_GLYPH": Always renders custom glyphs (recommended when hosting the pack via a proxy or external plugin).
  # - "ALWAYS_FALLBACK": Always renders fallback text and omits pixel shifts.
  glyph-mode: "AUTO"
```

* **`AUTO` (default)**: Uses per-player `PlayerResourcePackStatusEvent` tracking (`ResourcePackService#hasLoadedPack`) so players with the pack see crisp bitmap glyphs while console audiences and players who declined see clean MiniMessage fallback text.
* **`ALWAYS_GLYPH`**: Recommended for networks distributing Croppy's compiled pack externally (Velocity/BungeeCord, ItemsAdder, Oraxen, or `server.properties`).
* **`ALWAYS_FALLBACK`**: Disables bitmap glyphs and pixel shifts globally, always rendering fallback text.

---

## 10. Companion Resource Pack Sound Mode (`resource-pack.sound-mode`)

Controls when Croppy dispatches custom `croppy:*` (or addon) resource pack sound keys versus vanilla fallback sounds:

```yaml
resource-pack:
  sound-mode: "AUTO"
```

* **`AUTO` (default)**: Plays custom sounds only for players who have loaded the companion resource pack (`ResourcePackService#hasLoadedPack`) **and** when the sound's `.ogg` asset is verified present in `sounds.json` inside the compiled pack (`ResourcePackService#hasAvailableSound`); falls back to vanilla otherwise (guaranteeing zero silence).
* **`ALWAYS_CUSTOM`**: Always sends custom sound keys regardless of Paper's per-player pack status (recommended when hosting the pack via an external proxy/plugin).
* **`ALWAYS_FALLBACK`**: Always plays configured vanilla fallback sounds.
