# Tasks

## 1. Guide Definitions, Glyphs & Startup Extraction

- [x] 1.1 Audit existing companion resource pack item PNG textures and extend `croppy-paper/src/main/resources/glyphs/guides.yml` with reusable chapter glyphs (`guide/tomato_seeds`, `guide/fried_egg`, `guide/plate_dirty`, and a verified stove/heat glyph), verifying every declared texture path exists in the companion resource pack.
- [x] 1.2 Replace the legacy 4-guide YAML set in `croppy-paper/src/main/resources/guides/` (`farming_basics.yml`, `cooking_and_discovery.yml` removed) with the 8-chapter Seed-to-Table YAML definitions (`getting_started.yml`, `crops_and_soil.yml`, `watering_and_rain.yml`, `fertilizers_and_quality.yml`, `stations_and_heat.yml`, `cooking_and_recipes.yml`, `serving_plates.yml`, `food_and_effects.yml`) ordered `10` through `80` across `croppy:getting_started`, `croppy:farming`, `croppy:cooking`, and `croppy:table`, and verify `YamlGuideLoader` parses all 8 files cleanly.
- [x] 1.3 Update `CroppyPlugin.java` bundled guide resource extraction (`saveResourceIfNotExists`) to extract all 8 guide YAML files and update bundled guide unit tests to assert all 8 IDs, categories, icons, deterministic ordering, and glyph texture presence.

## 2. Localized 4P Field-Guide Content (`en-US` and `es-ES`)

- [x] 2.1 Add `compendium.guide.category.table` and author the `en-US` 4P field-guide pages (4 pages per chapter, warm direct voice, clickable `/croppy crafting view`, `/croppy recipes`, and `« Prev | Index | Next »` links, <= 13 lines per page) for Chapters 1–4 (`getting_started`, `crops_and_soil`, `watering_and_rain`, `fertilizers_and_quality`) in `croppy-paper/src/main/resources/locales/en-US.yml`, verifying every `<i18n:...>` key resolves cleanly.
- [x] 2.2 Author the `en-US` 4P field-guide pages for Chapters 5–8 (`stations_and_heat`, `cooking_and_recipes`, `serving_plates`, `food_and_effects`) in `croppy-paper/src/main/resources/locales/en-US.yml`, verifying all MiniMessage tags, clickable commands, and glyph references parse without errors.
- [x] 2.3 Add `compendium.guide.category.table` and author the matching `es-ES` 4P field-guide pages for all 8 chapters in `croppy-paper/src/main/resources/locales/es-ES.yml`, keeping page line counts within Written Book viewport bounds and verifying parity with `en-US.yml` via locale tests.

## 3. End-to-End Verification

- [x] 3.1 Run `.\gradlew.bat test` and `openspec validate --all`, confirming 0 test failures, all 8 bundled core guides load and render cleanly in both `en-US` and `es-ES`, and OpenSpec validation passes.
