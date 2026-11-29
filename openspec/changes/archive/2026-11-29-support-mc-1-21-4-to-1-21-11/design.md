# Design

## Context

See [proposal.md](proposal.md) for motivation. Croppy's hexagonal separation already keeps `croppy-api` and `croppy-core` free of Minecraft/Paper dependencies, isolating all version-sensitive behavior inside `croppy-paper`, `croppy-integrations/*` build scripts, and `resourcepack/`. Currently, `croppy-paper` compiles against `paper-api:1.21.8-R0.1-SNAPSHOT`, hardcodes `Entity`/`Display`/`Interaction` metadata indices inside `PacketEventsBlockRenderer` and `PacketEventsStationRenderer`, and ships a `1.21.8`-only `resourcepack/pack.mcmeta` (`pack_format: 64`, `supported_formats: 63..64`).

Supporting mixed `1.21.4–1.21.11` clients via ViaVersion/ViaBackwards introduces two distinct compatibility axes:
1. **Server runtime axis (`1.21.4–1.21.11` Paper)**: Compile-time API floor, runtime version checks, and `ServerVersion`-aligned PacketEvents protocol encoding.
2. **Client asset axis (`1.21.4–1.21.11` via ViaVersion)**: A single companion resource pack ZIP served identically to heterogeneous clients whose `pack.mcmeta` format rules changed in `1.21.9` and whose `items/*.json` schema added `oversized_in_gui` in `1.21.6`.

## Goals / Non-Goals

**Goals:**
- Guarantee compile-time API compatibility with Paper `1.21.4-R0.1-SNAPSHOT` as the baseline across `croppy-paper` and `croppy-integrations/*`.
- Maintain runtime compatibility through Paper `1.21.11` (including `-Dpaper.disablePluginRemapping=true` readiness and Cloud `2.0.1` / Brigadier command registration).
- Support mixed `1.21.4–1.21.11` clients behind ViaVersion/ViaBackwards without double-translating PacketEvents metadata or breaking virtual displays.
- Deliver a single unified companion resource pack ZIP that loads cleanly without compatibility warnings on `1.21.4–1.21.8` and `1.21.9–1.21.11` clients.

**Non-Goals:**
- Supporting Minecraft `1.21.0–1.21.3` (lacks native `item_model` definitions, stable `DataComponentTypes`, and `Attribute.MAX_HEALTH`).
- Replacing PacketEvents with NMS or implementing custom ViaVersion packet translation hooks.
- Supporting Folia regionalized threading.
- Updating the sibling `Croppy-addons` repository in this change (tracked separately, though aligned on the same `1.21.4+` baseline).

## Decisions

### 1. Lower `paper-api` Compile Baseline to `1.21.4-R0.1-SNAPSHOT` with Optional CI Override
- **Choice**: Set `paper-api:1.21.4-R0.1-SNAPSHOT` as the default `compileOnly` and `testImplementation` coordinate across `croppy-paper` and `croppy-integrations/*`, while reading an optional Gradle property `-PpaperApiVersion` (defaulting to `1.21.4-R0.1-SNAPSHOT`).
- **Rationale**: Compiling against the lowest supported version prevents accidental introduction of `1.21.5+` API calls in local builds. Exposing `-PpaperApiVersion` lets GitHub Actions additionally run `./gradlew check test -PpaperApiVersion=1.21.11-R0.1-SNAPSHOT` to catch forward deprecations or removals.
- **Alternative Considered**: Compiling against `1.21.8` or `1.21.11` only. Rejected because `1.21.4`-incompatible method calls would only surface at runtime on `1.21.4–1.21.7` servers.

### 2. Encode PacketEvents Metadata Against `ServerVersion` (Never `ClientVersion`) for ViaVersion Compatibility
- **Choice**: Centralize entity metadata indices (`Entity`, `Display`, `ItemDisplay`, `BlockDisplay`, `TextDisplay`, `Interaction`) into a `DisplayMetadataLayout` resolved from `PacketEvents.getAPI().getServerManager().getVersion()`, while continuing to dispatch exclusively through `PacketEvents.getAPI().getPlayerManager().sendPacket(...)` and `WrapperPlayServer*`.
- **Rationale**: In the Netty outbound pipeline, PacketEvents encodes packets *before* ViaVersion/ViaBackwards translates them from the server protocol to each player's `ClientVersion`. Similarly, when ViaVersion sits on a Velocity/Bungee proxy, Paper's PacketEvents must still emit `ServerVersion` packets. Centralizing indices by `ServerVersion` avoids index drift across `1.21.4–1.21.11` without ever double-translating for ViaVersion clients.
- **Alternative Considered**: Resolving metadata indices per `getClientVersion(player)`. Rejected because ViaVersion expects server-protocol indices and would corrupt or double-shift client-encoded packets.

### 3. Client Protocol Version Inspection on Resource Pack Delivery
- **Choice**: Query `PacketEvents.getAPI().getPlayerManager().getClientVersion(player)` inside `PaperResourcePackService` on join to log a clear warning when a client older than `1.21.4` (`V_1_21_4`) connects via ViaBackwards (and optionally skip auto-sending the `1.21.4+` pack based on config or policy).
- **Rationale**: Clients `< 1.21.4` cannot resolve `assets/<ns>/items/*.json` or `item_model` components; surfacing an explicit diagnostic prevents silent visual failures while keeping `1.21.4–1.21.11` clients unaffected.

### 4. Dual-Bridge `pack.mcmeta` and `items/*.json` Schema Normalization
- **Choice**: Configure `resourcepack/pack.mcmeta` with both legacy range fields (`"pack_format": 46`, `"supported_formats": [46, 68]`) and `1.21.9+` range fields (`"min_format": [46, 0]`, `"max_format": [75, 0]`). Strip redundant `"oversized_in_gui": false` from `resourcepack/assets/croppy/items/*.json`, and verify `"oversized_in_gui": true` behavior on `1.21.4–1.21.5` (moving `1.21.6+`-only properties to a format `>= 63` overlay only if `1.21.4–1.21.5` clients reject unknown keys).
- **Rationale**: Minecraft `1.21.9+` removed `supported_formats` for modern-only packs (`>= 65`), but explicitly supports `pack_format` + `supported_formats` alongside `min_format` + `max_format` when bridging back to pre-`1.21.9` formats (`< 65`). This keeps one deterministic ZIP artifact for direct downloads, GitHub releases, and mixed ViaVersion servers.
- **Alternative Considered**: Generating two separate resource pack ZIPs (`pre-1.21.9` and `1.21.9+`) at runtime. Rejected as unnecessary complexity unless `oversized_in_gui: true` proves incompatible with `1.21.4–1.21.5` strict JSON parsing, in which case per-client pack selection or overlays remain an isolated fallback inside `PaperResourcePackService` / `DefaultResourcePackCompiler`.

### 5. Startup Version & Remapper-Free Readiness Checks
- **Choice**: Parse the running Minecraft version during `CroppyPlugin.onEnable()` to fail fast on `< 1.21.4`, emit a warning on `> 1.21.11`, and verify PacketEvents is initialized with a supported version. Keep all platform code strictly on public Paper/Kyori/Cloud/PacketEvents APIs (no CraftBukkit/NMS or Spigot-mapped imports).
- **Rationale**: Guarantees predictable diagnostics on misconfigured servers and compatibility with Paper `1.21.11+` `-Dpaper.disablePluginRemapping=true`.

## Risks / Trade-offs

- **[Risk] `1.21.4` or `1.21.5` client rejects `"oversized_in_gui": true` in `items/*.json` during strict pack parsing** → **Mitigation**: Test `items/*.json` on real `1.21.4` and `1.21.5` clients during verification; if rejected, move `"oversized_in_gui": true` definitions into an overlay for format `>= 63` (or strip on `< 1.21.6` builds).
- **[Risk] `pack.mcmeta` combining `supported_formats` and `min_format`/`max_format` triggers a warning on a specific `1.21.9–1.21.11` minor release** → **Mitigation**: Validate the exact `pack.mcmeta` structure against `1.21.4`, `1.21.8`, `1.21.9`, and `1.21.11` clients; adjust `supported_formats` upper bound (`64` vs `68`) or array/object syntax based on live client verification.
- **[Risk] `packetevents-spigot:2.14.0` or `cloud-paper:2.0.1` has subtle runtime differences on Paper `1.21.11` (`-Dpaper.disablePluginRemapping=true`)** → **Mitigation**: Run live smoke tests on Paper `1.21.11` with `-Dpaper.disablePluginRemapping=true` and inspect startup/command registration and virtual display spawning.
- **[Risk] `DisplayMetadataLayout` table misses an index shift on an intermediate `1.21.x` build** → **Mitigation**: Verify `Entity`/`Display`/`Interaction` indices for `V_1_21_4`, `V_1_21_5`, `V_1_21_6`, `V_1_21_7`, `V_1_21_8`, `V_1_21_9`, `V_1_21_10`, and `V_1_21_11` against PacketEvents protocol mappings and cover all versions in JUnit 5 unit tests.

## Migration Plan

1. Lower `paper-api` dependency to `1.21.4-R0.1-SNAPSHOT` (with `-PpaperApiVersion` override) and resolve any compile/test issues.
2. Implement `DisplayMetadataLayout`, startup version guard, and `ClientVersion` pack delivery diagnostics.
3. Update `resourcepack/pack.mcmeta`, normalize `items/*.json`, and update resource pack tests and audit scripts.
4. Update CI workflow matrix (`1.21.4` and `1.21.11`), OpenSpec config, and user/developer documentation.
5. Verify via automated Gradle suites and live Paper + ViaVersion smoke tests before archiving.
