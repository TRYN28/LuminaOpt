package com.luminaopt.core;

import com.luminaopt.client.LuminaConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * LuminaColoredLights — Complete Registry of Colored Light-Emitting Blocks & Held Items!
 * Maps every light-emitting Minecraft block/item to its natural physical light color (RGB 0..1):
 * - Blue / Cyan: Soul Torch, Soul Lantern, Soul Campfire, Sea Lantern, Conduit, Sculk
 * - Red / Crimson: Redstone Torch, Redstone Lamp, Redstone Ore, Magma Block
 * - Purple / Magenta: Amethyst Cluster/Buds, Crying Obsidian, Respawn Anchor, Nether Portal, Pearlescent Froglight
 * - Green / Emerald: Verdant Froglight, Sea Pickle, Glow Lichen
 * - Warm Gold / Orange: Torch, Lantern, Campfire, Glowstone, Shroomlight, Lava, Jack o'Lantern, Ochre Froglight
 * - Pure White: End Rod, Beacon
 */
public final class LuminaColoredLights {
    public record LightColor(float r, float g, float b) {}

    public static final LightColor WARM_GOLD   = new LightColor(1.00f, 0.64f, 0.24f);
    public static final LightColor SOUL_BLUE   = new LightColor(0.22f, 0.82f, 1.00f);
    public static final LightColor SEA_CYAN    = new LightColor(0.32f, 0.92f, 0.95f);
    public static final LightColor REDSTONE    = new LightColor(1.00f, 0.22f, 0.18f);
    public static final LightColor MAGMA_RED   = new LightColor(1.00f, 0.34f, 0.10f);
    public static final LightColor PURPLE_GLOW = new LightColor(0.78f, 0.34f, 1.00f);
    public static final LightColor GREEN_GLOW  = new LightColor(0.30f, 1.00f, 0.48f);
    public static final LightColor PURE_WHITE  = new LightColor(0.96f, 0.98f, 1.00f);

    private static final Map<Block, LightColor> BLOCK_COLORS = new HashMap<>();
    private static final Map<Item, LightColor> ITEM_COLORS = new HashMap<>();

    private static final Vector3f SMOOTH_TINT = new Vector3f(1.0f, 0.85f, 0.68f);
    private static float targetR = 1.0f, targetG = 0.85f, targetB = 0.68f;
    private static boolean hasColoredSource = false;
    private static int scanTick = 0;
    private static final BlockPos.MutableBlockPos SCAN_POS = new BlockPos.MutableBlockPos();

    static {
        // Blue / Cyan emitters
        register(Blocks.SOUL_TORCH, Items.SOUL_TORCH, SOUL_BLUE);
        register(Blocks.SOUL_WALL_TORCH, null, SOUL_BLUE);
        register(Blocks.SOUL_LANTERN, Items.SOUL_LANTERN, SOUL_BLUE);
        register(Blocks.SOUL_CAMPFIRE, Items.SOUL_CAMPFIRE, SOUL_BLUE);
        register(Blocks.SOUL_FIRE, null, SOUL_BLUE);
        register(Blocks.SEA_LANTERN, Items.SEA_LANTERN, SEA_CYAN);
        register(Blocks.CONDUIT, Items.CONDUIT, SEA_CYAN);
        register(Blocks.SCULK_CATALYST, Items.SCULK_CATALYST, SOUL_BLUE);
        register(Blocks.SCULK_SENSOR, Items.SCULK_SENSOR, SOUL_BLUE);

        // Red emitters
        register(Blocks.REDSTONE_TORCH, Items.REDSTONE_TORCH, REDSTONE);
        register(Blocks.REDSTONE_WALL_TORCH, null, REDSTONE);
        register(Blocks.REDSTONE_ORE, Items.REDSTONE_ORE, REDSTONE);
        register(Blocks.DEEPSLATE_REDSTONE_ORE, Items.DEEPSLATE_REDSTONE_ORE, REDSTONE);
        register(Blocks.MAGMA_BLOCK, Items.MAGMA_BLOCK, MAGMA_RED);

        // Purple / Magenta emitters
        register(Blocks.AMETHYST_CLUSTER, Items.AMETHYST_CLUSTER, PURPLE_GLOW);
        register(Blocks.LARGE_AMETHYST_BUD, Items.LARGE_AMETHYST_BUD, PURPLE_GLOW);
        register(Blocks.MEDIUM_AMETHYST_BUD, Items.MEDIUM_AMETHYST_BUD, PURPLE_GLOW);
        register(Blocks.CRYING_OBSIDIAN, Items.CRYING_OBSIDIAN, PURPLE_GLOW);
        register(Blocks.RESPAWN_ANCHOR, Items.RESPAWN_ANCHOR, PURPLE_GLOW);
        register(Blocks.NETHER_PORTAL, null, PURPLE_GLOW);
        register(Blocks.ENCHANTING_TABLE, Items.ENCHANTING_TABLE, PURPLE_GLOW);
        register(Blocks.PEARLESCENT_FROGLIGHT, Items.PEARLESCENT_FROGLIGHT, PURPLE_GLOW);

        // Green emitters
        register(Blocks.VERDANT_FROGLIGHT, Items.VERDANT_FROGLIGHT, GREEN_GLOW);
        register(Blocks.SEA_PICKLE, Items.SEA_PICKLE, GREEN_GLOW);
        register(Blocks.GLOW_LICHEN, Items.GLOW_LICHEN, GREEN_GLOW);

        // Warm Gold / Orange emitters
        register(Blocks.TORCH, Items.TORCH, WARM_GOLD);
        register(Blocks.WALL_TORCH, null, WARM_GOLD);
        register(Blocks.LANTERN, Items.LANTERN, WARM_GOLD);
        register(Blocks.CAMPFIRE, Items.CAMPFIRE, WARM_GOLD);
        register(Blocks.GLOWSTONE, Items.GLOWSTONE, WARM_GOLD);
        register(Blocks.SHROOMLIGHT, Items.SHROOMLIGHT, WARM_GOLD);
        register(Blocks.JACK_O_LANTERN, Items.JACK_O_LANTERN, WARM_GOLD);
        register(Blocks.OCHRE_FROGLIGHT, Items.OCHRE_FROGLIGHT, WARM_GOLD);
        register(Blocks.LAVA, Items.LAVA_BUCKET, MAGMA_RED);
        register(Blocks.FIRE, null, WARM_GOLD);
        register(Blocks.REDSTONE_LAMP, Items.REDSTONE_LAMP, WARM_GOLD);

        // White emitters
        register(Blocks.END_ROD, Items.END_ROD, PURE_WHITE);
        register(Blocks.BEACON, Items.BEACON, PURE_WHITE);
    }

    private static void register(Block block, Item item, LightColor color) {
        if (block != null) BLOCK_COLORS.put(block, color);
        if (item != null) ITEM_COLORS.put(item, color);
    }

    private LuminaColoredLights() {}

    public static LightColor getBlockColor(Block block) {
        return BLOCK_COLORS.getOrDefault(block, WARM_GOLD);
    }

    public static LightColor getItemColor(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return WARM_GOLD;
        return ITEM_COLORS.getOrDefault(stack.getItem(), WARM_GOLD);
    }

    /**
     * Scans nearby colored light-emitting blocks + held items (main & left hand)
     * and smoothly updates the live RGB tint applied to Minecraft's Lightmap
     * (works in 100% Vanilla without shaders, OpenGL, Vulkan, Sodium, AND external shaders!).
     */
    public static void tick(Minecraft client, LuminaConfig config) {
        if (!config.coloredLights || client.player == null || client.level == null) {
            hasColoredSource = false;
            return;
        }

        if ((++scanTick & 3) == 0) {
            LocalPlayer player = client.player;
            ClientLevel level = client.level;
            float sumR = 0f, sumG = 0f, sumB = 0f, totalWeight = 0f;

            // 1. Handheld light emitter (main hand or off-hand) gets strong weight!
            ItemStack main = player.getMainHandItem();
            ItemStack off = player.getOffhandItem();
            if (ITEM_COLORS.containsKey(main.getItem())) {
                LightColor c = ITEM_COLORS.get(main.getItem());
                sumR += c.r * 3.5f; sumG += c.g * 3.5f; sumB += c.b * 3.5f; totalWeight += 3.5f;
            }
            if (ITEM_COLORS.containsKey(off.getItem())) {
                LightColor c = ITEM_COLORS.get(off.getItem());
                sumR += c.r * 3.5f; sumG += c.g * 3.5f; sumB += c.b * 3.5f; totalWeight += 3.5f;
            }

            // 2. Scan nearby placed colored light blocks (radius 8, stride 1 in inner core, 2 outer)
            int px = (int) Math.floor(player.getX());
            int py = (int) Math.floor(player.getY() + 1.0);
            int pz = (int) Math.floor(player.getZ());
            for (int dx = -7; dx <= 7; dx += 1) {
                for (int dy = -4; dy <= 4; dy += 1) {
                    for (int dz = -7; dz <= 7; dz += 1) {
                        SCAN_POS.set(px + dx, py + dy, pz + dz);
                        Block b = level.getBlockState(SCAN_POS).getBlock();
                        LightColor c = BLOCK_COLORS.get(b);
                        if (c != null) {
                            float distSq = dx * dx + dy * dy + dz * dz + 1.0f;
                            float w = 10.0f / distSq;
                            sumR += c.r * w;
                            sumG += c.g * w;
                            sumB += c.b * w;
                            totalWeight += w;
                        }
                    }
                }
            }

            if (totalWeight > 0.05f) {
                targetR = Math.min(1.0f, sumR / totalWeight);
                targetG = Math.min(1.0f, sumG / totalWeight);
                targetB = Math.min(1.0f, sumB / totalWeight);
                hasColoredSource = true;
            } else {
                hasColoredSource = false;
            }
        }

        // Smoothly interpolate tint every tick so color transitions feel natural
        float dstR = hasColoredSource ? targetR : 1.0f;
        float dstG = hasColoredSource ? targetG : 0.88f;
        float dstB = hasColoredSource ? targetB : 0.72f;
        SMOOTH_TINT.x += (dstR - SMOOTH_TINT.x) * 0.14f;
        SMOOTH_TINT.y += (dstG - SMOOTH_TINT.y) * 0.14f;
        SMOOTH_TINT.z += (dstB - SMOOTH_TINT.z) * 0.14f;
    }

    public static boolean hasActiveColoredLight() {
        return hasColoredSource;
    }

    public static Vector3f getSmoothBlockLightTint() {
        return new Vector3f(SMOOTH_TINT);
    }
}
