package com.luminaopt.mixin;

import com.luminaopt.client.LuminaConfig;
import com.luminaopt.client.LuminaOptClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Real Weather (Rain / Snow) toggle from "Otras configuraciones" -> "Clima: SÍ/NO".
 */
@Mixin(WeatherEffectRenderer.class)
public final class WeatherDetailsMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void lumina$toggleWeather(ClientLevel level, float partialTick, Vec3 camPos, WeatherRenderState state, CallbackInfo ci) {
        if (!LuminaOptClient.getConfig().weatherEnabled) {
            ci.cancel();
        }
    }
}
