package dev.darkblade.croppy.platform.paper.listener;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.item.ItemRegistry;
import dev.darkblade.croppy.api.item.VanillaInteractionType;
import dev.darkblade.croppy.api.species.SpeciesRegistry;
import dev.darkblade.croppy.api.station.StationRegistry;
import dev.darkblade.croppy.core.item.VanillaInteractionPolicy;
import dev.darkblade.croppy.platform.paper.item.ItemFactory;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Safe-by-default runtime guard preventing custom Croppy and addon items from triggering
 * unintended vanilla Minecraft interactions inherited from their underlying base material.
 *
 * <p>Runs at {@link EventPriority#HIGHEST} with {@code ignoreCancelled = true} so all Croppy
 * and addon listeners execute first and retain full priority when they handle an event.</p>
 */
public class VanillaItemInteractionListener implements Listener {

    private final ItemFactory itemFactory;
    private final ItemRegistry itemRegistry;
    private final SpeciesRegistry speciesRegistry;
    private final StationRegistry stationRegistry;
    private final Supplier<VanillaInteractionPolicy> policySupplier;

    public VanillaItemInteractionListener(
            ItemFactory itemFactory,
            ItemRegistry itemRegistry,
            SpeciesRegistry speciesRegistry,
            StationRegistry stationRegistry,
            Supplier<VanillaInteractionPolicy> policySupplier
    ) {
        this.itemFactory = Objects.requireNonNull(itemFactory, "itemFactory cannot be null");
        this.itemRegistry = Objects.requireNonNull(itemRegistry, "itemRegistry cannot be null");
        this.speciesRegistry = speciesRegistry;
        this.stationRegistry = stationRegistry;
        this.policySupplier = policySupplier != null ? policySupplier : VanillaInteractionPolicy::defaults;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        ItemStack item = event.getItemInHand();
        Optional<Key> itemKeyOpt = itemFactory.getItemId(item);
        if (itemKeyOpt.isEmpty()) {
            return;
        }
        Key itemKey = itemKeyOpt.get();

        // Automatic mechanical exemptions: registered crop seeds and crafting stations
        if (isRegisteredSeed(itemKey) || isRegisteredStation(itemKey)) {
            return;
        }

        if (isBlocked(itemKey, VanillaInteractionType.PLACE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent event) {
        ItemStack item = event.getItemStack();
        Optional<Key> itemKeyOpt = itemFactory.getItemId(item);
        if (itemKeyOpt.isEmpty()) {
            return;
        }
        // Automatic mechanical exemption: custom paintings bound to a painting variant
        if (itemFactory.extractPaintingVariant(item).isPresent()) {
            return;
        }

        if (isBlocked(itemKeyOpt.get(), VanillaInteractionType.PLACE)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLaunchProjectile(PlayerLaunchProjectileEvent event) {
        ItemStack item = event.getItemStack();
        Optional<Key> itemKeyOpt = itemFactory.getItemId(item);
        if (itemKeyOpt.isEmpty()) {
            return;
        }
        if (isBlocked(itemKeyOpt.get(), VanillaInteractionType.THROW)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_BLOCK && action != Action.RIGHT_CLICK_AIR) {
            return;
        }
        if (event.useItemInHand() == Event.Result.DENY) {
            return;
        }

        ItemStack item = event.getItem();
        Optional<Key> itemKeyOpt = itemFactory.getItemId(item);
        if (itemKeyOpt.isEmpty()) {
            return;
        }
        if (!isBlocked(itemKeyOpt.get(), VanillaInteractionType.TOOL_USE)) {
            return;
        }

        Material material = item.getType();
        Block clickedBlock = event.getClickedBlock();

        if (action == Action.RIGHT_CLICK_BLOCK && clickedBlock != null) {
            if (clickedBlock.getType() == Material.COMPOSTER) {
                event.setCancelled(true);
                return;
            }
            if (isVanillaBlockToolUse(material, clickedBlock)) {
                event.setUseItemInHand(Event.Result.DENY);
            }
        } else if (action == Action.RIGHT_CLICK_AIR) {
            if (material == Material.GLASS_BOTTLE || isBucket(material)) {
                event.setUseItemInHand(Event.Result.DENY);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (player == null || player.getInventory() == null) {
            return;
        }
        ItemStack item = event.getHand() == EquipmentSlot.OFF_HAND
                ? player.getInventory().getItemInOffHand()
                : player.getInventory().getItemInMainHand();

        Optional<Key> itemKeyOpt = itemFactory.getItemId(item);
        if (itemKeyOpt.isEmpty()) {
            return;
        }
        if (isBlocked(itemKeyOpt.get(), VanillaInteractionType.ENTITY_INTERACT)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerItemConsume(PlayerItemConsumeEvent event) {
        ItemStack item = event.getItem();
        Optional<Key> itemKeyOpt = itemFactory.getItemId(item);
        if (itemKeyOpt.isEmpty()) {
            return;
        }
        Key itemKey = itemKeyOpt.get();
        ItemDefinition def = itemRegistry.get(itemKey).orElse(null);

        // Automatic mechanical exemption: declared static or dynamic consumables
        if (def != null && def.getConsumableProperties().isPresent()) {
            return;
        }
        if (itemFactory.toStoredItem(item)
                .flatMap(itemFactory::resolveContributorConsumableProperties)
                .isPresent()) {
            return;
        }

        if (isBlocked(itemKey, def, VanillaInteractionType.UNDECLARED_CONSUME)) {
            event.setCancelled(true);
        }
    }

    private boolean isRegisteredSeed(Key itemKey) {
        return speciesRegistry != null
                && speciesRegistry.findBySeedItem(itemKey.asString().toLowerCase(Locale.ROOT)).isPresent();
    }

    private boolean isRegisteredStation(Key itemKey) {
        return stationRegistry != null && stationRegistry.get(itemKey).isPresent();
    }

    private boolean isBlocked(Key itemKey, VanillaInteractionType type) {
        ItemDefinition def = itemRegistry.get(itemKey).orElse(null);
        return isBlocked(itemKey, def, type);
    }

    private boolean isBlocked(Key itemKey, ItemDefinition def, VanillaInteractionType type) {
        VanillaInteractionPolicy policy = policySupplier.get();
        if (policy == null) {
            policy = VanillaInteractionPolicy.defaults();
        }
        return policy.isBlocked(itemKey, def, type);
    }

    static boolean isVanillaBlockToolUse(Material material, Block clickedBlock) {
        if (material == null) {
            return false;
        }
        if (material == Material.BONE_MEAL
                || material == Material.SHEARS
                || material == Material.FLINT_AND_STEEL
                || material == Material.FIRE_CHARGE
                || isHoe(material)
                || isShovel(material)
                || isAxe(material)
                || isBucket(material)) {
            return true;
        }
        if (material == Material.GLASS_BOTTLE && clickedBlock != null) {
            Material blockType = clickedBlock.getType();
            if (blockType == Material.WATER || blockType == Material.WATER_CAULDRON) {
                return true;
            }
            if (clickedBlock.getBlockData() instanceof Waterlogged wl && wl.isWaterlogged()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isHoe(Material material) {
        return switch (material) {
            case WOODEN_HOE, STONE_HOE, IRON_HOE, GOLDEN_HOE, DIAMOND_HOE, NETHERITE_HOE -> true;
            default -> false;
        };
    }

    private static boolean isShovel(Material material) {
        return switch (material) {
            case WOODEN_SHOVEL, STONE_SHOVEL, IRON_SHOVEL, GOLDEN_SHOVEL, DIAMOND_SHOVEL, NETHERITE_SHOVEL -> true;
            default -> false;
        };
    }

    private static boolean isAxe(Material material) {
        return switch (material) {
            case WOODEN_AXE, STONE_AXE, IRON_AXE, GOLDEN_AXE, DIAMOND_AXE, NETHERITE_AXE -> true;
            default -> false;
        };
    }

    private static boolean isBucket(Material material) {
        return switch (material) {
            case BUCKET, WATER_BUCKET, LAVA_BUCKET, POWDER_SNOW_BUCKET -> true;
            default -> false;
        };
    }
}
