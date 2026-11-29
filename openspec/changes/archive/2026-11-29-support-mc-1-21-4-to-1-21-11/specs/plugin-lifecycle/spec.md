## ADDED Requirements

### Requirement: Runtime Version Compatibility Guard
The system SHALL verify at plugin startup that the Paper server runs Minecraft 1.21.4 or newer (targeting 1.21.4 through 1.21.11) and that the required protocol packet provider is available, disabling cleanly with a diagnostic error when running on unsupported server versions.

#### Scenario: Startup on supported Paper 1.21.4 through 1.21.11 server
- **WHEN** the plugin enables on a Paper server running any version from 1.21.4 through 1.21.11 with a compatible protocol packet provider
- **THEN** the startup version check passes and initialization proceeds normally without relying on runtime Spigot class remapping

#### Scenario: Startup on unsupported pre-1.21.4 server
- **WHEN** the plugin enables on a server running Minecraft 1.21.3 or older
- **THEN** the platform adapter logs an explicit unsupported-version error naming the minimum 1.21.4 requirement and disables the plugin cleanly

#### Scenario: Startup on newer untested 1.21.x or post-1.21 server
- **WHEN** the plugin enables on a server newer than 1.21.11
- **THEN** the platform adapter logs a non-fatal compatibility warning while permitting initialization to proceed
