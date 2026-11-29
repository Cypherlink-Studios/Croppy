package dev.darkblade.croppy.platform.paper.resourcepack;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.logging.LogLevel;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PaperResourcePackServiceTest {

    @ParameterizedTest
    @EnumSource(
            value = ClientVersion.class,
            names = {"V_1_21_4", "V_1_21_5", "V_1_21_6", "V_1_21_7", "V_1_21_9", "V_1_21_11"}
    )
    void testSupportedClientVersions1214To12111(ClientVersion version) {
        assertTrue(PaperResourcePackService.isClientVersionSupported(version));

        List<String> warnings = new ArrayList<>();
        CroppyLogger logger = captureWarnings(warnings);
        Player player = mockPlayer("ModernPlayer");

        assertTrue(PaperResourcePackService.checkClientCompatibility(player, p -> version, logger));
        assertTrue(warnings.isEmpty());
    }

    @ParameterizedTest
    @EnumSource(
            value = ClientVersion.class,
            names = {"V_1_20_5", "V_1_21", "V_1_21_2", "LOWER_THAN_SUPPORTED_VERSIONS"}
    )
    void testUnsupportedPre1214ClientsLogWarningAndSkip(ClientVersion version) {
        assertFalse(PaperResourcePackService.isClientVersionSupported(version));

        List<String> warnings = new ArrayList<>();
        CroppyLogger logger = captureWarnings(warnings);
        Player player = mockPlayer("LegacyPlayer");

        assertFalse(PaperResourcePackService.checkClientCompatibility(player, p -> version, logger));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("LegacyPlayer"));
        assertTrue(warnings.get(0).contains("< 1.21.4"));
    }

    @Test
    void testUnknownOrHigherClientVersionsPassGracefully() {
        assertTrue(PaperResourcePackService.isClientVersionSupported(null));
        assertTrue(PaperResourcePackService.isClientVersionSupported(ClientVersion.UNKNOWN));
        assertTrue(PaperResourcePackService.isClientVersionSupported(ClientVersion.HIGHER_THAN_SUPPORTED_VERSIONS));
    }

    private static Player mockPlayer(String name) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> "getName".equals(method.getName()) ? name : null
        );
    }

    private static CroppyLogger captureWarnings(List<String> warnings) {
        return new CroppyLogger() {
            @Override public boolean isEnabled(LogLevel level, LogChannel channel) { return true; }
            @Override public void log(LogLevel level, LogChannel channel, String message) {
                if (level == LogLevel.WARN) warnings.add(message);
            }
            @Override public void log(LogLevel level, LogChannel channel, String message, Throwable throwable) {
                log(level, channel, message);
            }
        };
    }
}
