package dev.darkblade.croppy.api.glyph;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.registry.Registry;
import dev.darkblade.croppy.api.registry.Service;

import java.util.Map;
import java.util.Optional;

/**
 * Registry managing all declarative bitmap {@link GlyphDefinition}s and their deterministically
 * assigned Unicode Private Use Area (PUA) codepoints.
 */
public interface GlyphRegistry extends Registry<GlyphDefinition>, Service {

    /**
     * Resolves the deterministically assigned Unicode PUA character for a registered glyph.
     *
     * @param key unique glyph key
     * @return assigned PUA character if registered, or empty if absent
     */
    Optional<Character> getCodepoint(Key key);

    /**
     * Returns an immutable, deterministically ordered snapshot mapping every registered glyph
     * {@link Key} to its assigned Unicode PUA character.
     *
     * @return unmodifiable map of glyph keys to PUA characters
     */
    Map<Key, Character> getAssignedCodepoints();
}
