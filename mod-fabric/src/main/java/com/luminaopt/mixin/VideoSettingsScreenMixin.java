package com.luminaopt.mixin;

import com.luminaopt.client.LuminaOptClient;
import com.luminaopt.client.LuminaSettingsScreen;
import com.luminaopt.client.LuminaShadersScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OptionsSubScreen.class)
public abstract class VideoSettingsScreenMixin extends Screen {
    protected VideoSettingsScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void lumina$addNativeOptiFineButtons(CallbackInfo ci) {
        if ((Object) this instanceof VideoSettingsScreen) {
            Minecraft mc = Minecraft.getInstance();
            // Native Minecraft Buttons right at the top-right of Video Settings (OptiFine-style!)
            this.addRenderableWidget(Button.builder(
                    Component.literal("Shaders..."),
                    btn -> mc.setScreenAndShow(new LuminaShadersScreen(this, LuminaOptClient.getConfig()))
            ).bounds(this.width - 178, 6, 82, 20).build());

            this.addRenderableWidget(Button.builder(
                    Component.literal("LuminaOpt..."),
                    btn -> mc.setScreenAndShow(new LuminaSettingsScreen(this, LuminaOptClient.getConfig()))
            ).bounds(this.width - 92, 6, 86, 20).build());
        }
    }
}
