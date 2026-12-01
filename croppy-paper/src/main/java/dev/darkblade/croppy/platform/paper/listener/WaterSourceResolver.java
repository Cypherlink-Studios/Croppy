package dev.darkblade.croppy.platform.paper.listener;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.util.RayTraceResult;

/**
 * Shared water-source detection and fluid raytracing helper for Paper interaction listeners.
 */
final class WaterSourceResolver {

    private static final double WATER_RAYTRACE_RANGE = 5.0;

    private WaterSourceResolver() {
    }

    /**
     * Resolves a targeted water source block using server-side fluid raytracing first,
     * then direct clicked block inspection, and finally adjacent block-face fallback.
     */
    static Block findTargetWaterSource(Player player, PlayerInteractEvent event) {
        if (player != null) {
            RayTraceResult rayTrace = player.rayTraceBlocks(WATER_RAYTRACE_RANGE, FluidCollisionMode.ALWAYS);
            if (rayTrace != null && rayTrace.getHitBlock() != null) {
                Block hitBlock = rayTrace.getHitBlock();
                if (isWaterSource(hitBlock)) {
                    return hitBlock;
                }
            }
        }

        if (event != null) {
            Block clicked = event.getClickedBlock();
            if (clicked != null && isWaterSource(clicked)) {
                return clicked;
            }
            if (clicked != null && event.getBlockFace() != null) {
                Block adjacent = clicked.getRelative(event.getBlockFace());
                if (isWaterSource(adjacent)) {
                    return adjacent;
                }
            }
        }

        return null;
    }

    /**
     * Returns true when the given block is a water source block, water cauldron, or waterlogged block.
     */
    static boolean isWaterSource(Block block) {
        if (block == null) {
            return false;
        }
        if (block.getType() == Material.WATER) {
            BlockData data = block.getBlockData();
            if (data instanceof Levelled levelled) {
                return levelled.getLevel() == 0;
            }
            return true;
        }
        if (block.getType() == Material.WATER_CAULDRON) {
            return true;
        }
        return block.getBlockData() instanceof Waterlogged waterlogged && waterlogged.isWaterlogged();
    }
}
