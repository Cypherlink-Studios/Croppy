package dev.darkblade.croppy.api.item;

/**
 * Outcome status for synchronizing a single item stack.
 */
public enum ItemUpdateStatus {
    UPDATED,
    UNCHANGED,
    SKIPPED_NOT_CROPPY,
    SKIPPED_UNREGISTERED,
    FAILED
}
