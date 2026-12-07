# Spec Delta

## ADDED Requirements

### Requirement: Custom Sound Manifest Validation and Pack Availability Tracking
The companion resource pack build pipeline (`/croppy pack build` and startup builds) SHALL inspect every `assets/<namespace>/sounds.json` file inside the compiled unified pack ZIP, verify that each referenced `.ogg` sound file exists at `assets/<namespace>/sounds/<path>.ogg`, emit diagnostic warnings naming the sound event key and missing `.ogg` path without aborting compilation, and expose the set of valid available sound keys via `ResourcePackService.hasAvailableSound(Key)`.

#### Scenario: Indexing valid custom sound events from compiled pack ZIP
- **WHEN** the compiled unified pack ZIP contains `assets/croppy/sounds.json` declaring event `"station.skillet.sizzle"` referencing `"croppy:station/skillet/sizzle"` and `assets/croppy/sounds/station/skillet/sizzle.ogg` exists in the ZIP
- **THEN** `ResourcePackService.hasAvailableSound(Key.of("croppy", "station.skillet.sizzle"))` returns `true`

#### Scenario: Warning on missing OGG file and excluding broken sound from availability index
- **WHEN** `assets/croppy/sounds.json` declares event `"station.cooking_pot.boil"` referencing `"croppy:station/cooking_pot/boil"` and `assets/croppy/sounds/station/cooking_pot/boil.ogg` is absent from the compiled ZIP
- **THEN** `PaperResourcePackService` logs a clear diagnostic warning naming `croppy:station.cooking_pot.boil` and `assets/croppy/sounds/station/cooking_pot/boil.ogg` without failing pack compilation, and `hasAvailableSound(Key.of("croppy", "station.cooking_pot.boil"))` returns `false`

#### Scenario: Supporting addon namespaces in sounds.json validation
- **WHEN** an enabled addon with namespace `croppy_cuisine` provides `assets/croppy_cuisine/sounds.json` and matching `.ogg` files under `assets/croppy_cuisine/sounds/`
- **THEN** the compiled ZIP includes both files and `ResourcePackService.hasAvailableSound(Key.of("croppy_cuisine", "<event>"))` returns `true`

#### Scenario: Reporting zero available custom sounds when no sounds.json exists
- **WHEN** the compiled unified pack ZIP contains no `sounds.json` files (e.g., before custom `.ogg` assets are bundled)
- **THEN** pack compilation succeeds cleanly with zero errors and `ResourcePackService.hasAvailableSound(...)` returns `false` for custom keys so `AUTO` mode falls back to vanilla sounds
