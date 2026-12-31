package com.luminaopt.mixin;

import com.luminaopt.client.LuminaOptClient;
import com.luminaopt.cull.LuminaOcclusionEngine;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public final class GameRendererShaderMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void lumina$beginLevelFrame(CallbackInfo ci) {
        LuminaOcclusionEngine.resetFrameCounters();
    }

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void lumina$applyLuminaShaders(CallbackInfo ci) {
        LuminaOptClient.getShaderEngine().applyFramePass(LuminaOptClient.getConfig());
    }
}
