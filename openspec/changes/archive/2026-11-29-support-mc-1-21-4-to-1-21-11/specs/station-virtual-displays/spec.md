## ADDED Requirements

### Requirement: Server-Versioned Station Display Metadata and Block Masking
The system SHALL resolve entity metadata indices for virtual `ItemDisplay`, `BlockDisplay`, `TextDisplay`, and `Interaction` packets according to the active server protocol version across Minecraft 1.21.4 through 1.21.11 and apply base block masking through the standard packet wrapper pipeline so protocol translators deliver consistent station visuals to mixed client versions.

#### Scenario: Rendering station tiers and holograms to mixed 1.21.4 and 1.21.11 clients
- **WHEN** players on Minecraft 1.21.4 and 1.21.11 concurrently inspect a crafting station through a protocol translator
- **THEN** station base models, process items, holographic text, and interaction hitboxes are encoded in the server's protocol layout and translated cleanly to each client

#### Scenario: Masking station base blocks for mixed client versions
- **WHEN** a station configured with `hide_base_block: true` intercepts chunk or block-change packets on a 1.21.4 through 1.21.11 server
- **THEN** the barrier block state ID is resolved against the active server block registry and re-encoded before protocol translation to connected clients
