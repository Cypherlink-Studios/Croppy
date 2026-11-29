## ADDED Requirements

### Requirement: Server-Versioned Display Metadata Encoding for Multi-Version Clients
The system SHALL resolve entity metadata indices for virtual `ItemDisplay` and `Interaction` packets according to the active server protocol version across Minecraft 1.21.4 through 1.21.11 and transmit packets exclusively through the standard protocol pipeline so protocol translators can translate them accurately to mixed client versions without double-translation.

#### Scenario: Rendering 3D crop displays to mixed 1.21.4 and 1.21.11 clients
- **WHEN** players on Minecraft 1.21.4 and 1.21.11 concurrently view the same 3D crop through a protocol translation proxy or plugin
- **THEN** outbound `ItemDisplay` and `Interaction` metadata packets are encoded using the server's protocol layout and arrive properly translated for each client version

#### Scenario: Adapting metadata indices across server 1.21.4 through 1.21.11 builds
- **WHEN** Croppy runs on any supported Paper server from 1.21.4 through 1.21.11
- **THEN** virtual display metadata indices match the active server protocol revision without hardcoding a single patch version
