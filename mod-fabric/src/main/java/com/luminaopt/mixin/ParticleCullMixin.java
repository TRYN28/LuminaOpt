package com.luminaopt.mixin;

import com.luminaopt.client.LuminaConfig;
import com.luminaopt.client.LuminaOptClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
public final class ParticleCullMixin {
    private static int lumina$particleSkipCounter = 0;

    @Inject(method = "add(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
    private void lumina$cullExcessParticles(Particle particle, CallbackInfo ci) {
        LuminaConfig cfg = LuminaOptClient.getConfig();
        if (!cfg.particleCulling) return;

        // Always keep water splash, bubble, and shoreline foam particles!
        String cls = particle.getClass().getSimpleName();
        if (cls.contains("Splash") || cls.contains("Bubble") || cls.contains("Water") || cls.contains("Cloud")) return;

        if (cfg.preset == LuminaConfig.Preset.FAST && (++lumina$particleSkipCounter & 1) == 0) {
            ci.cancel();
        }
    }
}
