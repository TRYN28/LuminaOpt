package com.luminaopt.mixin;

import com.luminaopt.client.LuminaConfig;
import com.luminaopt.client.LuminaOptClient;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Real texture animation freeze when "Anim. de texturas" or "Anim. del terreno"
 * (or all block animations) are disabled in "Configuraciones de animaciones.".
 */
@Mixin(TextureAtlas.class)
public final class TextureAnimMixin {
    @Inject(method = "cycleAnimationFrames", at = @At("HEAD"), cancellable = true)
    private void lumina$controlTextureAnimations(CallbackInfo ci) {
        LuminaConfig cfg = LuminaOptClient.getConfig();
        if (!cfg.animTextures || !cfg.animTerrain
                || (!cfg.animWater && !cfg.animLava && !cfg.animFire && !cfg.animPortal)) {
            ci.cancel();
        }
    }
}
