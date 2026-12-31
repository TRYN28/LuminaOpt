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
 * LuminaDynamicLights — Real Client-Side Handheld Dynamic Lighting (OpenGL + Vulkan!).
 * Supports holding torches, lanterns, glowstone, lava buckets, blaze rods, campfires, etc.
 * in EITHER the main hand OR the left/off-hand!
 */
public final class LuminaDynamicLights {
    private static volatile double lightX = 0;
    private static volatile double lightY = -9999;
    private static volatile double lightZ = 0;
    private static volatile int currentLightLevel = 0;
    private static int tickCounter = 0;
    private static BlockPos lastUpdatedPos = BlockPos.ZERO;

    private LuminaDynamicLights() {}

    public static void tick(Minecraft client, LuminaConfig config) {
        if (config.dynamicLights == LuminaConfig.DynamicLightsMode.OFF) {
            if (currentLightLevel != 0) {
                currentLightLevel = 0;
                refreshChunkLight(client);
            }
            return;
        }

        // Fast mode updates every 4 ticks; Fancy mode updates every tick smoothly
        tickCounter++;
        if (config.dynamicLights == LuminaConfig.DynamicLightsMode.FAST && (tickCounter & 3) != 0) {
            return;
        }

        LocalPlayer player = client.player;
        if (player == null || client.level == null) {
            currentLightLevel = 0;
            return;
        }

        int mainLum = getItemLuminance(player.getMainHandItem());
        int offLum = getItemLuminance(player.getOffhandItem());
        int newLevel = Math.max(mainLum, offLum);

        if (player.isOnFire()) {
            newLevel = Math.max(newLevel, 15);
        }

        BlockPos playerPos = player.blockPosition();
        boolean changed = (newLevel != currentLightLevel)
                || (newLevel > 0 && !playerPos.equals(lastUpdatedPos));

        lightX = player.getX();
        lightY = player.getY() + 1.1;
        lightZ = player.getZ();
        currentLightLevel = newLevel;

        if (changed) {
            lastUpdatedPos = playerPos;
            refreshChunkLight(client);
        }
    }

    private static void refreshChunkLight(Minecraft client) {
        if (client.level != null && client.player != null) {
            BlockPos bp = client.player.blockPosition();
            // ONLY mark the player's local 16x16x16 section + neighbors dirty for smooth light rebuild!
            // NEVER call clearVisibleSections() (which hides the entire world!).
            client.level.setSectionDirtyWithNeighbors(bp.getX() >> 4, bp.getY() >> 4, bp.getZ() >> 4);
        }
    }

    /**
     * Called from BlockLightDynamicMixin (works on BOTH OpenGL and Vulkan!).
     */
    public static int getDynamicBlockLight(BlockPos pos) {
        int lvl = currentLightLevel;
        if (lvl <= 0) return 0;

        double dx = (pos.getX() + 0.5) - lightX;
        double dy = (pos.getY() + 0.5) - lightY;
        double dz = (pos.getZ() + 0.5) - lightZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        double maxR = lvl;
        if (distSq >= maxR * maxR) return 0;

        int falloff = (int) Math.floor(Math.sqrt(distSq));
        return Math.max(0, lvl - falloff);
    }

    public static int getItemLuminance(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        Item item = stack.getItem();
        if (item == Items.TORCH || item == Items.BLAZE_ROD || item == Items.BLAZE_POWDER) return 14;
        if (item == Items.LANTERN || item == Items.GLOWSTONE || item == Items.SEA_LANTERN
                || item == Items.JACK_O_LANTERN || item == Items.LAVA_BUCKET || item == Items.SHROOMLIGHT
                || item == Items.CAMPFIRE || item == Items.BEACON || item == Items.END_ROD
                || item == Items.OCHRE_FROGLIGHT || item == Items.VERDANT_FROGLIGHT || item == Items.PEARLESCENT_FROGLIGHT) {
            return 15;
        }
        if (item == Items.SOUL_TORCH || item == Items.SOUL_LANTERN || item == Items.SOUL_CAMPFIRE) return 10;
        if (item == Items.REDSTONE_TORCH || item == Items.MAGMA_BLOCK || item == Items.GLOW_BERRIES
                || item == Items.GLOW_INK_SAC || item == Items.GLOW_LICHEN) {
            return 8;
        }
        return 0;
    }

    public static boolean isActive() {
        return currentLightLevel > 0 && LuminaOptClient.getConfig().dynamicLights != LuminaConfig.DynamicLightsMode.OFF;
    }
}
