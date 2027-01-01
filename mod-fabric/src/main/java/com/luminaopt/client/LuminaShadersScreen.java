package com.luminaopt.client;

import com.luminaopt.shader.LuminaShaderPackLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Native OptiFine-style Shaders Screen:
 * - Auto-discovers external .zip files AND unzipped shader folders from BOTH
 *   <.minecraft>/shaderpacks AND <profile>/shaderpacks!
 * - Includes "Carpeta de Shaders..." button to open .minecraft/shaderpacks directly.
 * - Includes live hot-reload ("Recargar Shaders") and individual quality toggles.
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
        int y = this.height / 6 + 2;
        int row = 24;

        List<String> packs = LuminaOptClient.getShaderEngine().listAvailableShaderPacks(config.getShaderPacksDir());
        if (!packs.contains(config.activeShaderPack) && !packs.isEmpty()) {
            config.activeShaderPack = packs.get(0);
        }

        // Row 1: Shaders ON/OFF | Select Active ShaderPack (.zip or folder!)
        this.addRenderableWidget(Button.builder(
                Component.literal("Shaders: " + (config.shadersEnabled ? "ACTIVADOS" : "DESACTIVADOS")),
                btn -> {
                    config.shadersEnabled = !config.shadersEnabled;
                    config.save();
                    triggerFullShaderReload();
                }
        ).bounds(colLeft, y, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Pack (" + packs.size() + "): " + trimName(config.activeShaderPack, 14)),
                btn -> {
                    int idx = packs.indexOf(config.activeShaderPack);
                    config.activeShaderPack = packs.get((idx + 1) % packs.size());
                    config.save();
                    triggerFullShaderReload();
                }
        ).bounds(colRight, y, 150, 20).build());

        // Row 2: Shoreline Foam | Water Waves
        this.addRenderableWidget(Button.builder(
                Component.literal("Espuma en Orillas: " + (config.shorelineFoam ? "SÍ" : "NO")),
                btn -> {
                    config.shorelineFoam = !config.shorelineFoam;
                    config.save();
                    btn.setMessage(Component.literal("Espuma en Orillas: " + (config.shorelineFoam ? "SÍ" : "NO")));
                }
        ).bounds(colLeft, y + row + 4, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Ondas y Agua 3D: " + (config.waterWaves ? "SÍ" : "NO")),
                btn -> {
                    config.waterWaves = !config.waterWaves;
                    config.save();
                    btn.setMessage(Component.literal("Ondas y Agua 3D: " + (config.waterWaves ? "SÍ" : "NO")));
                }
        ).bounds(colRight, y + row + 4, 150, 20).build());

        // Row 3: Water Reflections | Ray-Marched Shadows
        this.addRenderableWidget(Button.builder(
                Component.literal("Reflejos Agua SSR: " + (config.waterReflections ? "SÍ" : "NO")),
                btn -> {
                    config.waterReflections = !config.waterReflections;
                    config.save();
                    btn.setMessage(Component.literal("Reflejos Agua SSR: " + (config.waterReflections ? "SÍ" : "NO")));
                }
        ).bounds(colLeft, y + row * 2 + 4, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Sombras 3D: " + (config.fakeGlobalIllumination ? "SÍ" : "NO")),
                btn -> {
                    config.fakeGlobalIllumination = !config.fakeGlobalIllumination;
                    config.save();
                    btn.setMessage(Component.literal("Sombras 3D: " + (config.fakeGlobalIllumination ? "SÍ" : "NO")));
                }
        ).bounds(colRight, y + row * 2 + 4, 150, 20).build());

        // Row 4: Sun & Emissive Bloom | Hot-Reload Shaders
        this.addRenderableWidget(Button.builder(
                Component.literal("Bloom y Emisivos: " + (config.sunBloom ? "SÍ" : "NO")),
                btn -> {
                    config.sunBloom = !config.sunBloom;
                    config.save();
                    btn.setMessage(Component.literal("Bloom y Emisivos: " + (config.sunBloom ? "SÍ" : "NO")));
                }
        ).bounds(colLeft, y + row * 3 + 4, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Recargar Shaders"),
                btn -> {
                    config.save();
                    triggerFullShaderReload();
                }
        ).bounds(colRight, y + row * 3 + 4, 150, 20).build());

        // Row 5: Open .minecraft/shaderpacks Folder! | Done
        this.addRenderableWidget(Button.builder(
                Component.literal("Carpeta de Shaders..."),
                btn -> openShadersFolder()
        ).bounds(colLeft, y + row * 4 + 12, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Aceptar"),
                btn -> onClose()
        ).bounds(colRight, y + row * 4 + 12, 150, 20).build());
    }

    private void triggerFullShaderReload() {
        LuminaOptClient.getShaderEngine().reload();
        if (this.minecraft != null) {
            this.minecraft.reloadResourcePacks();
        }
        this.rebuildWidgets();
    }

    private void openShadersFolder() {
        try {
            Path globalDir = LuminaShaderPackLoader.getGlobalMinecraftShaderPacksDir();
            Files.createDirectories(globalDir);
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) {
                new ProcessBuilder("explorer.exe", globalDir.toAbsolutePath().toString()).start();
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", globalDir.toAbsolutePath().toString()).start();
            } else {
                new ProcessBuilder("xdg-open", globalDir.toAbsolutePath().toString()).start();
            }
        } catch (Throwable ignored) {}
    }

    private static String trimName(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 2) + "..";
    }

    @Override
    public void onClose() {
        config.save();
        if (this.minecraft != null) this.minecraft.gui.setScreen(parent);
    }
}
