package dev.darkblade.croppy.platform.paper;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;
import io.papermc.paper.registry.data.PaintingVariantRegistryEntry;
import io.papermc.paper.registry.event.RegistryEventProvider;
import io.papermc.paper.registry.event.RegistryFreezeEvent;
import io.papermc.paper.registry.event.WritableRegistry;
import org.bukkit.Art;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.*;

@SuppressWarnings({"UnstableApiUsage", "unchecked"})
class CroppyBootstrapTest {

    @Test
    @DisplayName("Falls back to freeze() on Paper 1.21.4 RegistryEventProvider")
    void testResolvePaintingRegistryEventTypeUsesFreezeOn1214() throws Exception {
        LifecycleEventType.Prioritizable<BootstrapContext, RegistryFreezeEvent<Art, PaintingVariantRegistryEntry.Builder>> expectedType =
                (LifecycleEventType.Prioritizable<BootstrapContext, RegistryFreezeEvent<Art, PaintingVariantRegistryEntry.Builder>>)
                        Proxy.newProxyInstance(
                                LifecycleEventType.Prioritizable.class.getClassLoader(),
                                new Class<?>[]{LifecycleEventType.Prioritizable.class},
                                (proxy, method, args) -> null
                        );

        RegistryEventProvider<Art, PaintingVariantRegistryEntry.Builder> provider =
                (RegistryEventProvider<Art, PaintingVariantRegistryEntry.Builder>) Proxy.newProxyInstance(
                        RegistryEventProvider.class.getClassLoader(),
                        new Class<?>[]{RegistryEventProvider.class},
                        (proxy, method, args) -> "freeze".equals(method.getName()) ? expectedType : null
                );

        var resolved = CroppyBootstrap.resolvePaintingRegistryEventType(provider);
        assertSame(expectedType, resolved);
    }

    @Test
    @DisplayName("Extracts WritableRegistry directly from RegistryFreezeEvent")
    void testResolveWritableRegistryFromFreezeEvent() throws Exception {
        WritableRegistry<Art, PaintingVariantRegistryEntry.Builder> expectedRegistry =
                (WritableRegistry<Art, PaintingVariantRegistryEntry.Builder>) Proxy.newProxyInstance(
                        WritableRegistry.class.getClassLoader(),
                        new Class<?>[]{WritableRegistry.class},
                        (proxy, method, args) -> null
                );

        RegistryFreezeEvent<Art, PaintingVariantRegistryEntry.Builder> freezeEvent =
                (RegistryFreezeEvent<Art, PaintingVariantRegistryEntry.Builder>) Proxy.newProxyInstance(
                        RegistryFreezeEvent.class.getClassLoader(),
                        new Class<?>[]{RegistryFreezeEvent.class},
                        (proxy, method, args) -> "registry".equals(method.getName()) ? expectedRegistry : null
                );

        assertSame(expectedRegistry, CroppyBootstrap.resolveWritableRegistry(freezeEvent));
    }

    @Test
    @DisplayName("Builds client-translatable painting title/author components with fallback and style")
    void testBuildPaintingTextComponent() {
        net.kyori.adventure.text.Component title = CroppyBootstrap.buildPaintingTextComponent(
                dev.darkblade.croppy.api.identifier.Key.of("croppy_paintings", "asado_evening"),
                "title",
                "<red>Asado Evening</red>"
        );
        assertInstanceOf(net.kyori.adventure.text.TranslatableComponent.class, title);
        net.kyori.adventure.text.TranslatableComponent tc = (net.kyori.adventure.text.TranslatableComponent) title;
        assertEquals("painting.croppy_paintings.asado_evening.title", tc.key());
        assertEquals("Asado Evening", tc.fallback());
        assertEquals(net.kyori.adventure.text.format.NamedTextColor.RED, tc.color());
    }
}
