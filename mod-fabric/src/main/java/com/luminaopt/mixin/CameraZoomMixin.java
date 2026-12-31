package com.luminaopt.mixin;

import com.luminaopt.core.LuminaZoomController;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public final class CameraZoomMixin {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void lumina$applySmoothZoom(float partialTick, CallbackInfoReturnable<Float> cir) {
        float mult = LuminaZoomController.getSmoothedFovMultiplier();
        if (mult < 0.999f) {
            cir.setReturnValue(cir.getReturnValue() * mult);
        }
    }
}
