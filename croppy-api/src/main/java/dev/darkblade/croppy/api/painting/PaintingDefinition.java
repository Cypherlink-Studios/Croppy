package dev.darkblade.croppy.api.painting;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.identifier.Keyed;

import java.util.Objects;
import java.util.Optional;

/**
 * Immutable definition representing a custom painting variant registered by Croppy or an addon.
 *
 * @param key unique namespaced identifier of the painting variant
 * @param assetId texture asset identifier under {@code assets/<ns>/textures/painting/<value>.png}
 * @param width painting width in blocks (1 through 16 inclusive)
 * @param height painting height in blocks (1 through 16 inclusive)
 * @param title optional MiniMessage formatted title displayed in tooltips
 * @param author optional MiniMessage formatted author displayed in tooltips
 * @param placeable whether the variant should be added to {@code #minecraft:placeable} for random vanilla placement
 */
public record PaintingDefinition(
        Key key,
        Key assetId,
        int width,
        int height,
        String title,
        String author,
        boolean placeable
) implements Keyed {

    public static final int MIN_SIZE = 1;
    public static final int MAX_SIZE = 16;

    public PaintingDefinition {
        Objects.requireNonNull(key, "key cannot be null");
        assetId = (assetId != null) ? assetId : key;
        if (width < MIN_SIZE || width > MAX_SIZE) {
            throw new IllegalArgumentException(
                    "Painting width must be between " + MIN_SIZE + " and " + MAX_SIZE + ", got " + width + " for " + key);
        }
        if (height < MIN_SIZE || height > MAX_SIZE) {
            throw new IllegalArgumentException(
                    "Painting height must be between " + MIN_SIZE + " and " + MAX_SIZE + ", got " + height + " for " + key);
        }
        title = (title != null && !title.isBlank()) ? title : null;
        author = (author != null && !author.isBlank()) ? author : null;
    }

    /**
     * Convenience constructor defaulting {@code placeable} to {@code false}.
     */
    public PaintingDefinition(
            Key key,
            Key assetId,
            int width,
            int height,
            String title,
            String author
    ) {
        this(key, assetId, width, height, title, author, false);
    }

    /**
     * Gets the optional MiniMessage formatted painting title.
     *
     * @return Optional containing the title, or empty if omitted
     */
    public Optional<String> getTitle() {
        return Optional.ofNullable(title);
    }

    /**
     * Gets the optional MiniMessage formatted painting author.
     *
     * @return Optional containing the author, or empty if omitted
     */
    public Optional<String> getAuthor() {
        return Optional.ofNullable(author);
    }

    @Override
    public Key getKey() {
        return key;
    }
}
