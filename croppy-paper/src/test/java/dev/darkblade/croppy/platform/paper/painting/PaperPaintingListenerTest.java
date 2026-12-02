package dev.darkblade.croppy.platform.paper.painting;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.core.i18n.DefaultMessageCatalog;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import org.bukkit.Art;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Painting;
import org.bukkit.entity.Player;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class PaperPaintingListenerTest {

    @Test
    @DisplayName("Applies targeted Art variant when painting has sufficient wall space")
    void testTargetedPlacementSuccess() {
        Key variantKey = Key.of("winery", "vineyard_harvest");
        AtomicReference<Art> appliedArt = new AtomicReference<>();
        AtomicBoolean forced = new AtomicBoolean(true);

        Art targetArt = mockArt(2, 2);
        Painting painting = mockPainting(art -> {
            appliedArt.set(art);
            return true;
        }, forced);

        PaperPaintingListener listener = new PaperPaintingListener(
                stubFactory(Optional.of(variantKey)),
                null,
                NoOpCroppyLogger.INSTANCE,
                k -> variantKey.equals(k) ? targetArt : null
        );

        HangingPlaceEvent event = new HangingPlaceEvent(
                painting, mockPlayer(new ArrayList<>()), mockBlock(), BlockFace.NORTH, EquipmentSlot.HAND, null);
        listener.onHangingPlace(event);

        assertFalse(event.isCancelled());
        assertSame(targetArt, appliedArt.get());
        assertFalse(forced.get(), "setArt should check wall space with force=false");
    }

    @Test
    @DisplayName("Cancels placement and notifies player when wall space is insufficient")
    void testInsufficientWallSpaceCancelsAndNotifies() {
        Key variantKey = Key.of("winery", "large_mural");
        Art targetArt = mockArt(4, 3);
        Painting painting = mockPainting(art -> false, new AtomicBoolean());
        List<String> sentMessages = new ArrayList<>();

        DefaultMessageCatalog catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        catalog.setNamespaceCatalogs("croppy", Map.of(LocaleRef.EN_US, Map.of(
                "general.prefix", "[Croppy] ",
                "painting.place.not-enough-space", "No space for <width>x<height>"
        )));
        PaperMessageService messageService = new PaperMessageService(catalog, NoOpCroppyLogger.INSTANCE);

        PaperPaintingListener listener = new PaperPaintingListener(
                stubFactory(Optional.of(variantKey)),
                messageService,
                NoOpCroppyLogger.INSTANCE,
                k -> targetArt
        );

        HangingPlaceEvent event = new HangingPlaceEvent(
                painting, mockPlayer(sentMessages), mockBlock(), BlockFace.NORTH, EquipmentSlot.HAND, null);
        listener.onHangingPlace(event);

        assertTrue(event.isCancelled());
        assertEquals(1, sentMessages.size());
        assertTrue(sentMessages.getFirst().contains("4x3"));
    }

    @Test
    @DisplayName("Cancels placement when bound painting variant is not registered")
    void testMissingVariantCancels() {
        Key variantKey = Key.of("winery", "unregistered");
        Painting painting = mockPainting(art -> true, new AtomicBoolean());
        List<String> sentMessages = new ArrayList<>();

        DefaultMessageCatalog catalog = new DefaultMessageCatalog(LocaleRef.EN_US, LocaleRef.EN_US);
        catalog.setNamespaceCatalogs("croppy", Map.of(LocaleRef.EN_US, Map.of(
                "general.prefix", "[Croppy] ",
                "painting.place.missing-variant", "Missing <variant>"
        )));
        PaperMessageService messageService = new PaperMessageService(catalog, NoOpCroppyLogger.INSTANCE);

        PaperPaintingListener listener = new PaperPaintingListener(
                stubFactory(Optional.of(variantKey)),
                messageService,
                NoOpCroppyLogger.INSTANCE,
                k -> null
        );

        HangingPlaceEvent event = new HangingPlaceEvent(
                painting, mockPlayer(sentMessages), mockBlock(), BlockFace.NORTH, EquipmentSlot.HAND, null);
        listener.onHangingPlace(event);

        assertTrue(event.isCancelled());
        assertEquals(1, sentMessages.size());
        assertTrue(sentMessages.getFirst().contains("winery:unregistered"));
    }

    private static ItemFactory stubFactory(Optional<Key> variant) {
        return new ItemFactory(null, null, new DefaultItemRegistry()) {
            @Override
            public Optional<Key> extractPaintingVariant(ItemStack stack) {
                return variant;
            }
        };
    }

    private static Art mockArt(int width, int height) {
        return (Art) Proxy.newProxyInstance(
                Art.class.getClassLoader(),
                new Class<?>[]{Art.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getBlockWidth" -> width;
                    case "getBlockHeight" -> height;
                    default -> null;
                }
        );
    }

    private static Painting mockPainting(java.util.function.Predicate<Art> setArtResult, AtomicBoolean forcedCapture) {
        return (Painting) Proxy.newProxyInstance(
                Painting.class.getClassLoader(),
                new Class<?>[]{Painting.class},
                (proxy, method, args) -> {
                    if ("setArt".equals(method.getName()) && args != null && args.length >= 1) {
                        if (args.length == 2 && args[1] instanceof Boolean b) {
                            forcedCapture.set(b);
                        }
                        return setArtResult.test((Art) args[0]);
                    }
                    return null;
                }
        );
    }

    private static Player mockPlayer(List<String> messages) {
        return (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[]{Player.class},
                (proxy, method, args) -> {
                    if ("sendMessage".equals(method.getName()) && args != null && args.length == 1
                            && args[0] instanceof net.kyori.adventure.text.Component c) {
                        messages.add(net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                                .plainText().serialize(c));
                        return null;
                    }
                    if ("locale".equals(method.getName())) {
                        return java.util.Locale.US;
                    }
                    return null;
                }
        );
    }

    private static Block mockBlock() {
        return (Block) Proxy.newProxyInstance(
                Block.class.getClassLoader(),
                new Class<?>[]{Block.class},
                (proxy, method, args) -> null
        );
    }
}
