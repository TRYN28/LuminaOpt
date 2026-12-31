package com.luminaopt.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Native Minecraft-styled OptiFine-like Settings Screen for LuminaOpt & LuminaShader.
 * Uses standard vanilla Minecraft Buttons so it matches the game's UI seamlessly.
 */
public final class LuminaSettingsScreen extends Screen {
    private final Screen parent;
    private final LuminaConfig config;

    public LuminaSettingsScreen(Screen parent, LuminaConfig config) {
        super(Component.translatable("luminaopt.title"));
        this.parent = parent;
        this.config = config;
    }

    @Override
    protected void init() {
        int colLeft = this.width / 2 - 155;
        int colRight = this.width / 2 + 5;
        int startY = this.height / 6 + 12;
        int rowH = 24;

        // Row 1: Hardware Profile (Full Width)
        this.addRenderableWidget(Button.builder(
                profileLabel(),
                btn -> {
                    config.profile = config.profile.next();
                    config.applyProfileDefaults();
                    config.save();
                    this.rebuildWidgets();
                }
        ).bounds(colLeft, startY, 310, 20).build());

        // Row 2: Water Splash Particles | Shoreline Foam
        this.addRenderableWidget(Button.builder(
                toggleLabel("luminaopt.water_fx", config.waterSplashEffects),
                btn -> {
                    config.waterSplashEffects = !config.waterSplashEffects;
                    btn.setMessage(toggleLabel("luminaopt.water_fx", config.waterSplashEffects));
                    config.save();
                }
        ).bounds(colLeft, startY + rowH + 6, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                toggleLabel("luminaopt.shore_foam", config.shorelineFoam),
                btn -> {
                    config.shorelineFoam = !config.shorelineFoam;
                    btn.setMessage(toggleLabel("luminaopt.shore_foam", config.shorelineFoam));
                    config.save();
                }
        ).bounds(colRight, startY + rowH + 6, 150, 20).build());

        // Row 3: Water Waves | Pseudo-RT GI
        this.addRenderableWidget(Button.builder(
                toggleLabel("luminaopt.water_waves", config.waterWaves),
                btn -> {
                    config.waterWaves = !config.waterWaves;
                    btn.setMessage(toggleLabel("luminaopt.water_waves", config.waterWaves));
                    config.save();
                }
        ).bounds(colLeft, startY + rowH * 2 + 6, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                toggleLabel("luminaopt.fake_gi", config.fakeGlobalIllumination),
                btn -> {
                    config.fakeGlobalIllumination = !config.fakeGlobalIllumination;
                    btn.setMessage(toggleLabel("luminaopt.fake_gi", config.fakeGlobalIllumination));
                    config.save();
                }
        ).bounds(colRight, startY + rowH * 2 + 6, 150, 20).build());

        // Row 4: Dynamic FPS (Full Width)
        this.addRenderableWidget(Button.builder(
                toggleLabel("luminaopt.dynamic_fps", config.dynamicFps),
                btn -> {
                    config.dynamicFps = !config.dynamicFps;
                    btn.setMessage(toggleLabel("luminaopt.dynamic_fps", config.dynamicFps));
                    config.save();
                }
        ).bounds(colLeft, startY + rowH * 3 + 6, 310, 20).build());

        // Bottom: Done button
        this.addRenderableWidget(Button.builder(
                Component.translatable("luminaopt.done"),
                btn -> {
                    config.save();
                    if (this.minecraft != null) {
                        this.minecraft.setScreenAndShow(parent);
                    }
                }
        ).bounds(this.width / 2 - 100, this.height - 32, 200, 20).build());
    }

    private Component profileLabel() {
        return Component.translatable("luminaopt.profile")
                .append(": ")
                .append(Component.literal(config.profile.getLabel()));
    }

    private Component toggleLabel(String key, boolean enabled) {
        return Component.translatable(key)
                .append(": ")
                .append(Component.translatable(enabled ? "luminaopt.on" : "luminaopt.off"));
    }

    @Override
    public void onClose() {
        config.save();
        if (this.minecraft != null) {
            this.minecraft.setScreenAndShow(parent);
        }
    }
}
