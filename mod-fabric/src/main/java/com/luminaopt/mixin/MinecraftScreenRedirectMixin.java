package com.luminaopt.mixin;

import com.luminaopt.client.LuminaVideoSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Hooks Gui.setScreen(Screen) in Minecraft 26.3 & 26.4.1+ so clicking "Opciones de graficos"
 * immediately opens LuminaOpt's full OptiFine-style Video Settings screen!
 */
@Mixin(value = Gui.class, priority = 2000)
public final class MinecraftScreenRedirectMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen lumina$redirectVideoSettings(Screen screen) {
        if (screen != null) {
            String fullName = screen.getClass().getName();
            boolean isVideoScreen = (screen instanceof VideoSettingsScreen)
                    || fullName.equals("net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen")
                    || fullName.contains("SodiumOptions");
            if (isVideoScreen) {
                if (LuminaVideoSettingsScreen.bypassRedirectOnce) {
                    LuminaVideoSettingsScreen.bypassRedirectOnce = false;
                    return screen;
                }
                Minecraft mc = Minecraft.getInstance();
                return new LuminaVideoSettingsScreen(mc.gui.screen(), mc.options);
            }
        }
        return screen;
    }
}
