package com.luminaopt.client;

import com.luminaopt.lod.LuminaLodManager;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Native Minecraft-styled OptiFine-like Settings Screen for LuminaOpt 2.0 (100% Standalone).
 */
public final class LuminaSettingsScreen extends Screen {
    private final Screen parent;
    private final LuminaConfig config;

    public LuminaSettingsScreen(Screen parent, LuminaConfig config) {
        super(Component.literal("LuminaOpt 2.0 — Motor Propio de Optimizacion"));
        this.parent = parent;
        this.config = config;
    }

    @Override
    protected void init() {
        int colLeft = this.width / 2 - 155;
        int colRight = this.width / 2 + 5;
        int startY = this.height / 6 + 2;
        int rowH = 24;

        // Row 1: Hardware Profile (Full Width)
        this.addRenderableWidget(Button.builder(
                Component.literal("Perfil: " + config.profile.getLabel()),
                btn -> {
                    config.profile = config.profile.next();
                    config.applyProfileDefaults();
                    config.save();
                    this.rebuildWidgets();
                }
        ).bounds(colLeft, startY, 310, 20).build());

        // Row 2: Graphics Backend (OpenGL / Vulkan) | 200-Chunk LOD Distance
        this.addRenderableWidget(Button.builder(
                Component.literal("Motor: " + config.backend.getLabel()),
                btn -> {
                    config.backend = config.backend.next();
                    config.save();
                    btn.setMessage(Component.literal("Motor: " + config.backend.getLabel()));
                }
        ).bounds(colLeft, startY + rowH + 4, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Chunks LOD: " + config.lodChunkDistance + " (" + LuminaLodManager.getCachedCount() + ")"),
                btn -> {
                    config.cycleLodDistance();
                    config.save();
                    btn.setMessage(Component.literal("Chunks LOD: " + config.lodChunkDistance + " (" + LuminaLodManager.getCachedCount() + ")"));
                }
        ).bounds(colRight, startY + rowH + 4, 150, 20).build());

        // Row 3: FastMath | 3D Occlusion Culling
        this.addRenderableWidget(Button.builder(
                Component.literal("Lumina FastMath: " + (config.fastMath ? "SI" : "NO")),
                btn -> {
                    config.fastMath = !config.fastMath;
                    config.save();
                    btn.setMessage(Component.literal("Lumina FastMath: " + (config.fastMath ? "SI" : "NO")));
                }
        ).bounds(colLeft, startY + rowH * 2 + 4, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Occlusion Culling 3D: " + (config.occlusionCulling ? "SI" : "NO")),
                btn -> {
                    config.occlusionCulling = !config.occlusionCulling;
                    config.save();
                    btn.setMessage(Component.literal("Occlusion Culling 3D: " + (config.occlusionCulling ? "SI" : "NO")));
                }
        ).bounds(colRight, startY + rowH * 2 + 4, 150, 20).build());

        // Row 4: Particle Culling | Water Splash & Swim FX
        this.addRenderableWidget(Button.builder(
                Component.literal("Culling Particulas: " + (config.particleCulling ? "SI" : "NO")),
                btn -> {
                    config.particleCulling = !config.particleCulling;
                    config.save();
                    btn.setMessage(Component.literal("Culling Particulas: " + (config.particleCulling ? "SI" : "NO")));
                }
        ).bounds(colLeft, startY + rowH * 3 + 4, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Chapuzon/Nado Agua: " + (config.waterSplashEffects ? "SI" : "NO")),
                btn -> {
                    config.waterSplashEffects = !config.waterSplashEffects;
                    config.save();
                    btn.setMessage(Component.literal("Chapuzon/Nado Agua: " + (config.waterSplashEffects ? "SI" : "NO")));
                }
        ).bounds(colRight, startY + rowH * 3 + 4, 150, 20).build());

        // Row 5: Dynamic FPS | Shaders Screen
        this.addRenderableWidget(Button.builder(
                Component.literal("FPS Dinamico: " + (config.dynamicFps ? "SI" : "NO")),
                btn -> {
                    config.dynamicFps = !config.dynamicFps;
                    config.save();
                    btn.setMessage(Component.literal("FPS Dinamico: " + (config.dynamicFps ? "SI" : "NO")));
                }
        ).bounds(colLeft, startY + rowH * 4 + 4, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Shaders Lumina..."),
                btn -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreenAndShow(new LuminaShadersScreen(this, config));
                    }
                }
        ).bounds(colRight, startY + rowH * 4 + 4, 150, 20).build());

        // Bottom: Done button
        this.addRenderableWidget(Button.builder(
                Component.literal("Listo"),
                btn -> {
                    config.save();
                    if (this.minecraft != null) this.minecraft.setScreenAndShow(parent);
                }
        ).bounds(this.width / 2 - 100, this.height - 30, 200, 20).build());
    }

    @Override
    public void onClose() {
        config.save();
        if (this.minecraft != null) this.minecraft.setScreenAndShow(parent);
    }
}
