package dev.darkblade.croppy.core.glyph;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.identifier.Key;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultGlyphRegistryTest {

    private static GlyphDefinition glyph(String ns, String val) {
        return new GlyphDefinition(Key.of(ns, val), Key.of(ns, "gui/" + val), 16, 12, "[" + val + "]");
    }

    @Test
    void assignsDeterministicCodepointsRegardlessOfInsertionOrder() {
        DefaultGlyphRegistry regA = new DefaultGlyphRegistry();
        regA.register(glyph("winery", "barrel"));
        regA.register(glyph("croppy", "diagram"));
        regA.register(glyph("alpha", "icon"));

        DefaultGlyphRegistry regB = new DefaultGlyphRegistry();
        regB.register(glyph("alpha", "icon"));
        regB.register(glyph("winery", "barrel"));
        regB.register(glyph("croppy", "diagram"));

        assertEquals(regA.getAssignedCodepoints(), regB.getAssignedCodepoints());
        assertEquals(Optional.of((char) 0xE000), regA.getCodepoint(Key.of("alpha", "icon")));
        assertEquals(Optional.of((char) 0xE001), regA.getCodepoint(Key.of("croppy", "diagram")));
        assertEquals(Optional.of((char) 0xE002), regA.getCodepoint(Key.of("winery", "barrel")));
    }

    @Test
    void recomputesCodepointsOnUnregisterAndClear() {
        DefaultGlyphRegistry reg = new DefaultGlyphRegistry();
        reg.register(glyph("croppy", "a"));
        reg.register(glyph("croppy", "b"));
        reg.register(glyph("croppy", "c"));

        assertTrue(reg.unregister(Key.of("croppy", "b")));
        assertEquals(Optional.empty(), reg.getCodepoint(Key.of("croppy", "b")));
        assertEquals(Optional.of((char) 0xE000), reg.getCodepoint(Key.of("croppy", "a")));
        assertEquals(Optional.of((char) 0xE001), reg.getCodepoint(Key.of("croppy", "c")));

        int removed = reg.unregisterAll(def -> def.getKey().value().equals("a"));
        assertEquals(1, removed);
        assertEquals(Optional.of((char) 0xE000), reg.getCodepoint(Key.of("croppy", "c")));

        reg.clear();
        assertTrue(reg.getAssignedCodepoints().isEmpty());
        assertEquals(Optional.empty(), reg.getCodepoint(Key.of("croppy", "c")));
    }

    @Test
    void rejectsDuplicateRegistrationAndNeverEntersReservedShiftRanges() {
        DefaultGlyphRegistry reg = new DefaultGlyphRegistry();
        reg.register(glyph("croppy", "dup"));
        assertThrows(IllegalStateException.class, () -> reg.register(glyph("croppy", "dup")));

        // Verify reserved bounds invariant
        assertEquals(0xE000, DefaultGlyphRegistry.PUA_START);
        assertEquals(0xF6FF, DefaultGlyphRegistry.PUA_MAX_AVAILABLE);
        assertTrue(DefaultGlyphRegistry.PUA_MAX_AVAILABLE < 0xF700);
        assertFalse(reg.getAssignedCodepoints().values().stream().anyMatch(ch -> ch >= 0xF700 && ch <= 0xF8FF));
    }

    @Test
    void snapshotMapIsUnmodifiable() {
        DefaultGlyphRegistry reg = new DefaultGlyphRegistry();
        reg.register(glyph("croppy", "one"));
        Map<Key, Character> snapshot = reg.getAssignedCodepoints();
        assertThrows(UnsupportedOperationException.class, () -> snapshot.put(Key.of("croppy", "two"), '\uE005'));
    }
}
