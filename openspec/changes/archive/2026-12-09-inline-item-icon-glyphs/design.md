# Design

## Context

See `proposal.md` for motivation and scope. `PreviewIconResolver` and `ModelIsometricRenderer` already resolve both flat 2D sprites and 3D Blockbench isometric renders into crisp 16×16 ARGB `BufferedImage`s with an internal `ConcurrentHashMap` cache.

## Goals / Non-Goals

**Goals:**
- Reuse `PreviewIconResolver` + `ModelIsometricRenderer` (sharing a single cached resolver instance per RP build with `CraftingPreviewGlyphGenerator`) to auto-generate inline (`10px`) and large (`16px`) icon glyphs for every registered core and addon item/station.
- Emit only ONE 16×16 PNG per item (`assets/croppy/textures/font/item_icon/<ns>/<id>.png`) and point both `item_icon/<id>` and `item_icon_lg/<id>` bitmap providers at that same PNG to avoid doubling resource pack size.
- Expose a concise, intuitive `<icon:ns:id>` / `<icon:ns:id:lg>` MiniMessage tag in `GlyphTagResolver` usable anywhere MiniMessage is parsed (menus, lore, chat, books, actionbars, holograms).

**Non-Goals:**
- Generating icon glyphs for all 1,830 unused vanilla Minecraft items (which would bloat PUA codepoint space unnecessarily). Only registered Croppy Core + Addon items are auto-generated.
- Replacing existing manual `glyphs/guides.yml` entries in this change (manual glyphs remain 100% compatible).

## Decisions

### 1. Shared PNG Texture for Inline (`10px`) and Large (`16px`) Variants
- **Choice**: Write a single `16×16` PNG per registered item at `assets/croppy/textures/font/item_icon/<ns>/<id>.png`, and register:
  - `<ns>:item_icon/<id>` (`height: 10`, `ascent: 8`, `fallback: ""`) for inline text/menus/lore/chat.
  - `<ns>:item_icon_lg/<id>` (`height: 16`, `ascent: 12`, `fallback: ""`) for book headers and featured callouts.
- **Rationale**: Minecraft's `bitmap` font provider scales any PNG cleanly to its declared `height`, so sharing one PNG keeps the compiled pack tiny while giving authors both inline and header sizes.

### 2. Tag Syntax in `GlyphTagResolver`
- **Choice**: `.tag("icon", ...)` accepting:
  - 1 arg: `<icon:stove>` -> `defaultNamespace` + `"item_icon/stove"`
  - 2 args:
    - `<icon:stove:lg>` -> if second arg is `"lg"` (or `"inline"`), treat first arg as `defaultNamespace` item ID + size variant!
    - `<icon:croppy:stove>` -> explicit namespace + item ID (inline size)
  - 3 args: `<icon:croppy:stove:lg>` -> explicit namespace + item ID + size variant (`"lg"` -> `item_icon_lg/`, otherwise `item_icon/`).
- **Rationale**: Ergonomic for both core authors (`<icon:stove>`, `<icon:stove:lg>`) and addon/cross-namespace authors (`<icon:croppy_cuisine:parrilla>`, `<icon:brewery:still:lg>`).

## Risks / Trade-offs

- **PUA codepoint budget**: Each registered item uses 2 PUA codepoints (`item_icon/*` + `item_icon_lg/*`). Minecraft's PUA range (`U+E000`–`U+F6FF`) provides ~5,888 free codepoints, easily supporting >2,500 registered items across Core + all Addons.
- **Items without textures**: If an item has no custom texture/model yet, `PreviewIconResolver.findIcon(...)` returns `Optional.empty()` — `ItemIconGlyphGenerator` skips emitting a placeholder icon glyph for items that fail `findIcon` (or logs at debug level) so we don't register `?` boxes as inline icons.
