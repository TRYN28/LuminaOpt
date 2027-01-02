package com.luminaopt.mixin;

import com.luminaopt.client.LuminaConfig;
import com.luminaopt.client.LuminaOptClient;
import com.luminaopt.core.LuminaColoredLights;
import com.luminaopt.core.LuminaDynamicLights;
import com.luminaopt.core.LuminaZoomController;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public final class MinecraftTickMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void lumina$onClientTick(CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        LuminaConfig cfg = LuminaOptClient.getConfig();

        LuminaOptClient.getWaterEffects().onClientTick(mc, cfg);
        LuminaDynamicLights.tick(mc, cfg);
        LuminaColoredLights.tick(mc, cfg);
        LuminaZoomController.tick(mc, cfg);

        if (cfg.dynamicFps && !mc.isWindowActive()) {
            try {
                Thread.sleep(35L);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
