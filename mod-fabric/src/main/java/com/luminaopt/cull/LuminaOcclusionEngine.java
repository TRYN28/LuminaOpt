package com.luminaopt.cull;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * LuminaCull: 100% Custom 3D DDA Voxel Occlusion Culling Engine.
 * Ray-marches from camera to target entity/block-entity bounding box;
 * skips rendering entities hidden behind solid opaque walls (caves, hills, buildings).
 */
public final class LuminaOcclusionEngine {
    private static final ThreadLocal<BlockPos.MutableBlockPos> MUTABLE_POS =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    private static long culledEntitiesThisFrame = 0;
    private static long culledBlockEntitiesThisFrame = 0;

    private LuminaOcclusionEngine() {}

    public static void resetFrameCounters() {
        culledEntitiesThisFrame = 0;
        culledBlockEntitiesThisFrame = 0;
    }

    public static void recordCulledEntity() { culledEntitiesThisFrame++; }
    public static void recordCulledBlockEntity() { culledBlockEntitiesThisFrame++; }
    public static long getCulledEntities() { return culledEntitiesThisFrame; }
    public static long getCulledBlockEntities() { return culledBlockEntitiesThisFrame; }

    /**
     * Fast voxel line-of-sight test using 3D DDA stepping.
     * Returns true if the target point is completely occluded by solid opaque blocks.
     */
    public static boolean isOccluded(ClientLevel level, double camX, double camY, double camZ,
                                     double targetX, double targetY, double targetZ, int maxSteps) {
        double dx = targetX - camX;
        double dy = targetY - camY;
        double dz = targetZ - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        // Never cull very close objects (< 5 blocks)
        if (distSq < 25.0) return false;

        double dist = Math.sqrt(distSq);
        int steps = Math.min(maxSteps, (int) dist);
        if (steps <= 2) return false;

        double stepX = dx / steps;
        double stepY = dy / steps;
        double stepZ = dz / steps;

        BlockPos.MutableBlockPos pos = MUTABLE_POS.get();
        double x = camX + stepX;
        double y = camY + stepY;
        double z = camZ + stepZ;

        int solidHits = 0;
        for (int i = 1; i < steps; i++) {
            pos.set((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
            BlockState state = level.getBlockState(pos);
            if (state.canOcclude() && state.isSolidRender()) {
                solidHits++;
                // Require 2 consecutive/distinct solid hits to eliminate false positives on corners
                if (solidHits >= 2) {
                    return true;
                }
            }
            x += stepX;
            y += stepY;
            z += stepZ;
        }
        return false;
    }
}
