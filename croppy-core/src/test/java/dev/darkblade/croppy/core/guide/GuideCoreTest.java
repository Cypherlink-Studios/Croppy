package dev.darkblade.croppy.core.guide;

import dev.darkblade.croppy.api.guide.GuideDefinition;
import dev.darkblade.croppy.api.identifier.Key;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GuideCoreTest {

    @Test
    void ordersGuidesByOrderAscendingThenKey() {
        DefaultGuideRegistry registry = new DefaultGuideRegistry();
        registry.register(new GuideDefinition(Key.of("croppy", "z_last"), Key.of("croppy", "farming"), "Z", "", "Croppy", null, 20, List.of("p")));
        registry.register(new GuideDefinition(Key.of("croppy", "b_tie"), Key.of("croppy", "farming"), "B", "", "Croppy", null, 10, List.of("p")));
        registry.register(new GuideDefinition(Key.of("croppy", "a_tie"), Key.of("croppy", "general"), "A", "", "Croppy", null, 10, List.of("p")));

        List<Key> orderedKeys = registry.getOrdered().stream().map(GuideDefinition::getKey).toList();
        assertEquals(List.of(Key.of("croppy", "a_tie"), Key.of("croppy", "b_tie"), Key.of("croppy", "z_last")), orderedKeys);

        List<Key> farmingKeys = registry.getByCategory(Key.of("croppy", "farming")).stream().map(GuideDefinition::getKey).toList();
        assertEquals(List.of(Key.of("croppy", "b_tie"), Key.of("croppy", "z_last")), farmingKeys);
    }

    @Test
    void yamlLoaderParsesSingleAndMultiGuideDocuments() {
        YamlGuideLoader loader = new YamlGuideLoader();
        String singleYaml = """
                category: "farming"
                order: 15
                icon: "wooden_can"
                title: "<i18n:guide.farming.title>"
                subtitle: "<i18n:guide.farming.subtitle>"
                author: "Croppy"
                pages:
                  - "<i18n:guide.farming.page_1>"
                  -
                    - "Line 1"
                    - "Line 2"
                """;
        List<GuideDefinition> single = loader.load(
                new ByteArrayInputStream(singleYaml.getBytes(StandardCharsets.UTF_8)),
                "farming_basics.yml",
                "croppy"
        );
        assertEquals(1, single.size());
        GuideDefinition g = single.get(0);
        assertEquals(Key.of("croppy", "farming_basics"), g.key());
        assertEquals(Key.of("croppy", "farming"), g.category());
        assertEquals(Key.of("croppy", "wooden_can"), g.icon());
        assertEquals(15, g.order());
        assertEquals(2, g.pages().size());
        assertEquals("Line 1\nLine 2", g.pages().get(1));

        String multiYaml = """
                guides:
                  fermentation:
                    category: "winery:brewing"
                    icon: "minecraft:barrel"
                    title: "Fermentation"
                    pages:
                      - "Page A"
                """;
        List<GuideDefinition> multi = loader.load(
                new ByteArrayInputStream(multiYaml.getBytes(StandardCharsets.UTF_8)),
                "winery_guides.yml",
                "winery"
        );
        assertEquals(1, multi.size());
        assertEquals(Key.of("winery", "fermentation"), multi.get(0).key());
        assertEquals(Key.of("minecraft", "barrel"), multi.get(0).icon());
    }

    @Test
    void yamlLoaderRejectsMissingPages() {
        YamlGuideLoader loader = new YamlGuideLoader();
        String bad = """
                id: "broken"
                title: "No Pages"
                """;
        assertThrows(IllegalArgumentException.class, () -> loader.load(
                new ByteArrayInputStream(bad.getBytes(StandardCharsets.UTF_8)),
                "broken.yml",
                "croppy"
        ));
    }
}
