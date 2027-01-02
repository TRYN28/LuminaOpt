package com.luminaopt.shader;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Constructor;

/**
 * Seamless runtime bridge between LuminaOpt's OptiFine-style UI and Iris Shaders'
 * full multi-pass G-buffer/Shadow shader pipeline (BSL, Sildur's, Complementary, LuminaShader).
 * Uses zero compile-time dependency on Iris so LuminaOpt compiles cleanly standalone.
 */
public final class IrisBridge {
    private static Boolean irisPresent = null;

    private IrisBridge() {}

    public static boolean isIrisLoaded() {
        if (irisPresent == null) {
            try {
                Class.forName("net.irisshaders.iris.gui.screen.ShaderPackScreen", false, IrisBridge.class.getClassLoader());
                irisPresent = Boolean.TRUE;
            } catch (Throwable ignored) {
                irisPresent = Boolean.FALSE;
            }
        }
        return irisPresent;
    }

    /**
     * Opens Iris's native scrollable ShaderPack selection screen directly from LuminaOpt's
     * "Shaders..." button. Returns true if Iris screen was opened, false to fall back to LuminaShadersScreen.
     */
    public static boolean openIrisShaderScreen(Screen parent) {
        if (!isIrisLoaded()) return false;
        try {
            Class<?> cls = Class.forName("net.irisshaders.iris.gui.screen.ShaderPackScreen");
            Constructor<?> ctor = cls.getConstructor(Screen.class);
            Screen irisScreen = (Screen) ctor.newInstance(parent);
            Minecraft.getInstance().gui.setScreen(irisScreen);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
