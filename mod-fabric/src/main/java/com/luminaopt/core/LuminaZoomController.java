package com.luminaopt.core;

import com.luminaopt.client.LuminaConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

/**
 * OptiFine-style Cinematic Zoom (Hold C key):
 * - Smoothly zooms FOV to 0.23x while holding C in-game.
 * - Enables Minecraft's smooth cinematic camera automatically while zoomed.
 * - Restores the player's exact previous smoothCamera state and FOV on release.
 * - Can be enabled/disabled anytime from Opciones de graficos -> Otro... / Detalles...
 */
public final class LuminaZoomController {
    private static boolean zooming = false;
    private static boolean savedSmoothCamera = false;
    private static float currentMultiplier = 1.0f;

    private LuminaZoomController() {}

    public static void tick(Minecraft mc, LuminaConfig cfg) {
        boolean wantZoom = cfg.zoomEnabled
                && mc.player != null
                && mc.level != null
                && mc.gui.screen() == null
                && InputConstants.isKeyDown(InputConstants.KEY_C);

        if (wantZoom && !zooming) {
            savedSmoothCamera = mc.options.smoothCamera;
            mc.options.smoothCamera = true;
            zooming = true;
        } else if (!wantZoom && zooming) {
            mc.options.smoothCamera = savedSmoothCamera;
            zooming = false;
        }
    }

    public static float getSmoothedFovMultiplier() {
        float target = zooming ? 0.23f : 1.0f;
        currentMultiplier += (target - currentMultiplier) * 0.28f;
        if (Math.abs(target - currentMultiplier) < 0.002f) {
            currentMultiplier = target;
        }
        return currentMultiplier;
    }

    public static boolean isZooming() {
        return zooming;
    }
}
