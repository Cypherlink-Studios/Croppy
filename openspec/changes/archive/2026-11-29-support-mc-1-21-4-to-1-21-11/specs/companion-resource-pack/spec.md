## RENAMED Requirements
- FROM: `### Requirement: Canonical 1.21.8 Pack Metadata`
- TO: `### Requirement: Cross-Version Pack Metadata`

## MODIFIED Requirements

### Requirement: Cross-Version Pack Metadata
The companion resource pack SHALL declare bridge metadata in `pack.mcmeta` compatible with both pre-1.21.9 clients (`pack_format: 46` and `supported_formats: [46, 68]`) and 1.21.9 through 1.21.11 clients (`min_format: [46, 0]` and `max_format: [75, 0]`), covering Minecraft Java 1.21.4 through 1.21.11 without compatibility warnings.

#### Scenario: Validating pack format
- **WHEN** a Minecraft 1.21.4 through 1.21.11 client inspects `pack.mcmeta`
- **THEN** the client recognizes a compatible pack format within 46 through 75 without compatibility warnings

#### Scenario: Validating pack format on 1.21.4 through 1.21.8 clients
- **WHEN** a Minecraft 1.21.4 through 1.21.8 client inspects `pack.mcmeta`
- **THEN** the client evaluates `pack_format` and `supported_formats` (46 through 68) and loads the pack without compatibility warnings

#### Scenario: Validating pack format on 1.21.9 through 1.21.11 clients
- **WHEN** a Minecraft 1.21.9 through 1.21.11 client inspects `pack.mcmeta`
- **THEN** the client evaluates `min_format` (`[46, 0]`) and `max_format` (`[75, 0]`) and loads the pack without compatibility warnings

### Requirement: In-Game Resource Pack Dispatch and Delivery
The system SHALL support dispatching the compiled companion resource pack to connected players using Paper's resource pack delivery API, prompting players with a configurable MiniMessage prompt, and evaluating connected client protocol versions for compatibility with the 1.21.4+ `item_model` pack.

#### Scenario: Auto-sending pack on player join
- **WHEN** a player running Minecraft 1.21.4 through 1.21.11 joins the server (directly or via a protocol translator) and `resource-pack.delivery.auto-send-on-join` is enabled
- **THEN** the system automatically prompts the player to download the active resource pack URL with its SHA-1 hash

#### Scenario: Handling incompatible pre-1.21.4 client on join
- **WHEN** a player running a client version older than Minecraft 1.21.4 connects via a protocol translator
- **THEN** the system logs a diagnostic compatibility warning identifying the unsupported client protocol version without disrupting other connected players

#### Scenario: Logging resource pack status telemetry
- **WHEN** a player accepts, successfully downloads, or declines the resource pack prompt
- **THEN** the system captures the event telemetry and logs diagnostic status without interrupting player gameplay

## ADDED Requirements

### Requirement: Cross-Version Item Definition Schema Compatibility
The companion resource pack SHALL maintain strict JSON schema compatibility across Minecraft 1.21.4 through 1.21.11 clients in `assets/croppy/items/*.json`, omitting redundant `oversized_in_gui: false` fields and isolating `1.21.6+`-only properties when required by earlier clients.

#### Scenario: Loading item definitions on 1.21.4 and 1.21.5 clients
- **WHEN** a Minecraft 1.21.4 or 1.21.5 client parses `assets/croppy/items/*.json`
- **THEN** item definitions omit redundant `oversized_in_gui: false` fields and load without strict JSON parsing failures or missing model fallbacks
