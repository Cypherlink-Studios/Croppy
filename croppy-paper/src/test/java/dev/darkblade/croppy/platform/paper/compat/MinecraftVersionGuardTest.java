package dev.darkblade.croppy.platform.paper.compat;

import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.logging.LogLevel;
import dev.darkblade.croppy.platform.paper.compat.MinecraftVersionGuard.EvaluationResult;
import dev.darkblade.croppy.platform.paper.compat.MinecraftVersionGuard.EvaluationStatus;
import dev.darkblade.croppy.platform.paper.compat.MinecraftVersionGuard.MinecraftVersion;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MinecraftVersionGuardTest {

    @Test
    void testParseValidAndSuffixedVersions() {
        assertEquals(new MinecraftVersion(1, 21, 4), MinecraftVersionGuard.parse("1.21.4").orElseThrow());
        assertEquals(new MinecraftVersion(1, 21, 8), MinecraftVersionGuard.parse("1.21.8-R0.1-SNAPSHOT").orElseThrow());
        assertEquals(new MinecraftVersion(1, 21, 11), MinecraftVersionGuard.parse(" 1.21.11-pre1 ").orElseThrow());
        assertEquals(new MinecraftVersion(1, 21, 0), MinecraftVersionGuard.parse("1.21").orElseThrow());
    }

    @Test
    void testParseMalformedVersions() {
        assertTrue(MinecraftVersionGuard.parse(null).isEmpty());
        assertTrue(MinecraftVersionGuard.parse("").isEmpty());
        assertTrue(MinecraftVersionGuard.parse("   ").isEmpty());
        assertTrue(MinecraftVersionGuard.parse("unknown").isEmpty());
        assertTrue(MinecraftVersionGuard.parse("mc-1.21.4").isEmpty());
    }

    @Test
    void testSupportedRange1214To12111() {
        for (int patch = 4; patch <= 11; patch++) {
            EvaluationResult result = MinecraftVersionGuard.evaluate("1.21." + patch, true, "1.21." + patch);
            assertEquals(EvaluationStatus.SUPPORTED, result.status());
            assertFalse(result.shouldDisablePlugin());
            assertFalse(result.hasWarning());
        }
    }

    @Test
    void testPre1214RejectedAndDisablesPlugin() {
        for (String ver : List.of("1.20.6", "1.21", "1.21.1", "1.21.3")) {
            EvaluationResult result = MinecraftVersionGuard.evaluate(ver, true, ver);
            assertEquals(EvaluationStatus.UNSUPPORTED_TOO_OLD, result.status());
            assertTrue(result.shouldDisablePlugin());
            assertTrue(result.diagnosticMessage().contains("1.21.4"));
        }
    }

    @Test
    void testNewerThan12111EmitsNonFatalWarning() {
        EvaluationResult nextPatch = MinecraftVersionGuard.evaluate("1.21.12", true, "1.21.12");
        assertEquals(EvaluationStatus.UNTESTED_NEWER, nextPatch.status());
        assertFalse(nextPatch.shouldDisablePlugin());
        assertTrue(nextPatch.hasWarning());

        EvaluationResult nextMajor = MinecraftVersionGuard.evaluate("1.22.0", true, "1.22.0");
        assertEquals(EvaluationStatus.UNTESTED_NEWER, nextMajor.status());
        assertFalse(nextMajor.shouldDisablePlugin());
        assertTrue(nextMajor.hasWarning());
    }

    @Test
    void testMissingPacketEventsDisablesPlugin() {
        EvaluationResult result = MinecraftVersionGuard.evaluate("1.21.8", false, null);
        assertEquals(EvaluationStatus.SUPPORTED, result.status());
        assertTrue(result.shouldDisablePlugin());
        assertTrue(result.diagnosticMessage().contains("PacketEvents"));
    }

    @Test
    void testMalformedStringWithPacketEventsProducesUnknownWarning() {
        EvaluationResult result = MinecraftVersionGuard.evaluate("custom-dev-build", true, "1.21.8");
        assertEquals(EvaluationStatus.UNKNOWN, result.status());
        assertFalse(result.shouldDisablePlugin());
        assertTrue(result.hasWarning());
    }

    @Test
    void testLogAndCheckProceedLogsErrorsAndWarnings() {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        CroppyLogger logger = new CroppyLogger() {
            @Override public boolean isEnabled(LogLevel level, LogChannel channel) { return true; }
            @Override public void log(LogLevel level, LogChannel channel, String message) {
                if (level == LogLevel.WARN) warnings.add(message);
                if (level == LogLevel.ERROR) errors.add(message);
            }
            @Override public void log(LogLevel level, LogChannel channel, String message, Throwable throwable) {
                log(level, channel, message);
            }
        };

        assertTrue(MinecraftVersionGuard.logAndCheckProceed(
                MinecraftVersionGuard.evaluate("1.21.4", true, "1.21.4"), logger));
        assertTrue(errors.isEmpty());
        assertTrue(warnings.isEmpty());

        assertTrue(MinecraftVersionGuard.logAndCheckProceed(
                MinecraftVersionGuard.evaluate("1.21.12", true, "1.21.12"), logger));
        assertEquals(1, warnings.size());
        assertTrue(errors.isEmpty());

        assertFalse(MinecraftVersionGuard.logAndCheckProceed(
                MinecraftVersionGuard.evaluate("1.21.3", true, "1.21.3"), logger));
        assertEquals(1, errors.size());
    }
}
