package com.luminaopt.core;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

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
}
