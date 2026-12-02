package dev.darkblade.croppy.api.i18n;

import java.util.Objects;
import java.util.UUID;

/**
 * Platform-independent representation of a localized message recipient (an online player or server console).
 */
public sealed interface MessageRecipient permits MessageRecipient.PlayerRecipient, MessageRecipient.ConsoleRecipient {

    /**
     * Creates a recipient targeting a player by unique identifier.
     *
     * @param playerId player UUID
     * @return player recipient
     */
    static MessageRecipient player(UUID playerId) {
        return new PlayerRecipient(playerId);
    }

    /**
     * Returns the singleton recipient targeting the server console.
     *
     * @return console recipient
     */
    static MessageRecipient console() {
        return ConsoleRecipient.INSTANCE;
    }

    /**
     * Player recipient identified by UUID.
     */
    record PlayerRecipient(UUID playerId) implements MessageRecipient {
        public PlayerRecipient {
            Objects.requireNonNull(playerId, "playerId cannot be null");
        }
    }

    /**
     * Console recipient.
     */
    record ConsoleRecipient() implements MessageRecipient {
        private static final ConsoleRecipient INSTANCE = new ConsoleRecipient();
    }
}
