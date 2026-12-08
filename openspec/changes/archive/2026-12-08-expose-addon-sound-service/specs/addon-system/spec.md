## ADDED Requirements

### Requirement: Addon SoundService Access via AddonContext
The system SHALL expose `getSoundService()` on `AddonContext` returning `Optional<SoundService>` (defaulting to `Optional.empty()`), and `PaperAddonContext` SHALL return the active `SoundService` instance registered on the host plugin when available so Java addons can dispatch spatial and personal sounds through Croppy's fallback-aware sound engine without bypassing `SoundPlaybackMode`.

#### Scenario: Default AddonContext implementation without SoundService
- **WHEN** a test or minimal `AddonContext` implementation does not override `getSoundService()`
- **THEN** `context.getSoundService()` returns `Optional.empty()` without throwing

#### Scenario: PaperAddonContext with active SoundService
- **WHEN** an enabled Java addon calls `context.getSoundService()` on `PaperAddonContext`
- **THEN** it receives a present `Optional<SoundService>` backed by the host plugin's active `SoundService`
