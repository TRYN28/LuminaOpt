package com.luminaopt.client;

import com.luminaopt.shader.LuminaShaderEngine;
import com.luminaopt.shader.LuminaShaderPackLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * OptiFine/Iris-style Shaders Screen with a real clickable & scrollable shader list:
 * - Left panel: List of all available shaders ((DESACTIVADO), LuminaShader (Integrado),
 *   and every .zip or unzipped folder in .minecraft/shaderpacks!). Click to select!
 * - Right panel: Shader quality options + Saturation slider (-100%..+200%).
 * - Bottom: "Carpeta de Shaders...", "Recargar", and "Aceptar" (applies selected shader
 *   with a real Minecraft reload screen!).
 */
public final class LuminaShadersScreen extends Screen {
    private static final String OFF_ITEM = "(DESACTIVADO)";
    private static final int VISIBLE_ROWS = 6;

    private final Screen parent;
    private final LuminaConfig config;
    private String pendingSelection;
    private int scrollOffset = 0;

    public LuminaShadersScreen(Screen parent, LuminaConfig config) {
        super(Component.literal("Shaders"));
        this.parent = parent;
        this.config = config;
        this.pendingSelection = config.shadersEnabled ? config.activeShaderPack : OFF_ITEM;
    }

    @Override
    protected void init() {
        List<String> items = new ArrayList<>();
        items.add(OFF_ITEM);
        items.addAll(LuminaOptClient.getShaderEngine().listAvailableShaderPacks(config.getShaderPacksDir()));
        if (!items.contains(pendingSelection)) {
            pendingSelection = LuminaShaderEngine.BUILTIN_PACK;
        }

        int maxScroll = Math.max(0, items.size() - VISIBLE_ROWS);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        int listX = this.width / 2 - 190;
        int listW = 215;
        int optX = this.width / 2 + 35;
        int optW = 155;
        int topY = 30;
        int rowH = 22;

        // Left: Clickable Shader List
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scrollOffset + i;
            if (idx >= items.size()) break;
            String packName = items.get(idx);
            boolean selected = packName.equals(pendingSelection);
            String display = selected ? ("► " + trimName(packName, 24) + " ◄") : trimName(packName, 28);

            this.addRenderableWidget(Button.builder(
                    Component.literal(display),
                    b -> {
                        pendingSelection = packName;
                        this.rebuildWidgets();
                    }
            ).bounds(listX, topY + i * rowH, listW, 20).build());
        }

        // Scroll controls if list has more than VISIBLE_ROWS items
        if (items.size() > VISIBLE_ROWS) {
            int scrollY = topY + VISIBLE_ROWS * rowH + 2;
            this.addRenderableWidget(Button.builder(Component.literal("▲ Subir"), b -> {
                if (scrollOffset > 0) { scrollOffset--; this.rebuildWidgets(); }
            }).bounds(listX, scrollY, 105, 18).build());

            this.addRenderableWidget(Button.builder(Component.literal("▼ Bajar"), b -> {
                if (scrollOffset < maxScroll) { scrollOffset++; this.rebuildWidgets(); }
            }).bounds(listX + 110, scrollY, 105, 18).build());
        }

        // Right: Live Shader Options
        this.addRenderableWidget(Button.builder(
                Component.literal("Sombras 3D: " + (config.fakeGlobalIllumination ? "SÍ" : "NO")),
                b -> { config.fakeGlobalIllumination = !config.fakeGlobalIllumination; config.save(); this.rebuildWidgets(); }
        ).bounds(optX, topY, optW, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Ondas y Agua 3D: " + (config.waterWaves ? "SÍ" : "NO")),
                b -> { config.waterWaves = !config.waterWaves; config.save(); this.rebuildWidgets(); }
        ).bounds(optX, topY + rowH, optW, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Espuma Orillas: " + (config.shorelineFoam ? "SÍ" : "NO")),
                b -> { config.shorelineFoam = !config.shorelineFoam; config.save(); this.rebuildWidgets(); }
        ).bounds(optX, topY + rowH * 2, optW, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Reflejos SSR: " + (config.waterReflections ? "SÍ" : "NO")),
                b -> { config.waterReflections = !config.waterReflections; config.save(); this.rebuildWidgets(); }
        ).bounds(optX, topY + rowH * 3, optW, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Bloom Emisivos: " + (config.sunBloom ? "SÍ" : "NO")),
                b -> { config.sunBloom = !config.sunBloom; config.save(); this.rebuildWidgets(); }
        ).bounds(optX, topY + rowH * 4, optW, 20).build());

        this.addRenderableWidget(new LuminaSlider(
                optX, topY + rowH * 5, optW, 20,
                LuminaSlider.fromInt(config.saturationPct, -100, 200),
                v -> {
                    int s = LuminaSlider.toInt(v, -100, 200);
                    return "Saturación: " + (s == 0 ? "0% (Def.)" : (s > 0 ? "+" + s + "%" : s + "%"));
                },
                v -> { config.saturationPct = LuminaSlider.toInt(v, -100, 200); config.save(); }
        ));

        // Bottom bar: Carpeta de Shaders... | Recargar | Aceptar (applies selected shader!)
        int bottomY = this.height - 28;
        this.addRenderableWidget(Button.builder(
                Component.literal("Carpeta de Shaders..."),
                b -> openShadersFolder()
        ).bounds(this.width / 2 - 190, bottomY, 130, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Recargar"),
                b -> applySelectedAndReload(false)
        ).bounds(this.width / 2 - 52, bottomY, 100, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Aceptar"),
                b -> applySelectedAndReload(true)
        ).bounds(this.width / 2 + 56, bottomY, 134, 20).build());
    }

    private void applySelectedAndReload(boolean closeAfter) {
        boolean prevEnabled = config.shadersEnabled;
        String prevPack = config.activeShaderPack;

        if (OFF_ITEM.equals(pendingSelection)) {
            config.shadersEnabled = false;
        } else {
            config.shadersEnabled = true;
            config.activeShaderPack = pendingSelection;
        }
        config.save();

        boolean changed = (prevEnabled != config.shadersEnabled) || !pendingSelection.equals(prevPack);
        LuminaOptClient.getShaderEngine().reload();

        if (this.minecraft != null) {
            if (changed || !closeAfter) {
                this.minecraft.reloadResourcePacks();
            }
            if (closeAfter) {
                this.minecraft.gui.setScreen(parent);
            } else {
                this.rebuildWidgets();
            }
        }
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
