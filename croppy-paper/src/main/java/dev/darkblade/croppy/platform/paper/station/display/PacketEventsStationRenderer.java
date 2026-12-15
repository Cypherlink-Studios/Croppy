package dev.darkblade.croppy.platform.paper.station.display;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Quaternion4f;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.JulCroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import dev.darkblade.croppy.api.station.visual.BillboardMode;
import dev.darkblade.croppy.api.station.visual.DisplayLayerConfig;
import dev.darkblade.croppy.api.station.visual.DisplayTransform;
import dev.darkblade.croppy.api.station.visual.TextDisplayTemplate;
import dev.darkblade.croppy.api.world.BlockPosition;
import dev.darkblade.croppy.platform.paper.display.DisplayMetadataLayout;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Constructs and dispatches PacketEvents packets for virtual station displays.
 */
public class PacketEventsStationRenderer {

    /**
     * Per-face clearance margin (0.5 Minecraft pixel = 0.03125 blocks) added beyond a masked 1x1x1 barrier block
     * so virtual Interaction entities intercept Survival clicks on all six faces.
     */
    public static final float BARRIER_CLEARANCE_MARGIN = 0.03125f;

    /**
     * Minimum width and height (1.0625 blocks) required for a virtual Interaction entity to protrude by
     * {@link #BARRIER_CLEARANCE_MARGIN} on both opposite faces of a 1x1x1 masked barrier block.
     */
    public static final float MIN_BARRIER_INTERACTION_SIZE = 1.0f + 2.0f * BARRIER_CLEARANCE_MARGIN;

    private final CroppyLogger logger;
    private final Supplier<DisplayMetadataLayout> layoutSupplier;

    public PacketEventsStationRenderer(Logger logger) {
        this(new JulCroppyLogger(Objects.requireNonNull(logger, "logger cannot be null")));
    }

    public PacketEventsStationRenderer(CroppyLogger logger) {
        this(logger, DisplayMetadataLayout::current);
    }

    public PacketEventsStationRenderer(CroppyLogger logger, Supplier<DisplayMetadataLayout> layoutSupplier) {
        this.logger = Objects.requireNonNull(logger, "logger cannot be null");
        this.layoutSupplier = Objects.requireNonNull(layoutSupplier, "layoutSupplier cannot be null");
    }

    /**
     * Spawns the base model virtual display entity (Item or Block Display) for a player.
     */
    public void spawnBaseModel(Player player, PacketStationDisplay display, DisplayLayerConfig config, ItemStack item, BlockData blockData) {
        spawnBaseModel(player, display, config, item, blockData, null);
    }

    /**
     * Spawns the base model virtual display entity (Item or Block Display) for a player with optional transform override.
     */
    public void spawnBaseModel(Player player, PacketStationDisplay display, DisplayLayerConfig config, ItemStack item, BlockData blockData, DisplayTransform transformOverride) {
        if (!config.enabled()) return;

        BlockPosition pos = display.getPosition();
        int entityId = display.getEntityId(VisualTier.BASE_MODEL);
        UUID uuid = display.getEntityUuid(VisualTier.BASE_MODEL);

        Vector3d spawnPos = new Vector3d(pos.x() + 0.5, pos.y(), pos.z() + 0.5);
        boolean isBlock = "BLOCK".equalsIgnoreCase(config.type());

        WrapperPlayServerSpawnEntity spawnPacket = new WrapperPlayServerSpawnEntity(
                entityId,
                Optional.of(uuid),
                isBlock ? EntityTypes.BLOCK_DISPLAY : EntityTypes.ITEM_DISPLAY,
                spawnPos,
                0.0f,
                0.0f,
                0.0f,
                0,
                Optional.empty()
        );
        sendPacket(player, spawnPacket);

        DisplayMetadataLayout layout = layoutSupplier.get();
        List<EntityData<?>> metadata = new ArrayList<>();
        DisplayTransform effectiveTransform = (transformOverride != null) ? transformOverride : config.transform();
        applyTransformMetadata(metadata, effectiveTransform, config.billboard(), config.interpolationDuration(), display.getStation().getYaw());
        applyBrightnessMetadata(metadata, display.getLastBrightnessOverride());

        if (isBlock && blockData != null) {
            int blockStateId = SpigotConversionUtil.fromBukkitBlockData(blockData).getGlobalId();
            metadata.add(new EntityData(layout.blockState(), EntityDataTypes.BLOCK_STATE, blockStateId));
        } else if (item != null) {
            metadata.add(new EntityData(layout.itemStack(), EntityDataTypes.ITEMSTACK, SpigotConversionUtil.fromBukkitItemStack(item)));
            metadata.add(new EntityData(layout.itemTransform(), EntityDataTypes.BYTE, (byte) 8)); // FIXED
        }

        WrapperPlayServerEntityMetadata metaPacket = new WrapperPlayServerEntityMetadata(entityId, metadata);
        sendPacket(player, metaPacket);
    }

    /**
     * Updates the base model display metadata (item stack and spatial transform) without despawning.
     *
     * @param player            target player
     * @param display           station display container
     * @param config            base model configuration layer
     * @param item              new item stack to display (nullable if block or unmodified)
     * @param transformOverride optional transform overrides (or null to keep config.transform())
     */
    public void updateBaseModelMetadata(Player player, PacketStationDisplay display, DisplayLayerConfig config, ItemStack item, DisplayTransform transformOverride) {
        if (!config.enabled()) return;

        DisplayMetadataLayout layout = layoutSupplier.get();
        int entityId = display.getEntityId(VisualTier.BASE_MODEL);
        List<EntityData<?>> metadata = new ArrayList<>();

        DisplayTransform effectiveTransform = (transformOverride != null) ? transformOverride : config.transform();
        applyTransformMetadata(metadata, effectiveTransform, config.billboard(), config.interpolationDuration(), display.getStation().getYaw());
        applyBrightnessMetadata(metadata, display.getLastBrightnessOverride());

        if (item != null) {
            metadata.add(new EntityData(layout.itemStack(), EntityDataTypes.ITEMSTACK, SpigotConversionUtil.fromBukkitItemStack(item)));
            metadata.add(new EntityData(layout.itemTransform(), EntityDataTypes.BYTE, (byte) 8)); // FIXED
        }

        WrapperPlayServerEntityMetadata metaPacket = new WrapperPlayServerEntityMetadata(entityId, metadata);
        sendPacket(player, metaPacket);
    }

    /**
     * Spawns the in-process item virtual display entity for a player.
     */
    public void spawnProcessItem(Player player, PacketStationDisplay display, DisplayLayerConfig config, ItemStack item, double temp, String thermalZone) {
        if (!config.enabled() || item == null || item.getType().isAir()) return;

        BlockPosition pos = display.getPosition();
        int entityId = display.getEntityId(VisualTier.PROCESS_ITEM);
        UUID uuid = display.getEntityUuid(VisualTier.PROCESS_ITEM);

        Vector3d spawnPos = new Vector3d(pos.x() + 0.5, pos.y(), pos.z() + 0.5);
        WrapperPlayServerSpawnEntity spawnPacket = new WrapperPlayServerSpawnEntity(
                entityId,
                Optional.of(uuid),
                EntityTypes.ITEM_DISPLAY,
                spawnPos,
                0.0f,
                0.0f,
                0.0f,
                0,
                Optional.empty()
        );
        sendPacket(player, spawnPacket);

        updateProcessItemMetadata(player, display, config, item, temp, thermalZone);
    }

    /**
     * Updates the in-process item display metadata with rotation and thermal jitter interpolation.
     */
    public void updateProcessItemMetadata(Player player, PacketStationDisplay display, DisplayLayerConfig config, ItemStack item, double temp, String thermalZone) {
        int entityId = display.getEntityId(VisualTier.PROCESS_ITEM);
        List<EntityData<?>> metadata = new ArrayList<>();

        float stationYaw = display.getStation().getYaw();
        float yawRad = (float) Math.toRadians(-stationYaw);
        float cos = (float) Math.cos(yawRad);
        float sin = (float) Math.sin(yawRad);

        DisplayTransform baseTransform = config.transform();
        double tx = baseTransform.translationX();
        double ty = baseTransform.translationY();
        double tz = baseTransform.translationZ();

        float rotatedTx = (float) (tx * cos - tz * sin);
        float rotatedTz = (float) (tx * sin + tz * cos);

        boolean isHot = temp >= 100.0 || (thermalZone != null && (thermalZone.contains("BOIL") || thermalZone.contains("SEAR") || thermalZone.contains("BURNING")));
        int interpolation = isHot ? 2 : config.interpolationDuration();

        double jitterX = 0.0;
        double jitterY = 0.0;
        double jitterZ = 0.0;
        if (isHot) {
            jitterX = (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.03;
            jitterY = ThreadLocalRandom.current().nextDouble() * 0.02;
            jitterZ = (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.03;
        }

        // Continuous smooth rotation around Y axis
        long now = System.currentTimeMillis();
        float speed = isHot ? 0.005f : 0.002f;
        float angle = (float) ((now * speed) % (2 * Math.PI));

        Quaternionf q = new Quaternionf().rotateY(yawRad).rotateXYZ(baseTransform.pitch(), baseTransform.yaw() + angle, baseTransform.roll());
        Quaternion4f rot = new Quaternion4f(q.x, q.y, q.z, q.w);
        Quaternion4f identity = new Quaternion4f(0.0f, 0.0f, 0.0f, 1.0f);

        DisplayMetadataLayout layout = layoutSupplier.get();
        metadata.add(new EntityData(layout.interpolationStart(), EntityDataTypes.INT, 0));
        metadata.add(new EntityData(layout.interpolationDuration(), EntityDataTypes.INT, interpolation));
        metadata.add(new EntityData(layout.translation(), EntityDataTypes.VECTOR3F, new Vector3f((float) (rotatedTx + jitterX), (float) (ty + jitterY), (float) (rotatedTz + jitterZ))));
        metadata.add(new EntityData(layout.scale(), EntityDataTypes.VECTOR3F, new Vector3f(baseTransform.scaleX(), baseTransform.scaleY(), baseTransform.scaleZ())));
        metadata.add(new EntityData(layout.rotationLeft(), EntityDataTypes.QUATERNION, rot));
        metadata.add(new EntityData(layout.rotationRight(), EntityDataTypes.QUATERNION, identity));
        metadata.add(new EntityData(layout.billboard(), EntityDataTypes.BYTE, toBillboardByte(config.billboard())));
        applyBrightnessMetadata(metadata, display.getLastBrightnessOverride());

        if (item != null && !item.getType().isAir()) {
            metadata.add(new EntityData(layout.itemStack(), EntityDataTypes.ITEMSTACK, SpigotConversionUtil.fromBukkitItemStack(item)));
            metadata.add(new EntityData(layout.itemTransform(), EntityDataTypes.BYTE, (byte) 8)); // FIXED
        }

        WrapperPlayServerEntityMetadata metaPacket = new WrapperPlayServerEntityMetadata(entityId, metadata);
        sendPacket(player, metaPacket);
    }

    /**
     * Spawns an independent multi-slot virtual ItemDisplay entity at the slot's spatial transform.
     */
    public void spawnSlotItem(Player player, PacketStationDisplay display, int slotIndex, DisplayTransform slotTransform, ItemStack item, int interpolation) {
        if (item == null || item.getType().isAir() || slotTransform == null) return;

        BlockPosition pos = display.getPosition();
        int entityId = display.getOrCreateSlotEntityId(slotIndex);
        UUID uuid = display.getSlotEntityUuid(slotIndex);

        Vector3d spawnPos = new Vector3d(pos.x() + 0.5, pos.y(), pos.z() + 0.5);
        WrapperPlayServerSpawnEntity spawnPacket = new WrapperPlayServerSpawnEntity(
                entityId,
                Optional.of(uuid),
                EntityTypes.ITEM_DISPLAY,
                spawnPos,
                0.0f,
                0.0f,
                0.0f,
                0,
                Optional.empty()
        );
        sendPacket(player, spawnPacket);

        updateSlotItemMetadata(player, display, slotIndex, slotTransform, item, interpolation);
    }

    /**
     * Updates an independent multi-slot virtual ItemDisplay entity's item and transform metadata.
     */
    public void updateSlotItemMetadata(Player player, PacketStationDisplay display, int slotIndex, DisplayTransform slotTransform, ItemStack item, int interpolation) {
        if (slotTransform == null) return;
        DisplayMetadataLayout layout = layoutSupplier.get();
        int entityId = display.getOrCreateSlotEntityId(slotIndex);
        List<EntityData<?>> metadata = new ArrayList<>();

        applyTransformMetadata(metadata, slotTransform, BillboardMode.FIXED, interpolation, display.getStation().getYaw());
        applyBrightnessMetadata(metadata, display.getLastBrightnessOverride());

        if (item != null && !item.getType().isAir()) {
            metadata.add(new EntityData(layout.itemStack(), EntityDataTypes.ITEMSTACK, SpigotConversionUtil.fromBukkitItemStack(item)));
            metadata.add(new EntityData(layout.itemTransform(), EntityDataTypes.BYTE, (byte) 8)); // FIXED
        }

        WrapperPlayServerEntityMetadata metaPacket = new WrapperPlayServerEntityMetadata(entityId, metadata);
        sendPacket(player, metaPacket);
    }

    /**
     * Spawns the floating holographic Text Display entity for a player.
     */
    public void spawnTextDisplay(Player player, PacketStationDisplay display, TextDisplayTemplate template, Component text) {
        spawnTextDisplay(player, display, template, text, null);
    }

    /**
     * Spawns the floating holographic Text Display entity for a player with transform override.
     */
    public void spawnTextDisplay(Player player, PacketStationDisplay display, TextDisplayTemplate template, Component text, DisplayTransform transformOverride) {
        if (!template.enabled()) return;

        BlockPosition pos = display.getPosition();
        int entityId = display.getEntityId(VisualTier.TEXT_DISPLAY);
        UUID uuid = display.getEntityUuid(VisualTier.TEXT_DISPLAY);

        Vector3d spawnPos = new Vector3d(pos.x() + 0.5, pos.y(), pos.z() + 0.5);
        WrapperPlayServerSpawnEntity spawnPacket = new WrapperPlayServerSpawnEntity(
                entityId,
                Optional.of(uuid),
                EntityTypes.TEXT_DISPLAY,
                spawnPos,
                0.0f,
                0.0f,
                0.0f,
                0,
                Optional.empty()
        );
        sendPacket(player, spawnPacket);

        updateTextDisplayMetadata(player, display, template, text, transformOverride);
    }

    /**
     * Updates the status text metadata on a client's Text Display entity.
     */
    public void updateTextDisplayMetadata(Player player, PacketStationDisplay display, TextDisplayTemplate template, Component text) {
        updateTextDisplayMetadata(player, display, template, text, null);
    }

    /**
     * Updates the status text metadata on a client's Text Display entity with transform override.
     */
    public void updateTextDisplayMetadata(Player player, PacketStationDisplay display, TextDisplayTemplate template, Component text, DisplayTransform transformOverride) {
        DisplayMetadataLayout layout = layoutSupplier.get();
        int entityId = display.getEntityId(VisualTier.TEXT_DISPLAY);
        List<EntityData<?>> metadata = new ArrayList<>();

        DisplayTransform effectiveTransform = (transformOverride != null) ? transformOverride : template.transform();
        applyTransformMetadata(metadata, effectiveTransform, template.billboard(), 0, display.getStation().getYaw());
        applyBrightnessMetadata(metadata, display.getLastBrightnessOverride());

        Component cleanText = (text == null) ? Component.empty() : text;
        metadata.add(new EntityData(layout.text(), EntityDataTypes.ADV_COMPONENT, cleanText));
        metadata.add(new EntityData(layout.lineWidth(), EntityDataTypes.INT, template.lineWidth()));
        metadata.add(new EntityData(layout.backgroundColor(), EntityDataTypes.INT, template.backgroundColor()));
        metadata.add(new EntityData(layout.textOpacity(), EntityDataTypes.BYTE, (byte) -1));

        byte flags = 0;
        if (template.textShadow()) flags |= 0x01;
        if (template.seeThrough()) flags |= 0x02;
        metadata.add(new EntityData(layout.textFlags(), EntityDataTypes.BYTE, flags));

        WrapperPlayServerEntityMetadata metaPacket = new WrapperPlayServerEntityMetadata(entityId, metadata);
        sendPacket(player, metaPacket);
    }

    /**
     * Spawns a virtual Interaction entity for player clicks and attacks anchored at the block base Y.
     *
     * @param player  target player
     * @param display packet station display container
     * @param box     interaction box dimensions
     */
    public void spawnInteraction(Player player, PacketStationDisplay display, dev.darkblade.croppy.api.station.visual.StationInteractionBox box) {
        spawnInteraction(player, display, box, 0.0);
    }

    /**
     * Spawns a virtual Interaction entity for player clicks and attacks with a vertical spawn offset.
     *
     * @param player  target player
     * @param display packet station display container
     * @param box     interaction box dimensions
     * @param yOffset vertical offset in blocks applied to {@code pos.y()} (for example {@code -BARRIER_CLEARANCE_MARGIN})
     */
    public void spawnInteraction(Player player, PacketStationDisplay display, dev.darkblade.croppy.api.station.visual.StationInteractionBox box, double yOffset) {
        if (box == null) return;

        BlockPosition pos = display.getPosition();
        int entityId = display.getEntityId(VisualTier.INTERACTION);
        UUID uuid = display.getEntityUuid(VisualTier.INTERACTION);

        Vector3d spawnPos = new Vector3d(pos.x() + 0.5, pos.y() + yOffset, pos.z() + 0.5);
        WrapperPlayServerSpawnEntity spawnPacket = new WrapperPlayServerSpawnEntity(
                entityId,
                Optional.of(uuid),
                EntityTypes.INTERACTION,
                spawnPos,
                0.0f,
                0.0f,
                0.0f,
                0,
                Optional.empty()
        );
        sendPacket(player, spawnPacket);

        DisplayMetadataLayout layout = layoutSupplier.get();
        List<EntityData<?>> metadata = new ArrayList<>();
        metadata.add(new EntityData(layout.interactionWidth(), EntityDataTypes.FLOAT, box.width()));
        metadata.add(new EntityData(layout.interactionHeight(), EntityDataTypes.FLOAT, box.height()));
        metadata.add(new EntityData(layout.interactionResponse(), EntityDataTypes.BOOLEAN, true));

        WrapperPlayServerEntityMetadata metaPacket = new WrapperPlayServerEntityMetadata(entityId, metadata);
        sendPacket(player, metaPacket);
    }

    /**
     * Updates the virtual interaction entity's bounding box dimensions via packet metadata.
     *
     * @param player  target player
     * @param display station display container
     * @param width   new hitbox width
     * @param height  new hitbox height
     */
    public void updateInteractionHitboxMetadata(Player player, PacketStationDisplay display, float width, float height) {
        DisplayMetadataLayout layout = layoutSupplier.get();
        int entityId = display.getEntityId(VisualTier.INTERACTION);
        List<EntityData<?>> metadata = new ArrayList<>();
        metadata.add(new EntityData(layout.interactionWidth(), EntityDataTypes.FLOAT, width));
        metadata.add(new EntityData(layout.interactionHeight(), EntityDataTypes.FLOAT, height));

        WrapperPlayServerEntityMetadata metaPacket = new WrapperPlayServerEntityMetadata(entityId, metadata);
        sendPacket(player, metaPacket);
    }

    /**
     * Sends packet destroying the specified virtual entity IDs for a player.
     */
    public void destroyEntities(Player player, int... entityIds) {
        if (entityIds == null || entityIds.length == 0) return;
        WrapperPlayServerDestroyEntities packet = new WrapperPlayServerDestroyEntities(entityIds);
        sendPacket(player, packet);
    }

    public void sendPacket(Player player, PacketWrapper<?> packet) {
        if (player == null || !player.isOnline()) return;
        try {
            PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet);
        } catch (Exception ex) {
            logger.trace(LogChannel.PACKET, () -> "Failed to send PacketEvents packet to player " + player.getName(), ex);
        }
    }

    void applyTransformMetadata(List<EntityData<?>> metadata, DisplayTransform transform, BillboardMode billboard, int interpolation, float stationYaw) {
        DisplayMetadataLayout layout = layoutSupplier.get();
        metadata.add(new EntityData(layout.interpolationStart(), EntityDataTypes.INT, 0));
        metadata.add(new EntityData(layout.interpolationDuration(), EntityDataTypes.INT, interpolation));

        boolean isFixed = (billboard == null || billboard == BillboardMode.FIXED);
        float effectiveYaw = isFixed ? stationYaw : 0.0f;
        float yawRad = (float) Math.toRadians(-effectiveYaw);
        float cos = (float) Math.cos(yawRad);
        float sin = (float) Math.sin(yawRad);
        double tx = transform.translationX();
        double ty = transform.translationY();
        double tz = transform.translationZ();
        float rotatedTx = isFixed ? (float) (tx * cos - tz * sin) : (float) tx;
        float rotatedTz = isFixed ? (float) (tx * sin + tz * cos) : (float) tz;

        metadata.add(new EntityData(layout.translation(), EntityDataTypes.VECTOR3F, new Vector3f(rotatedTx, (float) ty, rotatedTz)));
        metadata.add(new EntityData(layout.scale(), EntityDataTypes.VECTOR3F, new Vector3f(transform.scaleX(), transform.scaleY(), transform.scaleZ())));

        Quaternionf q = new Quaternionf();
        if (isFixed) {
            q.rotateY(yawRad);
        }
        q.rotateXYZ(transform.pitch(), transform.yaw(), transform.roll());

        Quaternion4f rot = new Quaternion4f(q.x, q.y, q.z, q.w);
        metadata.add(new EntityData(layout.rotationLeft(), EntityDataTypes.QUATERNION, rot));
        metadata.add(new EntityData(layout.rotationRight(), EntityDataTypes.QUATERNION, new Quaternion4f(0.0f, 0.0f, 0.0f, 1.0f)));
        metadata.add(new EntityData(layout.billboard(), EntityDataTypes.BYTE, toBillboardByte(billboard)));
    }

    void applyBrightnessMetadata(List<EntityData<?>> metadata, Integer brightnessOverride) {
        if (brightnessOverride != null) {
            DisplayMetadataLayout layout = layoutSupplier.get();
            metadata.add(new EntityData(layout.brightness(), EntityDataTypes.INT, brightnessOverride));
        }
    }

    /**
     * Packs block and sky light levels (0-15) into Minecraft's Display brightness override format.
     */
    public static int packBrightness(int blockLight, int skyLight) {
        int clampedBlock = Math.max(0, Math.min(15, blockLight));
        int clampedSky = Math.max(0, Math.min(15, skyLight));
        return (clampedBlock << 4) | (clampedSky << 20);
    }

    private byte toBillboardByte(BillboardMode mode) {
        if (mode == null) return 0;
        return switch (mode) {
            case FIXED -> (byte) 0;
            case VERTICAL -> (byte) 1;
            case HORIZONTAL -> (byte) 2;
            case CENTER -> (byte) 3;
        };
    }
}
