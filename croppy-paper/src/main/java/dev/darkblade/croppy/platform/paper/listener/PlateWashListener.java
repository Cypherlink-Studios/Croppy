package dev.darkblade.croppy.platform.paper.listener;

import dev.darkblade.croppy.api.i18n.MessageKey;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.protection.ProtectionAction;
import dev.darkblade.croppy.api.protection.ProtectionPort;
import dev.darkblade.croppy.api.world.BlockPosition;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.Objects;

/**
 * Handles right-click washing of dirty serving plates ({@code croppy:plate_dirty})
 * into clean serving plates ({@code croppy:plate_clean}) at water cauldrons and water sources.
 */
public class PlateWashListener implements Listener {

    public static final Key PLATE_CLEAN_KEY = Key.of("croppy", "plate_clean");
    public static final Key PLATE_DIRTY_KEY = Key.of("croppy", "plate_dirty");
    private static final MessageKey MSG_WASHED = MessageKey.of("plate.washed");

    private final ItemFactory itemFactory;
    private final PaperMessageService messageService;
    private final ProtectionPort protectionPort;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private dev.darkblade.croppy.platform.paper.sound.PaperSoundService soundService;

    public void setSoundService(dev.darkblade.croppy.platform.paper.sound.PaperSoundService soundService) {
        this.soundService = soundService;
    }

    public PlateWashListener(ItemFactory itemFactory, PaperMessageService messageService, ProtectionPort protectionPort) {
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory cannot be null");
        this.messageService = messageService;
        this.protectionPort = protectionPort;
    }

    public PlateWashListener(ItemFactory itemFactory, PaperMessageService messageService) {
        this(itemFactory, messageService, null);
    }

    public PlateWashListener(ItemFactory itemFactory) {
        this(itemFactory, null, null);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_BLOCK && action != Action.RIGHT_CLICK_AIR) {
            return;
        }
        if (action == Action.RIGHT_CLICK_BLOCK && event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        ItemStack heldItem = event.getItem();
        if (!itemFactory.isItem(heldItem, PLATE_DIRTY_KEY) || heldItem.getAmount() <= 0) {
            return;
        }

        Player player = event.getPlayer();
        Block waterSource = WaterSourceResolver.findTargetWaterSource(player, event);
        if (waterSource == null) {
            return;
        }

        World world = waterSource.getWorld();
        if (protectionPort != null) {
            BlockPosition targetPos = BlockPosition.of(
                    world.getName(), waterSource.getX(), waterSource.getY(), waterSource.getZ());
            if (!protectionPort.canInteract(player.getUniqueId(), targetPos, ProtectionAction.WATER)) {
                event.setCancelled(true);
                return;
            }
        }

        int requested = player.isSneaking() ? heldItem.getAmount() : 1;
        int washCount = resolveWashCountAndConsumeCauldron(waterSource, requested);
        if (washCount <= 0) {
            return;
        }

        ItemStack cleanPlates = itemFactory.resolveItemStack(PLATE_CLEAN_KEY.asString(), washCount).orElse(null);
        if (cleanPlates == null) {
            return;
        }

        event.setCancelled(true);

        int remaining = heldItem.getAmount() - washCount;
        if (remaining <= 0) {
            player.getInventory().setItemInMainHand(cleanPlates);
        } else {
            heldItem.setAmount(remaining);
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(cleanPlates);
            for (ItemStack extra : overflow.values()) {
                world.dropItemNaturally(player.getLocation(), extra);
            }
        }

        if (soundService != null) {
            soundService.playAt(waterSource.getLocation().add(0.5, 0.5, 0.5),
                    Key.of("croppy", "item.plate.wash"));
        } else {
            world.playSound(waterSource.getLocation(), "item.bucket.fill", 0.8f, 1.15f);
        }
        world.spawnParticle(Particle.SPLASH, waterSource.getLocation().add(0.5, 0.85, 0.5), 15, 0.2, 0.2, 0.2, 0.1);

        if (messageService != null) {
            messageService.sendActionBar(player, MSG_WASHED,
                    Placeholder.unparsed("count", String.valueOf(washCount)));
        } else {
            player.sendActionBar(miniMessage.deserialize(
                    "<aqua>Washed <white>" + washCount + "</white> plate(s)!</aqua>"));
        }
    }

    private int resolveWashCountAndConsumeCauldron(Block waterSource, int requested) {
        if (waterSource.getType() != Material.WATER_CAULDRON) {
            return requested;
        }
        BlockData data = waterSource.getBlockData();
        if (!(data instanceof Levelled levelled)) {
            waterSource.setType(Material.CAULDRON);
            return Math.min(requested, 1);
        }
        int currentLevel = levelled.getLevel();
        if (currentLevel <= 0) {
            return 0;
        }
        int washed = Math.min(requested, currentLevel);
        int nextLevel = currentLevel - washed;
        if (nextLevel <= 0) {
            waterSource.setType(Material.CAULDRON);
        } else {
            levelled.setLevel(nextLevel);
            waterSource.setBlockData(levelled, true);
        }
        return washed;
    }
}
