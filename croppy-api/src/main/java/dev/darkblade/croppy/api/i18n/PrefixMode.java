package dev.darkblade.croppy.api.i18n;

/**
 * Policy controlling which chat prefix is prepended to addon-sent prefixed messages.
 */
public enum PrefixMode {

    /**
     * Uses the addon's own {@code general.prefix} if defined and non-blank,
     * falling back to Croppy's {@code general.prefix}. Never stacks both prefixes.
     */
    ADDON_OR_CORE,

    /**
     * Always prepends Croppy's {@code general.prefix}.
     */
    CORE,

    /**
     * Sends the message without any prefix.
     */
    NONE
}
