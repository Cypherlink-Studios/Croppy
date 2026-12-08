package dev.darkblade.croppy.api.item;

/**
 * Configuration options controlling state-preserving item stack synchronization.
 *
 * @param preserveVanillaMetadata whether to preserve vanilla enchantments and damage (when compatible)
 * @param preserveForeignPdc      whether to preserve non-Croppy / non-contributor PDC entries verbatim
 * @param overwriteDisplayAndLore whether to overwrite display name and lore from current definition and contributors
 */
public record ItemUpdateOptions(
        boolean preserveVanillaMetadata,
        boolean preserveForeignPdc,
        boolean overwriteDisplayAndLore
) {
    public static final ItemUpdateOptions DEFAULT = new ItemUpdateOptions(true, true, true);
}
