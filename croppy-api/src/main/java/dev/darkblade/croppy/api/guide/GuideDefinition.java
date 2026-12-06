package dev.darkblade.croppy.api.guide;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.identifier.Keyed;

import java.util.List;
import java.util.Objects;

/**
 * Immutable definition of a declarative Compendium guide chapter rendered as an interactive
 * native Written Book opened from the Guides index GUI or {@code /croppy guide}.
 *
 * @param key      unique namespaced guide identifier (e.g., {@code croppy:getting_started})
 * @param category namespaced guide category identifier (e.g., {@code croppy:farming})
 * @param title    MiniMessage or {@code <i18n:...>} chapter display title
 * @param subtitle optional MiniMessage or {@code <i18n:...>} short description shown in the GUI index
 * @param author   book author name (defaults to {@code "Croppy"})
 * @param icon     item key or vanilla material key rendered on the chapter card in the GUI index
 * @param order    sort priority in the chapter index (ascending, ties broken by {@code key})
 * @param pages    ordered list of MiniMessage / {@code <i18n:...>} book page templates (at least 1 page)
 */
public record GuideDefinition(
        Key key,
        Key category,
        String title,
        String subtitle,
        String author,
        Key icon,
        int order,
        List<String> pages
) implements Keyed {

    /**
     * Default icon key when none is explicitly configured.
     */
    public static final Key DEFAULT_ICON = Key.of("minecraft", "writable_book");

    /**
     * Default author string for core guide chapters.
     */
    public static final String DEFAULT_AUTHOR = "Croppy";

    public GuideDefinition {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(category, "category cannot be null");
        Objects.requireNonNull(title, "title cannot be null");
        if (title.isBlank()) {
            throw new IllegalArgumentException("Guide '" + key + "' title cannot be blank");
        }
        subtitle = (subtitle == null) ? "" : subtitle;
        author = (author == null || author.isBlank()) ? DEFAULT_AUTHOR : author;
        icon = (icon == null) ? DEFAULT_ICON : icon;
        Objects.requireNonNull(pages, "pages cannot be null");
        if (pages.isEmpty()) {
            throw new IllegalArgumentException("Guide '" + key + "' must define at least one page");
        }
        for (int i = 0; i < pages.size(); i++) {
            if (pages.get(i) == null) {
                throw new IllegalArgumentException("Guide '" + key + "' contains null page at index " + i);
            }
        }
        pages = List.copyOf(pages);
    }

    @Override
    public Key getKey() {
        return key;
    }
}
