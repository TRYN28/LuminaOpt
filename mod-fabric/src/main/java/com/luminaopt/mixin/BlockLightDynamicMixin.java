package com.luminaopt.mixin;

import com.luminaopt.client.LuminaConfig;
import com.luminaopt.client.LuminaOptClient;
import com.luminaopt.core.LuminaDynamicLights;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.lighting.BlockLightEngine;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Real Dynamic Lights + Shader Pseudo-RT Ambient Lighting (Works identically on OpenGL AND Vulkan!).
 */
@Mixin(LightEngine.class)
public final class BlockLightDynamicMixin {
    @Inject(method = "getLightValue", at = @At("RETURN"), cancellable = true)
    private void lumina$applyDynamicAndShaderLight(BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (!((Object) this instanceof BlockLightEngine)) return;

        int original = cir.getReturnValue();
        int boosted = original;

        // 1. Handheld Dynamic Lights (Torch / Lantern / Glowstone in main hand OR off-hand!)
        if (LuminaDynamicLights.isActive()) {
            int dyn = LuminaDynamicLights.getDynamicBlockLight(pos);
            if (dyn > boosted) boosted = dyn;
        }

        // 2. LuminaShader Pseudo-RT ambient bounce (lifts pitch-black shadows slightly when active)
        LuminaConfig cfg = LuminaOptClient.getConfig();
        if (cfg.shadersEnabled && cfg.fakeGlobalIllumination && boosted < 3) {
            boosted = Math.max(boosted, 2);
        }

        if (boosted != original) {
            cir.setReturnValue(Math.min(15, boosted));
        }
    }
}
