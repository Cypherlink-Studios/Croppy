package dev.darkblade.croppy.api.i18n;

import java.util.Locale;

/**
 * Controls how custom item display names and lore are localized when constructing item stacks.
 */
public enum ItemLocaleMode {

    /**
     * Renders item names and lore on the server using the configured {@code locale.default}.
     * Guarantees identical item metadata across players and full MiniMessage fidelity.
     */
    SERVER_DEFAULT,

    /**
     * Compiles active locale catalogs into companion resource pack {@code lang/*.json} files and
     * builds items using style-preserving {@code Component.translatable} components with server-default fallbacks.
     */
    HYBRID_RESOURCE_PACK;

    public static ItemLocaleMode parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return SERVER_DEFAULT;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        return switch (normalized) {
            case "HYBRID_RESOURCE_PACK", "HYBRID", "RESOURCE_PACK" -> HYBRID_RESOURCE_PACK;
            default -> SERVER_DEFAULT;
        };
    }
}
