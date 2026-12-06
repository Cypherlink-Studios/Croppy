package dev.darkblade.croppy.api.guide;

import dev.darkblade.croppy.api.identifier.Key;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GuideDefinitionTest {

    @Test
    void constructsValidGuideWithDefensivePageCopyAndDefaults() {
        List<String> mutablePages = new ArrayList<>(List.of("Page 1", "Page 2"));
        GuideDefinition guide = new GuideDefinition(
                Key.of("croppy", "getting_started"),
                Key.of("croppy", "getting_started"),
                "<gold>Getting Started</gold>",
                null,
                null,
                null,
                10,
                mutablePages
        );
        mutablePages.add("Injected");

        assertEquals(Key.of("croppy", "getting_started"), guide.getKey());
        assertEquals("", guide.subtitle());
        assertEquals(GuideDefinition.DEFAULT_AUTHOR, guide.author());
        assertEquals(GuideDefinition.DEFAULT_ICON, guide.icon());
        assertEquals(2, guide.pages().size());
    }

    @Test
    void rejectsBlankTitleOrEmptyPages() {
        assertThrows(IllegalArgumentException.class, () -> new GuideDefinition(
                Key.of("croppy", "bad"),
                Key.of("croppy", "general"),
                "   ",
                "",
                "Croppy",
                GuideDefinition.DEFAULT_ICON,
                0,
                List.of("Page 1")
        ));
        assertThrows(IllegalArgumentException.class, () -> new GuideDefinition(
                Key.of("croppy", "empty"),
                Key.of("croppy", "general"),
                "Valid Title",
                "",
                "Croppy",
                GuideDefinition.DEFAULT_ICON,
                0,
                List.of()
        ));
    }
}
