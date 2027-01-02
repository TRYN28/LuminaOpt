package com.luminaopt.mixin;

import com.luminaopt.core.LuminaDynamicLights;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks Sodium 0.9.4's LevelSlice.getBrightness(LightLayer, BlockPos) so LuminaOpt's
 * Dynamic Lights (Fast & Fancy, main hand & left/off-hand) work 100% natively WITH Sodium + Iris!
 * Marked @Pseudo with require=0 so it safely skips when Sodium is not installed (e.g. Forge).
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
public final class SodiumLightDynamicMixin {
    @Inject(method = "getBrightness", at = @At("RETURN"), cancellable = true, require = 0)
    private void lumina$injectSodiumDynamicLight(LightLayer layer, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (layer == LightLayer.BLOCK && LuminaDynamicLights.isActive()) {
            int dyn = LuminaDynamicLights.getDynamicBlockLight(pos);
            int orig = cir.getReturnValue();
            if (dyn > orig) {
                cir.setReturnValue(Math.min(15, dyn));
            }
        }
    }
}
