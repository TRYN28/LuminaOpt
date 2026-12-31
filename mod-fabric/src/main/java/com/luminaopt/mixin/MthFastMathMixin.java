package com.luminaopt.mixin;

import com.luminaopt.client.LuminaOptClient;
import com.luminaopt.core.LuminaFastMath;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mth.class)
public final class MthFastMathMixin {
    @Inject(method = "sin(D)F", at = @At("HEAD"), cancellable = true)
    private static void lumina$fastSin(double value, CallbackInfoReturnable<Float> cir) {
        if (LuminaOptClient.getConfig().fastMath) {
            cir.setReturnValue(LuminaFastMath.sin(value));
        }
    }

    @Inject(method = "cos(D)F", at = @At("HEAD"), cancellable = true)
    private static void lumina$fastCos(double value, CallbackInfoReturnable<Float> cir) {
        if (LuminaOptClient.getConfig().fastMath) {
            cir.setReturnValue(LuminaFastMath.cos(value));
        }
    }
}
