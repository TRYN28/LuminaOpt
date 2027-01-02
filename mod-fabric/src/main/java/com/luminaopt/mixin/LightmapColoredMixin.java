package com.luminaopt.mixin;

import com.luminaopt.client.LuminaConfig;
import com.luminaopt.client.LuminaOptClient;
import com.luminaopt.core.LuminaColoredLights;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks Minecraft 26.x's native Lightmap.render(LightmapRenderState) so:
 * 1. Colored Block Lights (Blue Soul/Sea, Red Redstone/Magma, Purple Amethyst/Portal,
 *    Green Verdant Froglight/Sea Pickle, Gold Torch, White Beacon) work 100% in VANILLA
 *    (without shaders!), OpenGL, Vulkan, Sodium, AND external shaders (BSL, Sildur's, LuminaShader)!
 * 2. Extra Brightness (+150%) also works natively in Vanilla and with shaders!
 */
@Mixin(Lightmap.class)
public final class LightmapColoredMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void lumina$applyColoredBlockLightTint(LightmapRenderState state, CallbackInfo ci) {
        if (state == null) return;
        LuminaConfig cfg = LuminaOptClient.getConfig();

        if (cfg.coloredLights && LuminaColoredLights.hasActiveColoredLight()) {
            state.blockLightTint = LuminaColoredLights.getSmoothBlockLightTint();
            state.needsUpdate = true;
        }

        if (cfg.brightnessPct > 100) {
            float extra = (cfg.brightnessPct - 100) / 100.0f;
            state.brightness = Math.max(state.brightness, 1.0f + extra);
            state.needsUpdate = true;
        }
    }
}
