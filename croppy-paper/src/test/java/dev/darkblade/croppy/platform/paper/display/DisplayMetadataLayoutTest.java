package dev.darkblade.croppy.platform.paper.display;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

class DisplayMetadataLayoutTest {

    @ParameterizedTest
    @EnumSource(
            value = ServerVersion.class,
            names = {
                    "V_1_21_4", "V_1_21_5", "V_1_21_6", "V_1_21_7",
                    "V_1_21_8", "V_1_21_9", "V_1_21_10", "V_1_21_11"
            }
    )
    void testAllSupported121VersionsResolveValidLayout(ServerVersion version) {
        DisplayMetadataLayout layout = DisplayMetadataLayout.forServerVersion(version);
        assertNotNull(layout);
        assertEquals(8, layout.interpolationStart());
        assertEquals(9, layout.interpolationDuration());
        assertEquals(11, layout.translation());
        assertEquals(12, layout.scale());
        assertEquals(13, layout.rotationLeft());
        assertEquals(14, layout.rotationRight());
        assertEquals(15, layout.billboard());
        assertEquals(16, layout.brightness());
        assertEquals(23, layout.itemStack());
        assertEquals(24, layout.itemTransform());
        assertEquals(23, layout.blockState());
        assertEquals(23, layout.text());
        assertEquals(24, layout.lineWidth());
        assertEquals(25, layout.backgroundColor());
        assertEquals(26, layout.textOpacity());
        assertEquals(27, layout.textFlags());
        assertEquals(8, layout.interactionWidth());
        assertEquals(9, layout.interactionHeight());
        assertEquals(10, layout.interactionResponse());
    }

    @Test
    void testNullAndErrorFallbackCleanly() {
        assertEquals(DisplayMetadataLayout.V_1_21_4_TO_1_21_11, DisplayMetadataLayout.forServerVersion(null));
        assertEquals(DisplayMetadataLayout.V_1_21_4_TO_1_21_11, DisplayMetadataLayout.forServerVersion(ServerVersion.ERROR));
        assertNotNull(DisplayMetadataLayout.current());
    }
}
