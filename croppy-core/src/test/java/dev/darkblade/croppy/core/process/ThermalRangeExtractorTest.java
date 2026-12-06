package dev.darkblade.croppy.core.process;

import dev.darkblade.croppy.api.expression.Expression;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.process.PhaseDefinition;
import dev.darkblade.croppy.api.process.ProcessDefinition;
import dev.darkblade.croppy.api.process.ThermalRange;
import dev.darkblade.croppy.core.expression.ExpressionCompiler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ThermalRangeExtractorTest {

    @Test
    @DisplayName("Extracts lower-bound temperature constraint")
    void extractsLowerBound() {
        Expression expr = ExpressionCompiler.compile("station.temperature >= 120");
        Optional<ThermalRange> range = ThermalRangeExtractor.extract(expr);

        assertTrue(range.isPresent());
        assertEquals(Optional.of(120.0), range.get().getMinTemp());
        assertTrue(range.get().minInclusive());
        assertTrue(range.get().getMaxTemp().isEmpty());
        assertEquals(">= 120°C", range.get().format());
    }

    @Test
    @DisplayName("Extracts upper-bound and strict thermal constraints")
    void extractsUpperBoundAndThermalTempVar() {
        Optional<ThermalRange> upper = ThermalRangeExtractor.extract(ExpressionCompiler.compile("thermal.temp <= 40"));
        assertTrue(upper.isPresent());
        assertEquals("<= 40°C", upper.get().format());

        Optional<ThermalRange> strict = ThermalRangeExtractor.extract(ExpressionCompiler.compile("station.temperature > 95.5"));
        assertTrue(strict.isPresent());
        assertFalse(strict.get().minInclusive());
        assertEquals("> 95.5°C", strict.get().format());
    }

    @Test
    @DisplayName("Extracts bounded temperature range from AND expression")
    void extractsBoundedRange() {
        Expression expr = ExpressionCompiler.compile("station.temperature >= 70 && station.temperature <= 85");
        Optional<ThermalRange> range = ThermalRangeExtractor.extract(expr);

        assertTrue(range.isPresent());
        assertEquals(Optional.of(70.0), range.get().getMinTemp());
        assertEquals(Optional.of(85.0), range.get().getMaxTemp());
        assertEquals("70°C - 85°C", range.get().format());
    }

    @Test
    @DisplayName("Extracts inverted operand order and negative temperatures")
    void extractsInvertedAndNegativeBounds() {
        Optional<ThermalRange> inverted = ThermalRangeExtractor.extract(ExpressionCompiler.compile("120 <= station.temperature"));
        assertTrue(inverted.isPresent());
        assertEquals(">= 120°C", inverted.get().format());

        Optional<ThermalRange> negative = ThermalRangeExtractor.extract(ExpressionCompiler.compile("station.temperature >= -5 && station.temperature <= 4"));
        assertTrue(negative.isPresent());
        assertEquals("-5°C - 4°C", negative.get().format());
    }

    @Test
    @DisplayName("Combines process start conditions and phase conditions into effective thermal range")
    void extractsProcessRangeAcrossStartAndPhases() {
        ProcessDefinition process = new ProcessDefinition(
                Key.of("croppy", "mate_steep"),
                "Mate Steep",
                Key.of("croppy", "cooking_pot"),
                List.of(),
                ExpressionCompiler.compile("station.temperature >= 70"),
                List.of(
                        PhaseDefinition.timed("steep", 200, ExpressionCompiler.compile("station.temperature >= 70 && station.temperature <= 85"))
                ),
                null,
                null,
                1,
                Map.of()
        );

        Optional<ThermalRange> range = ThermalRangeExtractor.extractProcessRange(process);
        assertTrue(range.isPresent());
        assertEquals("70°C - 85°C", range.get().format());
    }

    @Test
    @DisplayName("Returns empty for non-thermal, literal, and disjunctive expressions")
    void ignoresNonThermalOrDisjunctiveExpressions() {
        assertTrue(ThermalRangeExtractor.extract(Expression.ALWAYS_TRUE).isEmpty());
        assertTrue(ThermalRangeExtractor.extract(ExpressionCompiler.compile("false")).isEmpty());
        assertTrue(ThermalRangeExtractor.extract(ExpressionCompiler.compile("storage.has_inputs == true")).isEmpty());
        assertTrue(ThermalRangeExtractor.extract(ExpressionCompiler.compile("station.temperature <= 10 || station.temperature >= 100")).isEmpty());
    }
}
