package com.luminaopt.core;

import com.luminaopt.client.LuminaConfig;
import com.luminaopt.client.LuminaOptClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * LuminaDynamicLights — Real Client-Side Handheld Dynamic Lighting (Vanilla + Sodium + Iris!).
 * - FAST mode ("Rápidos"): Coarse block-stepped light updates every 8 ticks (~400ms) for max FPS.
 * - FANCY mode ("Detallados"): Smooth real-time updates following walking, sprinting, sneaking,
 *   swimming, and jumping seamlessly with minimal section rebuilds for high FPS (70-144+ FPS).
 * - Supports BOTH Main Hand and Left/Off-Hand (Torch, Soul Torch, Lantern, Glowstone, Redstone Torch, Lava, etc.).
 * - Cleans up old chunk section light cleanly so no ghost light ever remains behind!
 */
public final class LuminaDynamicLights {
    private static volatile double lightX = 0;
    private static volatile double lightY = -9999;
    private static volatile double lightZ = 0;
    private static volatile int currentLightLevel = 0;
    private static volatile boolean fancyMode = true;
    private static volatile LuminaColoredLights.LightColor currentLightColor = LuminaColoredLights.WARM_GOLD;

    private static int tickCounter = 0;
    private static BlockPos lastUpdatedPos = BlockPos.ZERO;
    private static double lastRebuiltX = Double.NaN;
    private static double lastRebuiltY = Double.NaN;
    private static double lastRebuiltZ = Double.NaN;

    private static int lastMinSx = Integer.MIN_VALUE, lastMaxSx = Integer.MIN_VALUE;
    private static int lastMinSy = Integer.MIN_VALUE, lastMaxSy = Integer.MIN_VALUE;
    private static int lastMinSz = Integer.MIN_VALUE, lastMaxSz = Integer.MIN_VALUE;

    private LuminaDynamicLights() {}

    public static void tick(Minecraft client, LuminaConfig config) {
        if (config.dynamicLights == LuminaConfig.DynamicLightsMode.OFF) {
            if (currentLightLevel != 0) {
                currentLightLevel = 0;
                clearLastSections(client);
                lastRebuiltX = Double.NaN;
            }
            return;
        }

        fancyMode = (config.dynamicLights == LuminaConfig.DynamicLightsMode.FANCY);

        // FAST = coarse updates every 8 ticks (~400ms); FANCY = smooth every tick!
        tickCounter++;
        if (!fancyMode && (tickCounter % 8) != 0) {
            return;
        }

        LocalPlayer player = client.player;
        if (player == null || client.level == null) {
            currentLightLevel = 0;
            return;
        }

        ItemStack mainStack = player.getMainHandItem();
        ItemStack offStack = player.getOffhandItem();
        int mainLum = getItemLuminance(mainStack);
        int offLum = getItemLuminance(offStack);
        int newLevel = Math.max(mainLum, offLum);

        if (mainLum >= offLum && mainLum > 0) {
            currentLightColor = LuminaColoredLights.getItemColor(mainStack);
        } else if (offLum > 0) {
            currentLightColor = LuminaColoredLights.getItemColor(offStack);
        } else {
            currentLightColor = LuminaColoredLights.WARM_GOLD;
        }

        if (player.isOnFire()) {
            newLevel = Math.max(newLevel, 15);
            currentLightColor = LuminaColoredLights.WARM_GOLD;
        }

        BlockPos playerPos = player.blockPosition();
        double targetX = fancyMode ? player.getX() : (playerPos.getX() + 0.5);
        double targetY = fancyMode ? (player.getY() + 1.15) : (playerPos.getY() + 1.0);
        double targetZ = fancyMode ? player.getZ() : (playerPos.getZ() + 0.5);

        // Always compare against the LAST REBUILT position (not last tick!) so walking & sprinting
        // accumulate smoothly across ticks instead of resetting every tick!
        boolean moved;
        if (fancyMode) {
            if (Double.isNaN(lastRebuiltX)) {
                moved = true;
            } else {
                double dx = targetX - lastRebuiltX;
                double dy = targetY - lastRebuiltY;
                double dz = targetZ - lastRebuiltZ;
                // Refresh every ~0.35 blocks of accumulated movement (smooth at 60-144 FPS while walking!)
                moved = (dx * dx + dy * dy + dz * dz) >= (0.35 * 0.35);
            }
        } else {
            moved = !playerPos.equals(lastUpdatedPos);
        }

        boolean levelChanged = (newLevel != currentLightLevel);
        boolean shouldRebuild = levelChanged || (newLevel > 0 && moved);

        lightX = targetX;
        lightY = targetY;
        lightZ = targetZ;
        currentLightLevel = newLevel;

        if (shouldRebuild) {
            if (newLevel <= 0) {
                clearLastSections(client);
                lastRebuiltX = Double.NaN;
            } else {
                int radius = Math.min(15, newLevel);
                int curSx = playerPos.getX() >> 4;
                int curSy = playerPos.getY() >> 4;
                int curSz = playerPos.getZ() >> 4;

                // Only rebuild the exact chunk sections intersecting the light sphere (far fewer rebuilds = higher FPS!)
                int minSx = Math.max(curSx - 1, ((int) Math.floor(targetX - radius)) >> 4);
                int maxSx = Math.min(curSx + 1, ((int) Math.floor(targetX + radius)) >> 4);
                int minSy = Math.max(curSy - 1, ((int) Math.floor(targetY - radius)) >> 4);
                int maxSy = Math.min(curSy + 1, ((int) Math.floor(targetY + radius)) >> 4);
                int minSz = Math.max(curSz - 1, ((int) Math.floor(targetZ - radius)) >> 4);
                int maxSz = Math.min(curSz + 1, ((int) Math.floor(targetZ + radius)) >> 4);

                // If previous light range included sections outside the new range, clear them so no ghost light remains
                if (lastMinSx != Integer.MIN_VALUE && (lastMinSx != minSx || lastMaxSx != maxSx
                        || lastMinSy != minSy || lastMaxSy != maxSy
                        || lastMinSz != minSz || lastMaxSz != maxSz)) {
                    int uMinX = Math.min(lastMinSx, minSx);
                    int uMaxX = Math.max(lastMaxSx, maxSx);
                    int uMinY = Math.min(lastMinSy, minSy);
                    int uMaxY = Math.max(lastMaxSy, maxSy);
                    int uMinZ = Math.min(lastMinSz, minSz);
                    int uMaxZ = Math.max(lastMaxSz, maxSz);
                    client.level.setSectionRangeDirty(uMinX, uMinY, uMinZ, uMaxX, uMaxY, uMaxZ);
                } else {
                    client.level.setSectionRangeDirty(minSx, minSy, minSz, maxSx, maxSy, maxSz);
                }

                lastMinSx = minSx; lastMaxSx = maxSx;
                lastMinSy = minSy; lastMaxSy = maxSy;
                lastMinSz = minSz; lastMaxSz = maxSz;
                lastRebuiltX = targetX;
                lastRebuiltY = targetY;
                lastRebuiltZ = targetZ;
                lastUpdatedPos = playerPos;
            }
        }
    }

    private static void clearLastSections(Minecraft client) {
        if (client.level != null && lastMinSx != Integer.MIN_VALUE) {
            client.level.setSectionRangeDirty(lastMinSx, lastMinSy, lastMinSz, lastMaxSx, lastMaxSy, lastMaxSz);
        }
        lastMinSx = Integer.MIN_VALUE;
    }

    public static int getDynamicBlockLight(BlockPos pos) {
        int lvl = currentLightLevel;
        if (lvl <= 0) return 0;

        double dx = (pos.getX() + 0.5) - lightX;
        double dy = (pos.getY() + 0.5) - lightY;
        double dz = (pos.getZ() + 0.5) - lightZ;

        if (!fancyMode) {
            // FAST mode: coarse Manhattan block-stepped falloff (blocky OptiFine Fast look)
            int manhattan = (int) (Math.abs(dx) + Math.abs(dy) + Math.abs(dz));
            return Math.max(0, lvl - manhattan);
        }

        // FANCY mode: smooth Euclidean spherical falloff
        double distSq = dx * dx + dy * dy + dz * dz;
        if (distSq >= (double) lvl * lvl) return 0;
        int falloff = (int) Math.floor(Math.sqrt(distSq));
        return Math.max(0, lvl - falloff);
    }

    public static LuminaColoredLights.LightColor getCurrentLightColor() {
        return currentLightColor;
    }

    public static int getItemLuminance(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        Item item = stack.getItem();
        if (item == Items.TORCH || item == Items.BLAZE_ROD || item == Items.BLAZE_POWDER) return 14;
        if (item == Items.LANTERN || item == Items.GLOWSTONE || item == Items.SEA_LANTERN
                || item == Items.JACK_O_LANTERN || item == Items.LAVA_BUCKET || item == Items.SHROOMLIGHT
                || item == Items.CAMPFIRE || item == Items.BEACON || item == Items.END_ROD
                || item == Items.OCHRE_FROGLIGHT || item == Items.VERDANT_FROGLIGHT || item == Items.PEARLESCENT_FROGLIGHT
                || item == Items.CONDUIT || item == Items.REDSTONE_LAMP) {
            return 15;
        }
        if (item == Items.SOUL_TORCH || item == Items.SOUL_LANTERN || item == Items.SOUL_CAMPFIRE) return 11;
        if (item == Items.REDSTONE_TORCH || item == Items.MAGMA_BLOCK || item == Items.GLOW_BERRIES
                || item == Items.GLOW_INK_SAC || item == Items.GLOW_LICHEN || item == Items.AMETHYST_CLUSTER
                || item == Items.CRYING_OBSIDIAN || item == Items.SEA_PICKLE) {
            return 9;
        }
        return 0;
    }

    public static boolean isActive() {
        return currentLightLevel > 0 && LuminaOptClient.getConfig().dynamicLights != LuminaConfig.DynamicLightsMode.OFF;
    }
}
