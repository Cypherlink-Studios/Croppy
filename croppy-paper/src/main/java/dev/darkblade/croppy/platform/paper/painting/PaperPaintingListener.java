package dev.darkblade.croppy.platform.paper.painting;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Art;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Painting;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Applies targeted custom painting variants stored in item PDC when placing
 * {@code minecraft:painting} items, validating wall space requirements.
 */
public class PaperPaintingListener implements Listener {

    private final ItemFactory itemFactory;
    private final PaperMessageService messageService;
    private final CroppyLogger logger;
    private final Function<Key, Art> artResolver;

    public PaperPaintingListener(ItemFactory itemFactory, PaperMessageService messageService, CroppyLogger logger) {
        this(itemFactory, messageService, logger, PaperPaintingListener::resolveRegisteredArt);
    }

    PaperPaintingListener(
            ItemFactory itemFactory,
            PaperMessageService messageService,
            CroppyLogger logger,
            Function<Key, Art> artResolver
    ) {
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory cannot be null");
        this.messageService = messageService;
        this.logger = logger != null ? logger : NoOpCroppyLogger.INSTANCE;
        this.artResolver = Objects.requireNonNull(artResolver, "artResolver cannot be null");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent event) {
        if (!(event.getEntity() instanceof Painting painting)) {
            return;
        }
        ItemStack placedItem = event.getItemStack();
        Optional<Key> variantOpt = itemFactory.extractPaintingVariant(placedItem);
        if (variantOpt.isEmpty()) {
            return;
        }

        Key variantKey = variantOpt.get();
        Art art = artResolver.apply(variantKey);
        Player player = event.getPlayer();
        if (art == null) {
            event.setCancelled(true);
            logger.warn(LogChannel.CORE,
                    "Attempted to place painting bound to unregistered variant '" + variantKey + "'.");
            if (player != null && messageService != null) {
                messageService.sendPrefixedMessage(player, "painting.place.missing-variant",
                        "variant", variantKey.asString());
            }
            return;
        }

        if (!painting.setArt(art, false)) {
            event.setCancelled(true);
            if (player != null && messageService != null) {
                messageService.sendPrefixedMessage(player, "painting.place.not-enough-space",
                        "width", art.getBlockWidth(),
                        "height", art.getBlockHeight());
            }
        }
    }

    private static Art resolveRegisteredArt(Key key) {
        NamespacedKey nk = new NamespacedKey(key.namespace(), key.value());
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.PAINTING_VARIANT).get(nk);
    }
}
