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
 * - FAST mode ("Rápidos"): Coarse block-stepped light updates every 10 ticks (~500ms) for max FPS.
 * - FANCY mode ("Detallados"): Smooth 1-tick real-time updates (60-144+ FPS) with continuous radial falloff.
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
    private static int lastSecX = Integer.MIN_VALUE;
    private static int lastSecY = Integer.MIN_VALUE;
    private static int lastSecZ = Integer.MIN_VALUE;

    private LuminaDynamicLights() {}

    public static void tick(Minecraft client, LuminaConfig config) {
        if (config.dynamicLights == LuminaConfig.DynamicLightsMode.OFF) {
            if (currentLightLevel != 0) {
                currentLightLevel = 0;
                refreshSections(client, lastSecX, lastSecY, lastSecZ);
                lastSecX = Integer.MIN_VALUE;
            }
            return;
        }

        fancyMode = (config.dynamicLights == LuminaConfig.DynamicLightsMode.FANCY);

        // FAST = coarse updates every 10 ticks (~500ms); FANCY = smooth every single tick!
        tickCounter++;
        if (!fancyMode && (tickCounter % 10) != 0) {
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
        boolean moved = fancyMode
                ? (Math.abs(player.getX() - lightX) > 0.35 || Math.abs(player.getY() + 1.1 - lightY) > 0.35 || Math.abs(player.getZ() - lightZ) > 0.35)
                : !playerPos.equals(lastUpdatedPos);

        boolean changed = (newLevel != currentLightLevel) || (newLevel > 0 && moved);

        // In FAST mode, snap light position to integer block center (coarse blocky look!)
        if (fancyMode) {
            lightX = player.getX();
            lightY = player.getY() + 1.1;
            lightZ = player.getZ();
        } else {
            lightX = playerPos.getX() + 0.5;
            lightY = playerPos.getY() + 1.0;
            lightZ = playerPos.getZ() + 0.5;
        }
        currentLightLevel = newLevel;

        if (changed) {
            int curSecX = playerPos.getX() >> 4;
            int curSecY = playerPos.getY() >> 4;
            int curSecZ = playerPos.getZ() >> 4;

            // Refresh previous section if player crossed a chunk boundary or put away light
            if (lastSecX != Integer.MIN_VALUE && (lastSecX != curSecX || lastSecY != curSecY || lastSecZ != curSecZ)) {
                refreshSections(client, lastSecX, lastSecY, lastSecZ);
            }
            refreshSections(client, curSecX, curSecY, curSecZ);

            lastUpdatedPos = playerPos;
            lastSecX = curSecX;
            lastSecY = curSecY;
            lastSecZ = curSecZ;
        }
    }

    private static void refreshSections(Minecraft client, int sx, int sy, int sz) {
        if (client.level != null && sx != Integer.MIN_VALUE) {
            client.level.setSectionDirtyWithNeighbors(sx, sy, sz);
        }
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
