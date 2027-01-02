package com.luminaopt.mixin;

import com.luminaopt.client.LuminaConfig;
import com.luminaopt.client.LuminaOptClient;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Real Sky, Sun/Moon, and Stars toggles from "Configurar detalles.".
 * Works identically on Minecraft 26.1-26.4.1 (OpenGL & Vulkan).
 */
@Mixin(SkyRenderer.class)
public final class SkyDetailsMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void lumina$applySkyDetails(ClientLevel level, float partialTick, Camera camera, SkyRenderState state, CallbackInfo ci) {
        LuminaConfig cfg = LuminaOptClient.getConfig();
        if (!cfg.skyEnabled) {
            state.skybox = DimensionType.Skybox.NONE;
            state.starBrightness = 0.0f;
            return;
        }
        if (!cfg.starsEnabled) {
            state.starBrightness = 0.0f;
        }
        if (!cfg.sunMoonEnabled) {
            state.sunAngle = (float) Math.PI;
            state.moonAngle = (float) Math.PI;
            state.moonPhase = null;
        }
    }
}
