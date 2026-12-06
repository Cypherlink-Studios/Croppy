package dev.darkblade.croppy.api.process;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ThermalRangeTest {

    @Test
    @DisplayName("Formats lower, upper, bounded, and exact thermal ranges cleanly")
    void formatsRanges() {
        assertEquals(">= 120°C", ThermalRange.atLeast(120.0).format());
        assertEquals("> 120.5°C", ThermalRange.above(120.5).format());
        assertEquals("<= 40°C", ThermalRange.atMost(40.0).format());
        assertEquals("< 35.5°C", ThermalRange.below(35.5).format());
        assertEquals("70°C - 85°C", ThermalRange.between(70.0, 85.0).format());
        assertEquals("= 100°C", ThermalRange.exact(100.0).format());
    }

    @Test
    @DisplayName("Merges two thermal ranges by taking the tighter intersection")
    void mergesTighterBounds() {
        ThermalRange lower = ThermalRange.atLeast(70.0);
        ThermalRange upper = ThermalRange.atMost(85.0);
        ThermalRange combined = lower.merge(upper);

        assertEquals(Optional.of(70.0), combined.getMinTemp());
        assertTrue(combined.minInclusive());
        assertEquals(Optional.of(85.0), combined.getMaxTemp());
        assertTrue(combined.maxInclusive());
        assertEquals("70°C - 85°C", combined.format());

        ThermalRange tighter = combined.merge(ThermalRange.above(70.0)).merge(ThermalRange.atMost(80.0));
        assertEquals(Optional.of(70.0), tighter.getMinTemp());
        assertFalse(tighter.minInclusive());
        assertEquals(Optional.of(80.0), tighter.getMaxTemp());
        assertTrue(tighter.maxInclusive());
    }

    @Test
    @DisplayName("Rejects empty or non-finite bounds")
    void rejectsInvalidBounds() {
        assertThrows(IllegalArgumentException.class, () -> new ThermalRange(null, true, null, true));
        assertThrows(IllegalArgumentException.class, () -> ThermalRange.atLeast(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> ThermalRange.atMost(Double.POSITIVE_INFINITY));
    }
}
