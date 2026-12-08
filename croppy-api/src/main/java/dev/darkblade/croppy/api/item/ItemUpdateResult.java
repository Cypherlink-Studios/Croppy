package dev.darkblade.croppy.api.item;

import java.util.Objects;

/**
 * Immutable summary of an item synchronization operation across one or more slots or players.
 */
public record ItemUpdateResult(
        int scanned,
        int updated,
        int unchanged,
        int skippedNotCroppy,
        int skippedUnregistered,
        int failed
) {

    public static final ItemUpdateResult EMPTY = new ItemUpdateResult(0, 0, 0, 0, 0, 0);

    public ItemUpdateResult {
        if (scanned < 0 || updated < 0 || unchanged < 0 || skippedNotCroppy < 0 || skippedUnregistered < 0 || failed < 0) {
            throw new IllegalArgumentException("ItemUpdateResult counts cannot be negative");
        }
    }

    public static ItemUpdateResult single(ItemUpdateStatus status) {
        Objects.requireNonNull(status, "status cannot be null");
        return switch (status) {
            case UPDATED -> new ItemUpdateResult(1, 1, 0, 0, 0, 0);
            case UNCHANGED -> new ItemUpdateResult(1, 0, 1, 0, 0, 0);
            case SKIPPED_NOT_CROPPY -> new ItemUpdateResult(1, 0, 0, 1, 0, 0);
            case SKIPPED_UNREGISTERED -> new ItemUpdateResult(1, 0, 0, 0, 1, 0);
            case FAILED -> new ItemUpdateResult(1, 0, 0, 0, 0, 1);
        };
    }

    public ItemUpdateResult merge(ItemUpdateResult other) {
        Objects.requireNonNull(other, "other cannot be null");
        return new ItemUpdateResult(
                this.scanned + other.scanned,
                this.updated + other.updated,
                this.unchanged + other.unchanged,
                this.skippedNotCroppy + other.skippedNotCroppy,
                this.skippedUnregistered + other.skippedUnregistered,
                this.failed + other.failed
        );
    }

    public int totalSkipped() {
        return skippedNotCroppy + skippedUnregistered;
    }

    public boolean hasUpdates() {
        return updated > 0;
    }
}
