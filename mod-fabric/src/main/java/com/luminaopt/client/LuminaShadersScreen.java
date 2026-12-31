package com.luminaopt.client;

import com.luminaopt.shader.LuminaShaderEngine;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Native Minecraft-styled Shaders Screen (OptiFine-style) built 100% from scratch.
 * Allows selecting LuminaShader (Integrado) or external .zip shaderpacks from shaderpacks/,
 * plus toggling individual shader quality options directly in-game.
 */
public final class LuminaShadersScreen extends Screen {
    private final Screen parent;
    private final LuminaConfig config;

    public LuminaShadersScreen(Screen parent, LuminaConfig config) {
        super(Component.literal("LuminaOpt — Shaders"));
        this.parent = parent;
        this.config = config;
    }

    @Override
    protected void init() {
        int colLeft = this.width / 2 - 155;
        int colRight = this.width / 2 + 5;
        int y = this.height / 6 + 6;
        int row = 24;

        List<String> packs = LuminaOptClient.getShaderEngine().listAvailableShaderPacks(config.getShaderPacksDir());

        // Row 1: Shaders ON/OFF | Cycle Active ShaderPack
        this.addRenderableWidget(Button.builder(
                Component.literal("Shaders: " + (config.shadersEnabled ? "ACTIVADOS" : "DESACTIVADOS")),
                btn -> {
                    config.shadersEnabled = !config.shadersEnabled;
                    config.save();
                    if (this.minecraft != null && this.minecraft.level != null && this.minecraft.player != null) {
                        var bp = this.minecraft.player.blockPosition();
                        this.minecraft.level.setSectionDirtyWithNeighbors(bp.getX() >> 4, bp.getY() >> 4, bp.getZ() >> 4);
                    }
                    this.rebuildWidgets();
                }
        ).bounds(colLeft, y, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Pack: " + config.activeShaderPack),
                btn -> {
                    int idx = packs.indexOf(config.activeShaderPack);
                    config.activeShaderPack = packs.get((idx + 1) % packs.size());
                    config.save();
                    LuminaOptClient.getShaderEngine().reload();
                    this.rebuildWidgets();
                }
        ).bounds(colRight, y, 150, 20).build());

        // Row 2: Shoreline Foam | Water Waves
        this.addRenderableWidget(Button.builder(
                Component.literal("Espuma en Orillas: " + (config.shorelineFoam ? "SI" : "NO")),
                btn -> {
                    config.shorelineFoam = !config.shorelineFoam;
                    config.save();
                    btn.setMessage(Component.literal("Espuma en Orillas: " + (config.shorelineFoam ? "SI" : "NO")));
                }
        ).bounds(colLeft, y + row + 6, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Ondas y Corriente: " + (config.waterWaves ? "SI" : "NO")),
                btn -> {
                    config.waterWaves = !config.waterWaves;
                    config.save();
                    btn.setMessage(Component.literal("Ondas y Corriente: " + (config.waterWaves ? "SI" : "NO")));
                }
        ).bounds(colRight, y + row + 6, 150, 20).build());

        // Row 3: Water Reflections | Pseudo-RT GI
        this.addRenderableWidget(Button.builder(
                Component.literal("Reflejos de Agua: " + (config.waterReflections ? "SI" : "NO")),
                btn -> {
                    config.waterReflections = !config.waterReflections;
                    config.save();
                    btn.setMessage(Component.literal("Reflejos de Agua: " + (config.waterReflections ? "SI" : "NO")));
                }
        ).bounds(colLeft, y + row * 2 + 6, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Iluminacion Pseudo-RT: " + (config.fakeGlobalIllumination ? "SI" : "NO")),
                btn -> {
                    config.fakeGlobalIllumination = !config.fakeGlobalIllumination;
                    config.save();
                    btn.setMessage(Component.literal("Iluminacion Pseudo-RT: " + (config.fakeGlobalIllumination ? "SI" : "NO")));
                }
        ).bounds(colRight, y + row * 2 + 6, 150, 20).build());

        // Row 4: Sun Bloom | Hot-Reload GLSL Shaders
        this.addRenderableWidget(Button.builder(
                Component.literal("Sol y Bloom Realista: " + (config.sunBloom ? "SI" : "NO")),
                btn -> {
                    config.sunBloom = !config.sunBloom;
                    config.save();
                    btn.setMessage(Component.literal("Sol y Bloom Realista: " + (config.sunBloom ? "SI" : "NO")));
                }
        ).bounds(colLeft, y + row * 3 + 6, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Recargar Shaders"),
                btn -> {
                    config.save();
                    LuminaOptClient.getShaderEngine().reload();
                    if (this.minecraft != null && this.minecraft.level != null && this.minecraft.player != null) {
                        var bp = this.minecraft.player.blockPosition();
                        this.minecraft.level.setSectionDirtyWithNeighbors(bp.getX() >> 4, bp.getY() >> 4, bp.getZ() >> 4);
                    }
                }
        ).bounds(colRight, y + row * 3 + 6, 150, 20).build());

        // Bottom: Done
        this.addRenderableWidget(Button.builder(
                Component.literal("Listo"),
                btn -> {
                    config.save();
                    if (this.minecraft != null) this.minecraft.gui.setScreen(parent);
                }
        ).bounds(this.width / 2 - 100, this.height - 32, 200, 20).build());
    }

    @Override
    public void onClose() {
        config.save();
        if (this.minecraft != null) this.minecraft.gui.setScreen(parent);
    }
}
