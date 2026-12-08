package dev.darkblade.croppy.platform.paper;

import dev.darkblade.croppy.api.painting.PaintingDefinition;
import dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingRegistryBridge;
import dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingScanner;
import dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingScanner.ScanResult;
import dev.darkblade.croppy.platform.paper.painting.BootstrapPaintingScanner.ScannedPainting;
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEvent;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.data.PaintingVariantRegistryEntry;
import io.papermc.paper.registry.event.RegistryEventProvider;
import io.papermc.paper.registry.event.RegistryEvents;
import io.papermc.paper.registry.event.WritableRegistry;
import io.papermc.paper.registry.keys.tags.PaintingVariantTagKeys;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Art;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Paper {@link PluginBootstrap} entrypoint registering custom painting variants declared by
 * Croppy and its addons into {@link RegistryKey#PAINTING_VARIANT} before registries freeze.
 * Supports both Paper 1.21.4–1.21.5 ({@code freeze()}) and Paper 1.21.6–1.21.11 ({@code compose()})
 * without static linkage to version-specific event classes.
 */
@SuppressWarnings("UnstableApiUsage")
public final class CroppyBootstrap implements PluginBootstrap {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final String COMPOSE_EVENT_CLASS = "io.papermc.paper.registry.event.RegistryComposeEvent";
    private static final String FREEZE_EVENT_CLASS = "io.papermc.paper.registry.event.RegistryFreezeEvent";

    @Override
    public void bootstrap(BootstrapContext context) {
        BootstrapPaintingScanner scanner = new BootstrapPaintingScanner();
        ScanResult scanResult;
        try {
            scanResult = scanner.scan(context.getDataDirectory());
        } catch (Throwable t) {
            context.getLogger().warn("Failed to scan custom paintings during bootstrap; skipping painting registration.", t);
            BootstrapPaintingRegistryBridge.clear();
            return;
        }

        for (String warning : scanResult.warnings()) {
            context.getLogger().warn("[Paintings] {}", warning);
        }

        BootstrapPaintingRegistryBridge.setSnapshot(scanResult);
        List<ScannedPainting> paintings = scanResult.paintings();
        if (paintings.isEmpty()) {
            return;
        }

        Set<dev.darkblade.croppy.api.identifier.Key> committedKeys = ConcurrentHashMap.newKeySet();
        AtomicBoolean registryCommitted = new AtomicBoolean(false);

        LifecycleEventType<? super BootstrapContext, ? extends LifecycleEvent, ?> registryEventType;
        try {
            registryEventType = resolvePaintingRegistryEventType(RegistryEvents.PAINTING_VARIANT);
        } catch (Throwable t) {
            context.getLogger().warn("[Paintings] Unable to resolve Paper painting registry event; skipping custom paintings.", t);
            BootstrapPaintingRegistryBridge.clear();
            return;
        }

        context.getLifecycleManager().registerEventHandler(
                registryEventType,
                event -> {
                    WritableRegistry<Art, PaintingVariantRegistryEntry.Builder> writableRegistry;
                    try {
                        writableRegistry = resolveWritableRegistry(event);
                    } catch (Throwable t) {
                        context.getLogger().warn("[Paintings] Failed to access WritableRegistry during bootstrap.", t);
                        BootstrapPaintingRegistryBridge.clear();
                        return;
                    }

                    List<ScannedPainting> committed = new ArrayList<>();
                    for (ScannedPainting entry : paintings) {
                        PaintingDefinition def = entry.definition();
                        try {
                            Key variantKey = toAdventureKey(def.key());
                            Key assetKey = toAdventureKey(def.assetId());
                            TypedKey<Art> typedKey = RegistryKey.PAINTING_VARIANT.typedKey(variantKey);

                            writableRegistry.register(typedKey, builder -> {
                                builder.assetId(assetKey)
                                        .width(def.width())
                                        .height(def.height());
                                def.getTitle().ifPresent(t -> builder.title(buildPaintingTextComponent(def.key(), "title", t)));
                                def.getAuthor().ifPresent(a -> builder.author(buildPaintingTextComponent(def.key(), "author", a)));
                            });
                            committed.add(entry);
                            committedKeys.add(def.key());
                        } catch (Throwable t) {
                            context.getLogger().warn(
                                    "[Paintings] Failed to register painting '{}' from {}: {}",
                                    def.key(), entry.sourceDescription(), t.getMessage());
                        }
                    }

                    registryCommitted.set(!committed.isEmpty());
                    BootstrapPaintingRegistryBridge.setSnapshot(new ScanResult(committed, scanResult.warnings()));
                }
        );

        boolean hasAnyPlaceable = paintings.stream().anyMatch(p -> p.definition().placeable());
        if (hasAnyPlaceable) {
            context.getLifecycleManager().registerEventHandler(
                    LifecycleEvents.TAGS.postFlatten(RegistryKey.PAINTING_VARIANT),
                    event -> {
                        if (!registryCommitted.get()) {
                            return;
                        }
                        try {
                            List<TypedKey<Art>> placeableKeys = new ArrayList<>();
                            for (ScannedPainting entry : paintings) {
                                PaintingDefinition def = entry.definition();
                                if (def.placeable() && committedKeys.contains(def.key())) {
                                    placeableKeys.add(RegistryKey.PAINTING_VARIANT.typedKey(toAdventureKey(def.key())));
                                }
                            }
                            if (!placeableKeys.isEmpty()) {
                                event.registrar().addToTag(PaintingVariantTagKeys.PLACEABLE, placeableKeys);
                            }
                        } catch (Throwable t) {
                            context.getLogger().warn("[Paintings] Failed to update #minecraft:placeable tag: {}", t.getMessage());
                        }
                    }
            );
        }
    }

    @SuppressWarnings("unchecked")
    static LifecycleEventType<? super BootstrapContext, ? extends LifecycleEvent, ?> resolvePaintingRegistryEventType(
            RegistryEventProvider<Art, PaintingVariantRegistryEntry.Builder> provider) throws ReflectiveOperationException {
        try {
            Method compose = RegistryEventProvider.class.getMethod("compose");
            return (LifecycleEventType<? super BootstrapContext, ? extends LifecycleEvent, ?>) compose.invoke(provider);
        } catch (NoSuchMethodException ignored) {
            Method freeze = RegistryEventProvider.class.getMethod("freeze");
            return (LifecycleEventType<? super BootstrapContext, ? extends LifecycleEvent, ?>) freeze.invoke(provider);
        }
    }

    @SuppressWarnings("unchecked")
    static WritableRegistry<Art, PaintingVariantRegistryEntry.Builder> resolveWritableRegistry(LifecycleEvent event)
            throws ReflectiveOperationException {
        WritableRegistry<Art, PaintingVariantRegistryEntry.Builder> fromCompose =
                tryInvokeRegistry(event, COMPOSE_EVENT_CLASS);
        if (fromCompose != null) {
            return fromCompose;
        }
        WritableRegistry<Art, PaintingVariantRegistryEntry.Builder> fromFreeze =
                tryInvokeRegistry(event, FREEZE_EVENT_CLASS);
        if (fromFreeze != null) {
            return fromFreeze;
        }
        throw new IllegalStateException("Unsupported painting registry event type: " + event.getClass().getName());
    }

    @SuppressWarnings("unchecked")
    private static WritableRegistry<Art, PaintingVariantRegistryEntry.Builder> tryInvokeRegistry(
            LifecycleEvent event, String interfaceName) throws ReflectiveOperationException {
        try {
            Class<?> eventInterface = Class.forName(interfaceName);
            if (eventInterface.isInstance(event)) {
                Method registryMethod = eventInterface.getMethod("registry");
                return (WritableRegistry<Art, PaintingVariantRegistryEntry.Builder>) registryMethod.invoke(event);
            }
        } catch (ClassNotFoundException ignored) {
        }
        return null;
    }

    /**
     * Builds a client-translatable Adventure component for a {@link PaintingDefinition} title or author,
     * preserving leading MiniMessage style and plain-text fallback when the companion pack is absent.
     */
    static net.kyori.adventure.text.Component buildPaintingTextComponent(
            dev.darkblade.croppy.api.identifier.Key paintingKey,
            String field,
            String rawMiniMessage
    ) {
        String rpKey = "painting." + paintingKey.namespace() + "." + paintingKey.value() + "." + field;
        return dev.darkblade.croppy.platform.paper.i18n.MiniMessageTranslatableCompiler
                .buildTranslatable(rpKey, rawMiniMessage);
    }

    private static Key toAdventureKey(dev.darkblade.croppy.api.identifier.Key key) {
        return Key.key(key.namespace(), key.value());
    }
}
