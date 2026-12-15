package dev.darkblade.croppy.platform.paper.station;

import dev.darkblade.croppy.api.station.StationDefinition;
import dev.darkblade.croppy.api.station.StationStateDefinition;
import dev.darkblade.croppy.api.station.visual.StationInteractionBox;
import dev.darkblade.croppy.api.station.visual.StationVisualDefinition;
import dev.darkblade.croppy.core.station.YamlStationLoader;
import dev.darkblade.croppy.platform.paper.station.display.PacketEventsStationRenderer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StationResourcesHitboxTest {

    @Test
    void allHiddenBaseBlockStationsDeclareMinimumBarrierClearanceHitbox() throws IOException {
        Path stationsDir = Path.of("src/main/resources/stations");
        assertTrue(Files.isDirectory(stationsDir), "Stations resource directory must exist: " + stationsDir);

        YamlStationLoader loader = new YamlStationLoader();
        float minSize = PacketEventsStationRenderer.MIN_BARRIER_INTERACTION_SIZE;

        List<Path> yamlFiles;
        try (Stream<Path> stream = Files.list(stationsDir)) {
            yamlFiles = stream
                    .filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml"))
                    .sorted()
                    .toList();
        }
        assertFalse(yamlFiles.isEmpty(), "Expected bundled station YAML definitions");

        for (Path yamlFile : yamlFiles) {
            StationDefinition def = loader.load(yamlFile);
            StationVisualDefinition visual = def.getVisualDefinition().orElse(null);
            if (visual == null || !visual.hideBaseBlock()) {
                continue;
            }

            StationInteractionBox baseBox = visual.getInteractionBox()
                    .orElseThrow(() -> new AssertionError(
                            def.key() + " has hide_base_block: true and must declare visual.interaction"));
            assertTrue(baseBox.width() >= minSize,
                    def.key() + " base interaction width must be >= " + minSize + ", got " + baseBox.width());
            assertTrue(baseBox.height() >= minSize,
                    def.key() + " base interaction height must be >= " + minSize + ", got " + baseBox.height());

            for (StationStateDefinition state : def.states()) {
                state.getHitbox().ifPresent(stateBox -> {
                    assertTrue(stateBox.width() >= minSize,
                            def.key() + " state '" + state.id() + "' hitbox width must be >= " + minSize + ", got " + stateBox.width());
                    assertTrue(stateBox.height() >= minSize,
                            def.key() + " state '" + state.id() + "' hitbox height must be >= " + minSize + ", got " + stateBox.height());
                });
            }
        }
    }
}
