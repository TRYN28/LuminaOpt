package com.luminaopt.core;

import com.luminaopt.client.LuminaConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

/**
 * 3-Level Tap-Hold Cinematic Zoom (Key C):
 * - 1st press & hold C  -> Level 1 Zoom (0.28x FOV, ~3.5x magnification)
 * - 2nd tap & hold C    -> Level 2 Zoom (0.14x FOV, ~7x magnification)
 * - 3rd tap & hold C    -> Level 3 Ultra Zoom (0.06x FOV, ~16.5x magnification)
 * Enables smooth cinematic camera while zoomed; restores original FOV & camera on release!
 */
public final class LuminaZoomController {
    private static final long MULTI_TAP_WINDOW_MS = 380L;
    private static final float[] ZOOM_LEVELS = { 1.0f, 0.28f, 0.14f, 0.06f };

    private static boolean wasKeyDown = false;
    private static boolean zooming = false;
    private static int zoomLevel = 0; // 0 = off, 1 = normal, 2 = medium, 3 = ultra
    private static long lastReleaseTimeMs = 0L;
    private static boolean savedSmoothCamera = false;
    private static float currentMultiplier = 1.0f;

    private LuminaZoomController() {}

    public static void tick(Minecraft mc, LuminaConfig cfg) {
        boolean canZoom = cfg.zoomEnabled
                && mc.player != null
                && mc.level != null
                && mc.gui.screen() == null;

        boolean keyDown = canZoom && InputConstants.isKeyDown(InputConstants.KEY_C);
        long now = System.currentTimeMillis();

        if (keyDown && !wasKeyDown) {
            // Rising edge of C key: check if within multi-tap window
            if ((now - lastReleaseTimeMs) <= MULTI_TAP_WINDOW_MS && zoomLevel > 0) {
                zoomLevel = Math.min(3, zoomLevel + 1);
            } else {
                zoomLevel = 1;
            }
            if (!zooming) {
                savedSmoothCamera = mc.options.smoothCamera;
                mc.options.smoothCamera = true;
                zooming = true;
            }
        } else if (!keyDown && wasKeyDown) {
            // Falling edge of C key: exit zoom & record timestamp for double/triple tap
            lastReleaseTimeMs = now;
            if (zooming) {
                mc.options.smoothCamera = savedSmoothCamera;
                zooming = false;
            }
        } else if (!canZoom && zooming) {
            mc.options.smoothCamera = savedSmoothCamera;
            zooming = false;
            zoomLevel = 0;
        }

        // Reset tap chain once multi-tap window expires while key is released
        if (!zooming && zoomLevel > 0 && (now - lastReleaseTimeMs) > MULTI_TAP_WINDOW_MS) {
            zoomLevel = 0;
        }

        wasKeyDown = keyDown;
    }

    public static float getSmoothedFovMultiplier() {
        float target = zooming ? ZOOM_LEVELS[Math.max(1, Math.min(3, zoomLevel))] : 1.0f;
        currentMultiplier += (target - currentMultiplier) * 0.28f;
        if (Math.abs(target - currentMultiplier) < 0.0015f) {
            currentMultiplier = target;
        }
        return currentMultiplier;
    }

    public static boolean isZooming() { return zooming; }
    public static int getZoomLevel() { return zooming ? zoomLevel : 0; }
}
