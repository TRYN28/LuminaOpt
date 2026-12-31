package com.luminaopt.mixin;

import com.luminaopt.client.LuminaVideoSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Replaces Minecraft's VideoSettingsScreen with LuminaOpt's OptiFine-style Opciones de gráficos
 * (while allowing the "Vanilla..." button inside it to open the original VideoSettingsScreen).
 */
@Mixin(Minecraft.class)
public final class MinecraftScreenRedirectMixin {
    @ModifyVariable(method = "setScreenAndShow", at = @At("HEAD"), argsOnly = true)
    private Screen lumina$redirectVideoSettings(Screen screen) {
        if (screen instanceof VideoSettingsScreen) {
            if (LuminaVideoSettingsScreen.bypassRedirectOnce) {
                LuminaVideoSettingsScreen.bypassRedirectOnce = false;
                return screen;
            }
            Minecraft mc = (Minecraft) (Object) this;
            return new LuminaVideoSettingsScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(null, mc.options), mc.options);
        }
        return screen;
    }
}
