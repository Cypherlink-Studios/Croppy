package dev.darkblade.croppy.platform.paper;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEvent;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;
import io.papermc.paper.registry.data.PaintingVariantRegistryEntry;
import io.papermc.paper.registry.event.RegistryEventProvider;
import io.papermc.paper.registry.event.WritableRegistry;
import org.bukkit.Art;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.*;

@SuppressWarnings({"UnstableApiUsage", "unchecked"})
class CroppyBootstrapTest {

    @Test
    @DisplayName("Resolves the painting registry event provider method for the active Paper API")
    void testResolvePaintingRegistryEventTypeUsesActiveApi() throws Exception {
        LifecycleEventType.Prioritizable<BootstrapContext, ?> expectedType =
                (LifecycleEventType.Prioritizable<BootstrapContext, ?>) Proxy.newProxyInstance(
                        LifecycleEventType.Prioritizable.class.getClassLoader(),
                        new Class<?>[]{LifecycleEventType.Prioritizable.class},
                        (proxy, method, args) -> null
                );

        RegistryEventProvider<Art, PaintingVariantRegistryEntry.Builder> provider =
                (RegistryEventProvider<Art, PaintingVariantRegistryEntry.Builder>) Proxy.newProxyInstance(
                        RegistryEventProvider.class.getClassLoader(),
                        new Class<?>[]{RegistryEventProvider.class},
                        (proxy, method, args) -> {
                            String name = method.getName();
                            if ("compose".equals(name) || "freeze".equals(name)) {
                                try {
                                    RegistryEventProvider.class.getMethod(name);
                                    return expectedType;
                                } catch (NoSuchMethodException ignored) {
                                    return null;
                                }
                            }
                            return null;
                        }
                );

        var resolved = CroppyBootstrap.resolvePaintingRegistryEventType(provider);
        assertSame(expectedType, resolved);
    }

    @Test
    @DisplayName("Extracts WritableRegistry from the active Paper registry event")
    void testResolveWritableRegistryFromActiveEvent() throws Exception {
        WritableRegistry<Art, PaintingVariantRegistryEntry.Builder> expectedRegistry =
                (WritableRegistry<Art, PaintingVariantRegistryEntry.Builder>) Proxy.newProxyInstance(
                        WritableRegistry.class.getClassLoader(),
                        new Class<?>[]{WritableRegistry.class},
                        (proxy, method, args) -> null
                );

        Class<?> eventInterface = loadRegistryEventInterface();
        LifecycleEvent freezeEvent = (LifecycleEvent) Proxy.newProxyInstance(
                eventInterface.getClassLoader(),
                new Class<?>[]{LifecycleEvent.class, eventInterface},
                (proxy, method, args) -> "registry".equals(method.getName()) ? expectedRegistry : null
        );

        assertSame(expectedRegistry, CroppyBootstrap.resolveWritableRegistry(freezeEvent));
    }

    private static Class<?> loadRegistryEventInterface() throws ClassNotFoundException {
        try {
            return Class.forName("io.papermc.paper.registry.event.RegistryComposeEvent");
        } catch (ClassNotFoundException ignored) {
            return Class.forName("io.papermc.paper.registry.event.RegistryFreezeEvent");
        }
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
