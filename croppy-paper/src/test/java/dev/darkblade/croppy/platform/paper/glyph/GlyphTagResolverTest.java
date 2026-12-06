package dev.darkblade.croppy.platform.paper.glyph;

import dev.darkblade.croppy.api.glyph.GlyphDefinition;
import dev.darkblade.croppy.api.glyph.GlyphDisplayMode;
import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.i18n.MessageKey;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.resourcepack.PackBuildResult;
import dev.darkblade.croppy.api.resourcepack.ResourcePackService;
import dev.darkblade.croppy.core.glyph.DefaultGlyphRegistry;
import dev.darkblade.croppy.core.glyph.GlyphFontCompiler;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlyphTagResolverTest {

    private DefaultGlyphRegistry registry;
    private MiniMessage miniMessage;

    @BeforeEach
    void setUp() {
        registry = new DefaultGlyphRegistry();
        registry.register(new GlyphDefinition(
                Key.of("croppy", "guide/watering"),
                Key.of("croppy", "gui/guides/watering"),
                48,
                40,
                "<aqua>[Watering Diagram]</aqua>"
        ));
        registry.register(new GlyphDefinition(
                Key.of("winery", "barrel"),
                Key.of("winery", "gui/barrel"),
                16,
                12,
                "<gold>[Barrel]</gold>"
        ));
        miniMessage = MiniMessage.miniMessage();
    }

    @Test
    void rendersActiveGlyphInIsolatedWhiteWithoutLeakingColor() {
        TagResolver resolver = GlyphTagResolver.create(registry, true);
        Component rendered = miniMessage.deserialize(
                "<gray>Before <glyph:croppy:guide/watering> After</gray>", resolver);

        char expectedChar = registry.getCodepoint(Key.of("croppy", "guide/watering")).orElseThrow();
        List<TextComponent> leaves = collectTextNodes(rendered);

        TextComponent glyphNode = leaves.stream()
                .filter(c -> c.content().equals(String.valueOf(expectedChar)))
                .findFirst()
                .orElse(null);

        assertNotNull(glyphNode, "Expected glyph PUA node in component tree");
        assertEquals(GlyphTagResolver.GLYPH_FONT, glyphNode.font());
        assertEquals(NamedTextColor.WHITE, glyphNode.color());

        // Surrounding parent retains GRAY
        assertEquals(NamedTextColor.GRAY, rendered.color());
        String plain = PlainTextComponentSerializer.plainText().serialize(rendered);
        assertEquals("Before " + expectedChar + " After", plain);
    }

    @Test
    void resolvesUnnamespacedGlyphUsingDefaultNamespace() {
        TagResolver resolver = GlyphTagResolver.create(registry, true, "winery", miniMessage);
        Component rendered = miniMessage.deserialize("<glyph:barrel>", resolver);
        char expected = registry.getCodepoint(Key.of("winery", "barrel")).orElseThrow();
        assertEquals(String.valueOf(expected), PlainTextComponentSerializer.plainText().serialize(rendered));
    }

    @Test
    void rendersFallbackAndOmitsShiftWhenGlyphsInactive() {
        TagResolver resolver = GlyphTagResolver.create(registry, false);
        Component rendered = miniMessage.deserialize(
                "<shift:16><glyph:croppy:guide/watering> Info", resolver);

        String plain = PlainTextComponentSerializer.plainText().serialize(rendered);
        assertEquals("[Watering Diagram] Info", plain);
    }

    @Test
    void rendersPixelShiftInGlyphFontWhenActive() {
        TagResolver resolver = GlyphTagResolver.create(registry, true);
        Component rendered = miniMessage.deserialize("<shift:-13><shift:24>", resolver);

        String plain = PlainTextComponentSerializer.plainText().serialize(rendered);
        assertEquals(GlyphFontCompiler.encodeShift(-13) + GlyphFontCompiler.encodeShift(24), plain);
        List<TextComponent> leaves = collectTextNodes(rendered);
        assertTrue(leaves.stream().anyMatch(c -> GlyphTagResolver.GLYPH_FONT.equals(c.font())));
    }

    @Test
    void handlesUnknownGlyphAndInvalidShiftGracefully() {
        TagResolver resolver = GlyphTagResolver.create(registry, true);
        Component rendered = miniMessage.deserialize(
                "Start<glyph:croppy:does_not_exist><shift:notanumber>End", resolver);
        assertEquals("StartEnd", PlainTextComponentSerializer.plainText().serialize(rendered));
    }

    @Test
    void preventsGlyphInjectionViaUnparsedDynamicPlaceholder() {
        TagResolver resolver = TagResolver.resolver(
                GlyphTagResolver.create(registry, true),
                Placeholder.unparsed("user", "<glyph:croppy:guide/watering>")
        );
        Component rendered = miniMessage.deserialize("Said: <user>", resolver);
        assertEquals("Said: <glyph:croppy:guide/watering>",
                PlainTextComponentSerializer.plainText().serialize(rendered));
    }

    @Test
    void messageServiceRespectsDisplayModesAndPerPlayerPackState() {
        DefaultMessageCatalog catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        catalog.setCatalogs(Map.of(LocaleRef.EN_US, Map.of(
                "guide.sample", "Icon: <glyph:croppy:guide/watering>"
        )));
        PaperMessageService service = new PaperMessageService(catalog, NoOpCroppyLogger.INSTANCE);

        UUID loadedPlayer = UUID.randomUUID();
        UUID declinedPlayer = UUID.randomUUID();
        Set<UUID> loadedSet = Set.of(loadedPlayer);
        ResourcePackService stubPackService = new ResourcePackService() {
            @Override public CompletableFuture<PackBuildResult> buildPackAsync() { return CompletableFuture.completedFuture(null); }
            @Override public Optional<PackBuildResult> getActivePack() { return Optional.empty(); }
            @Override public boolean sendPack(UUID playerUniqueId) { return false; }
            @Override public int sendPackToAll() { return 0; }
            @Override public boolean hasLoadedPack(UUID playerUniqueId) { return loadedSet.contains(playerUniqueId); }
        };

        AtomicReference<GlyphDisplayMode> modeRef = new AtomicReference<>(GlyphDisplayMode.AUTO);
        service.configureGlyphs(registry, () -> stubPackService, modeRef::get);

        char expectedChar = registry.getCodepoint(Key.of("croppy", "guide/watering")).orElseThrow();
        MessageKey msgKey = MessageKey.of("guide.sample");

        // AUTO: loaded player gets glyph, declined player & null (console) get fallback
        assertTrue(service.shouldUseGlyphs(loadedPlayer));
        assertFalse(service.shouldUseGlyphs(declinedPlayer));
        assertFalse(service.shouldUseGlyphs((UUID) null));

        assertEquals("Icon: " + expectedChar, PlainTextComponentSerializer.plainText().serialize(
                service.renderWithReplacements(loadedPlayer, LocaleRef.EN_US, msgKey, Map.of())));
        assertEquals("Icon: [Watering Diagram]", PlainTextComponentSerializer.plainText().serialize(
                service.renderWithReplacements(declinedPlayer, LocaleRef.EN_US, msgKey, Map.of())));

        // ALWAYS_GLYPH: everyone gets glyph
        modeRef.set(GlyphDisplayMode.ALWAYS_GLYPH);
        assertEquals("Icon: " + expectedChar, PlainTextComponentSerializer.plainText().serialize(
                service.renderWithReplacements(declinedPlayer, LocaleRef.EN_US, msgKey, Map.of())));

        // ALWAYS_FALLBACK: everyone gets fallback
        modeRef.set(GlyphDisplayMode.ALWAYS_FALLBACK);
        assertEquals("Icon: [Watering Diagram]", PlainTextComponentSerializer.plainText().serialize(
                service.renderWithReplacements(loadedPlayer, LocaleRef.EN_US, msgKey, Map.of())));
    }

    private static List<TextComponent> collectTextNodes(Component root) {
        List<TextComponent> result = new ArrayList<>();
        if (root instanceof TextComponent tc && !tc.content().isEmpty()) {
            result.add(tc);
        }
        for (Component child : root.children()) {
            result.addAll(collectTextNodes(child));
        }
        return result;
    }
}
