package dev.darkblade.croppy.api.i18n;

import java.util.UUID;

/**
 * Namespace-scoped pure-Java messaging port allowing addons to deliver localized chat,
 * action bar, and title feedback to players and console without depending on platform APIs.
 */
public interface AddonMessenger {

    /**
     * Sends a localized chat message prepended with a prefix according to {@link PrefixMode#ADDON_OR_CORE}.
     *
     * @param recipient target player or console
     * @param localKey  local dot-delimited translation key within the addon's namespace
     * @param args      alternating key-value placeholder arguments (sanitized against formatting injection)
     */
    default void sendPrefixed(MessageRecipient recipient, String localKey, Object... args) {
        sendPrefixed(recipient, PrefixMode.ADDON_OR_CORE, localKey, args);
    }

    /**
     * Sends a localized chat message prepended with a prefix controlled by {@code prefixMode}.
     *
     * @param recipient  target player or console
     * @param prefixMode prefix selection policy
     * @param localKey   local dot-delimited translation key within the addon's namespace
     * @param args       alternating key-value placeholder arguments
     */
    void sendPrefixed(MessageRecipient recipient, PrefixMode prefixMode, String localKey, Object... args);

    /**
     * Sends a localized chat message without any prefix.
     *
     * @param recipient target player or console
     * @param localKey  local dot-delimited translation key
     * @param args      alternating key-value placeholder arguments
     */
    void sendMessage(MessageRecipient recipient, String localKey, Object... args);

    /**
     * Sends a localized action bar notification without any prefix to an online player.
     *
     * @param playerId target player UUID
     * @param localKey local dot-delimited translation key
     * @param args     alternating key-value placeholder arguments
     */
    void sendActionBar(UUID playerId, String localKey, Object... args);

    /**
     * Sends a localized screen title and optional subtitle without any prefix to an online player.
     *
     * @param playerId     target player UUID
     * @param titleKey     local translation key for the title (nullable for empty title)
     * @param subtitleKey  local translation key for the subtitle (nullable for empty subtitle)
     * @param fadeInTicks  fade-in duration in ticks
     * @param stayTicks    stay duration in ticks
     * @param fadeOutTicks fade-out duration in ticks
     * @param args         alternating key-value placeholder arguments
     */
    void sendTitle(UUID playerId, String titleKey, String subtitleKey,
                   int fadeInTicks, int stayTicks, int fadeOutTicks, Object... args);

    /**
     * Returns a no-op {@link AddonMessenger} implementation suitable for unit tests.
     */
    static AddonMessenger noOp() {
        return NoOpAddonMessenger.INSTANCE;
    }

    enum NoOpAddonMessenger implements AddonMessenger {
        INSTANCE;

        @Override
        public void sendPrefixed(MessageRecipient recipient, PrefixMode prefixMode, String localKey, Object... args) {
        }

        @Override
        public void sendMessage(MessageRecipient recipient, String localKey, Object... args) {
        }

        @Override
        public void sendActionBar(UUID playerId, String localKey, Object... args) {
        }

        @Override
        public void sendTitle(UUID playerId, String titleKey, String subtitleKey,
                              int fadeInTicks, int stayTicks, int fadeOutTicks, Object... args) {
        }
    }
}
