package com.luminaopt.mixin;

import com.luminaopt.skin.LuminaSkinManagerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a native Minecraft button "Gestor y Editor de Skins..." right inside
 * Minecraft's default "Personalizar aspecto..." (SkinCustomizationScreen)!
 */
@Mixin(OptionsSubScreen.class)
public abstract class SkinCustomizationScreenMixin extends Screen {
    protected SkinCustomizationScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void lumina$addSkinStudioButton(CallbackInfo ci) {
        if ((Object) this instanceof SkinCustomizationScreen) {
            this.addRenderableWidget(Button.builder(
                    Component.literal("Skins y Editor..."),
                    btn -> Minecraft.getInstance().gui.setScreen(new LuminaSkinManagerScreen(this))
            ).bounds(this.width - 122, 6, 114, 20).build());
        }
    }
}
