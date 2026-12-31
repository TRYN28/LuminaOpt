package com.luminaopt.client;

import com.luminaopt.shader.LuminaShaderEngine;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;

import java.nio.file.Path;

/**
 * LuminaOpt 2.0 — 100% Standalone Client Entrypoint (Zero External Mod Dependencies).
 */
public final class LuminaOptClient implements ClientModInitializer {
    private static LuminaConfig config;
    private static final WaterEffectsHandler WATER_EFFECTS = new WaterEffectsHandler();
    private static final LuminaShaderEngine SHADER_ENGINE = new LuminaShaderEngine();

    @Override
    public void onInitializeClient() {
        Path gameDir = Minecraft.getInstance().gameDirectory.toPath();
        config = new LuminaConfig(gameDir);
        config.load();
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
