package com.luminaopt.client;

import com.luminaopt.shader.LuminaShaderEngine;
import net.minecraft.client.Minecraft;

import java.nio.file.Path;

/**
 * Loader-agnostic LuminaOpt Client core (works identically on Fabric, NeoForge, and Forge!).
 */
public final class LuminaOptClient {
    private static LuminaConfig config;
    private static final WaterEffectsHandler WATER_EFFECTS = new WaterEffectsHandler();
    private static final LuminaShaderEngine SHADER_ENGINE = new LuminaShaderEngine();

    private LuminaOptClient() {}

    public static void init() {
        getConfig();
    }

    public static LuminaConfig getConfig() {
        if (config == null) {
            Path gameDir = Minecraft.getInstance().gameDirectory.toPath();
            config = new LuminaConfig(gameDir);
            config.load();
        }
        return config;
    }

    public static WaterEffectsHandler getWaterEffects() {
        return WATER_EFFECTS;
    }

    public static LuminaShaderEngine getShaderEngine() {
        return SHADER_ENGINE;
    }
}
