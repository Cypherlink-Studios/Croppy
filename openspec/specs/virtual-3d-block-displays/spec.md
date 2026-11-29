# virtual-3d-block-displays Specification

## Purpose

Provides client-side packet-based virtual 3D display rendering (Item Display) coupled with virtual Interaction hitboxes for crops and functional blocks via PacketEvents, featuring player placement orientation and inbound click packet routing without server entity persistence.

## Requirements

### Requirement: Virtual 3D Model and Interaction Entity Pairing
The system SHALL project a pair of client-side virtual entities for each 3D crop and functional block: an ItemDisplay rendering the 3D model and an Interaction entity intercepting player raycasts and clicks, without creating or persisting entities in the world chunk NBT, and SHALL destroy both entities when destroyed by physics, trampling, or withering.

#### Scenario: Spawning virtual display pair
- **WHEN** a player enters tracking range of a crop or block configured with a 3D model
- **THEN** the system SHALL dispatch PacketEvents spawn and metadata packets for an ItemDisplay entity and an Interaction entity positioned at the block center

#### Scenario: Despawning virtual display pair
- **WHEN** a player leaves tracking range or the crop or block is removed
- **THEN** the system SHALL dispatch PacketEvents destroy packets removing both the ItemDisplay and Interaction entities from the client

#### Scenario: Despawning upon physics destruction or withering
- **WHEN** a 3D crop is destroyed by water flow, pistons, farmland trampling, or withering
- **THEN** the system SHALL immediately destroy both virtual entities for all tracking players

#### Scenario: Reliable PacketWrapper dispatch
- **WHEN** virtual entity spawn, metadata, or destroy packets are dispatched to a player
- **THEN** the system SHALL dispatch them as typed PacketWrapper instances to ensure error-free transmission across the network pipeline

#### Scenario: Immediate projection on player connection
- **WHEN** a player connects to the server and is within tracking range of an active 3D crop
- **THEN** the system SHALL evaluate proximity and dispatch the virtual display entity pair immediately without waiting for background polling cycles

### Requirement: Dynamic Growth Stage Hitbox Scaling
The system SHALL scale the virtual Interaction entity's width and height dynamically according to the active developmental stage of the crop.

#### Scenario: Hitbox adjusts on stage advancement
- **WHEN** a crop advances from a seedling stage to a mature stage
- **THEN** the system SHALL dispatch metadata packets updating the Interaction entity's height and width to match the new stage's configured hitbox dimensions

### Requirement: Player Placement Orientation and Rotation Modes
The system SHALL capture the player's yaw orientation upon planting or placing a 3D block and apply the corresponding Y-axis rotation quaternion to the virtual ItemDisplay according to the configured rotation mode.

#### Scenario: Cardinal four-direction snapping
- **WHEN** a block configured with rotation mode CARDINAL_4 is placed
- **THEN** the system SHALL snap the player's yaw to the nearest 90-degree cardinal angle and orient the ItemDisplay accordingly

#### Scenario: Continuous player yaw orientation
- **WHEN** a crop configured with rotation mode FREE_YAW is planted
- **THEN** the system SHALL preserve the exact player yaw and orient the ItemDisplay quaternion to match

#### Scenario: Random jitter rotation
- **WHEN** a crop configured with rotation mode RANDOM_JITTER is planted
- **THEN** the system SHALL apply a randomized angle offset within plus or minus 15 degrees to the base placement yaw

### Requirement: Inbound Packet Click Routing
The system SHALL intercept client entity interaction packets targeting virtual Interaction entities and route them to corresponding crop and block handlers on the server main thread, including specialized inspection tool handling.

#### Scenario: Left-click attack packet routes to break or punch
- **WHEN** a client sends an interact entity packet with action ATTACK targeting a registered virtual Interaction entity
- **THEN** the system SHALL dispatch the attack interaction to the main thread to handle crop or block breaking

#### Scenario: Right-click interact packet routes to tool and harvest actions
- **WHEN** a client sends an interact entity packet with action INTERACT targeting a registered virtual Interaction entity
- **THEN** the system SHALL dispatch the interaction to the main thread to evaluate tool usage, watering, or crop harvesting

#### Scenario: Right-click interact packet with inspection tool routes to inspection
- **WHEN** a client sends an interact entity packet with action INTERACT targeting a registered virtual Interaction entity while holding `croppy:inspection_tool`
- **THEN** the system SHALL dispatch the interaction to the crop inspection service to display the crop status card without harvesting the crop

### Requirement: Dynamic Player Viewer Range Tracking
The system SHALL continuously evaluate player proximity to active virtual 3D crop displays, sending spawn packets to newly approaching players and destroy packets to departing players.

#### Scenario: Player moves within viewing distance of active crop
- **WHEN** a player moves within the configured viewing distance of an active 3D crop
- **THEN** the system SHALL register the player as a viewer and dispatch virtual entity spawn packets

#### Scenario: Player moves outside viewing distance of active crop
- **WHEN** a tracked player moves beyond the configured viewing distance of an active 3D crop
- **THEN** the system SHALL unregister the player as a viewer and dispatch virtual entity destroy packets

### Requirement: Virtual Entity Line-of-Sight Raytracing
The system SHALL provide spatial line-of-sight raytracing against active virtual Interaction entity bounding boxes derived from developmental stage hitbox dimensions, enabling command resolution for 3D crops with minimal or passable base blocks.

#### Scenario: Player ray intersects virtual interaction entity
- **WHEN** a player executes a targeted command pointing at a virtual Interaction entity within reach distance without intervening solid block occlusion
- **THEN** the system SHALL resolve the underlying crop instance corresponding to that virtual display

#### Scenario: Player ray occluded by solid obstacle
- **WHEN** a solid opaque block intervenes between the player's eye location and the virtual Interaction entity along the ray vector
- **THEN** the system SHALL reject the virtual entity hit and resolve only unoccluded targets

### Requirement: Server-Versioned Display Metadata Encoding for Multi-Version Clients
The system SHALL resolve entity metadata indices for virtual `ItemDisplay` and `Interaction` packets according to the active server protocol version across Minecraft 1.21.4 through 1.21.11 and transmit packets exclusively through the standard protocol pipeline so protocol translators can translate them accurately to mixed client versions without double-translation.

#### Scenario: Rendering 3D crop displays to mixed 1.21.4 and 1.21.11 clients
- **WHEN** players on Minecraft 1.21.4 and 1.21.11 concurrently view the same 3D crop through a protocol translation proxy or plugin
- **THEN** outbound `ItemDisplay` and `Interaction` metadata packets are encoded using the server's protocol layout and arrive properly translated for each client version

#### Scenario: Adapting metadata indices across server 1.21.4 through 1.21.11 builds
- **WHEN** Croppy runs on any supported Paper server from 1.21.4 through 1.21.11
- **THEN** virtual display metadata indices match the active server protocol revision without hardcoding a single patch version
