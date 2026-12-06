package dev.darkblade.croppy.core.glyph;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.glyph.GlyphRegistry;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.core.registry.SimpleRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Thread-safe default in-memory implementation of {@link GlyphRegistry}.
 *
 * <p>Assigns deterministic Unicode Private Use Area (PUA) codepoints starting at {@code U+E000}
 * in lexicographical {@link Key} order, strictly avoiding reserved shift ranges
 * {@code U+F700–U+F7FF} ({@code croppy:glyphs} space provider) and {@code U+F800–U+F8FF}
 * ({@code croppy:default} negative-space provider).
 */
public final class DefaultGlyphRegistry extends SimpleRegistry<GlyphDefinition> implements GlyphRegistry {

    /**
     * First Unicode BMP Private Use Area codepoint available for custom bitmap glyphs.
     */
    public static final int PUA_START = 0xE000;

    /**
     * Last Unicode BMP Private Use Area codepoint available before reserved shift ranges
     * ({@code U+F700–U+F7FF} and {@code U+F800–U+F8FF}).
     */
    public static final int PUA_MAX_AVAILABLE = 0xF6FF;

    /**
     * Maximum number of simultaneously registered bitmap glyphs ({@code 5,888}).
     */
    public static final int MAX_CAPACITY = PUA_MAX_AVAILABLE - PUA_START + 1;

    private final Object codepointLock = new Object();
    private volatile Map<Key, Character> codepointSnapshot = Map.of();

    @Override
    public void register(GlyphDefinition entry) {
        synchronized (codepointLock) {
            if (size() >= MAX_CAPACITY && (entry == null || !contains(entry.getKey()))) {
                throw new IllegalStateException(
                        "GlyphRegistry PUA capacity exceeded (max " + MAX_CAPACITY + " glyphs in U+E000..U+F6FF)");
            }
            super.register(entry);
            rebuildCodepointsLocked();
        }
    }

    @Override
    public boolean unregister(Key key) {
        synchronized (codepointLock) {
            boolean removed = super.unregister(key);
            if (removed) {
                rebuildCodepointsLocked();
            }
            return removed;
        }
    }

    @Override
    public int unregisterAll(Predicate<GlyphDefinition> filter) {
        synchronized (codepointLock) {
            int removed = super.unregisterAll(filter);
            if (removed > 0) {
                rebuildCodepointsLocked();
            }
            return removed;
        }
    }

    @Override
    public void clear() {
        synchronized (codepointLock) {
            super.clear();
            this.codepointSnapshot = Map.of();
        }
    }

    @Override
    public Optional<Character> getCodepoint(Key key) {
        if (key == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(codepointSnapshot.get(key));
    }

    @Override
    public Map<Key, Character> getAssignedCodepoints() {
        return codepointSnapshot;
    }

    private void rebuildCodepointsLocked() {
        List<Key> sortedKeys = new ArrayList<>();
        for (GlyphDefinition def : values()) {
            sortedKeys.add(def.getKey());
        }
        sortedKeys.sort(Comparator.naturalOrder());

        Map<Key, Character> assigned = new LinkedHashMap<>(sortedKeys.size());
        int nextCodepoint = PUA_START;
        for (Key key : sortedKeys) {
            if (nextCodepoint > PUA_MAX_AVAILABLE) {
                throw new IllegalStateException(
                        "GlyphRegistry PUA capacity exceeded while assigning codepoint for '" + key + "'");
            }
            assigned.put(key, (char) nextCodepoint);
            nextCodepoint++;
        }
        this.codepointSnapshot = Collections.unmodifiableMap(assigned);
    }
}
