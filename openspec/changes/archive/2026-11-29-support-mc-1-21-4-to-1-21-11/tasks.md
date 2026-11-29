# Tasks

## 1. Gradle Paper API Floor & Compile Verification

- [x] 1.1 Update `croppy-paper/build.gradle.kts` and `croppy-integrations/{papi,vault,worldguard}/build.gradle.kts` to use `io.papermc.paper:paper-api` parameterized via `-PpaperApiVersion` defaulting to `1.21.4-R0.1-SNAPSHOT`, and verify `./gradlew.bat test` compiles and passes against `1.21.4-R0.1-SNAPSHOT`.
- [x] 1.2 Remediate any APIs in `croppy-paper` or `croppy-integrations/*` that fail to compile against `1.21.4-R0.1-SNAPSHOT` or emit removals/errors against `1.21.11-R0.1-SNAPSHOT`, and verify both `./gradlew.bat check test` and `./gradlew.bat check test -PpaperApiVersion=1.21.11-R0.1-SNAPSHOT` succeed with zero failures.
- [x] 1.3 Update `.github/workflows/build.yml` to verify compilation and tests against both `1.21.4-R0.1-SNAPSHOT` and `1.21.11-R0.1-SNAPSHOT` using `-PpaperApiVersion`, and verify the workflow syntax is valid.

## 2. Startup Version Guard & Remapper-Free Readiness

- [x] 2.1 Implement a `MinecraftVersionGuard` utility in `croppy-paper` parsing server versions (`< 1.21.4` rejected, `1.21.4–1.21.11` supported, `> 1.21.11` warned) and checking PacketEvents availability, with JUnit 5 unit tests covering edge cases (`1.21.3`, `1.21.4`, `1.21.8`, `1.21.11`, `1.21.12`, malformed strings).
- [x] 2.2 Wire `MinecraftVersionGuard` into `CroppyPlugin.onEnable()` so pre-1.21.4 servers log an explicit diagnostic and disable cleanly, and verify via unit tests and `./gradlew.bat test`.

## 3. Server-Versioned Display Metadata & ViaVersion Client Diagnostics

- [x] 3.1 Extract hardcoded entity metadata indices from `PacketEventsBlockRenderer` and `PacketEventsStationRenderer` into a shared `DisplayMetadataLayout` resolved by PacketEvents `ServerVersion` across `1.21.4–1.21.11`, and add JUnit 5 tests verifying index resolution for every `1.21.4` through `1.21.11` server version.
- [x] 3.2 Update `PacketEventsBlockRenderer` and `PacketEventsStationRenderer` to consume `DisplayMetadataLayout` and continue sending exclusively via `PacketEvents.getAPI().getPlayerManager().sendPacket(...)`, verifying existing and new display renderer unit tests pass with `./gradlew.bat test`.
- [x] 3.3 Add `ClientVersion` inspection via PacketEvents on player join in `PaperResourcePackService` to log a diagnostic warning when a `< 1.21.4` client connects via ViaBackwards while dispatching normally for `1.21.4–1.21.11` clients, with unit tests covering `< 1.21.4` and `1.21.4–1.21.11` client versions.

## 4. Cross-Version Companion Resource Pack (`1.21.4–1.21.11`)

- [x] 4.1 Update `resourcepack/pack.mcmeta` to bridge `1.21.4–1.21.11` (`"pack_format": 46`, `"supported_formats": [46, 68]`, `"min_format": [46, 0]`, `"max_format": [75, 0]`) and update `DefaultResourcePackCompilerTest` (plus any pack audit scripts) to validate the cross-version metadata, confirming `./gradlew.bat test` passes.
- [x] 4.2 Audit all JSON files in `resourcepack/assets/croppy/items/` and `resourcepack/assets/croppy/models/`, removing redundant `"oversized_in_gui": false` entries and verifying `"oversized_in_gui": true` / `"on_shelf"` compatibility across `1.21.4–1.21.11` (introducing format `>= 63` overlays only if required by strict `1.21.4–1.21.5` parsing), verified by strict JSON audit and `DefaultResourcePackCompilerTest`.

## 5. Documentation & Metadata Alignment

- [x] 5.1 Update `openspec/config.yaml`, `docs/metadata.yml`, `README.md`, `AGENTS.md`, `resourcepack/README.md`, and `docs/{en,es}/*` references from `Paper 1.21.8+` / `pack_format 64` to `Paper 1.21.4–1.21.11` (and document ViaVersion mixed-client support), then verify `openspec validate support-mc-1-21-4-to-1-21-11 --strict` and `./gradlew.bat check test` pass.

## 6. Cross-Version Integration Verification

- [x] 6.1 Perform live server smoke verification on Paper `1.21.4`, `1.21.8`, and `1.21.11` (including `-Dpaper.disablePluginRemapping=true` on `1.21.11`) and mixed `1.21.4` + `1.21.11` clients via ViaVersion/ViaBackwards, confirming resource pack loading without warnings, virtual crop/station displays, interactions, and consumables all work cleanly.

## Workflow follow-up

- Run `/openspec-verify-change` and archive `support-mc-1-21-4-to-1-21-11` after live smoke verification passes.
- Align the sibling `Croppy-addons` repository to the `1.21.4–1.21.11` baseline as a separate follow-up.
