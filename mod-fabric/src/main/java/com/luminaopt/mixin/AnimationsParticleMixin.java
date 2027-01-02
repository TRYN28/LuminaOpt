package com.luminaopt.mixin;

import com.luminaopt.client.LuminaConfig;
import com.luminaopt.client.LuminaOptClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Real per-category particle animation toggles from "Configuraciones de animaciones.".
 * Disabling any particle animation immediately stops that exact particle family in-game!
 */
@Mixin(ParticleEngine.class)
public final class AnimationsParticleMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void lumina$filterParticleAnimations(ParticleOptions options, double x, double y, double z,
                                                 double xd, double yd, double zd,
                                                 CallbackInfoReturnable<Particle> cir) {
        if (options == null) return;
        LuminaConfig cfg = LuminaOptClient.getConfig();
        Identifier id = BuiltInRegistries.PARTICLE_TYPE.getKey(options.getType());
        if (id == null) return;
        String path = id.getPath();

        if (!cfg.animRainSplash && path.equals("rain")) {
            cir.setReturnValue(null); return;
        }
        if (!cfg.animWaterParticles && (path.contains("bubble") || path.equals("splash") || path.equals("fishing")
                || path.equals("underwater") || path.equals("dolphin") || path.contains("squid_ink") || path.equals("current_down"))) {
            cir.setReturnValue(null); return;
        }
        if (!cfg.animPortalParticles && path.contains("portal")) {
            cir.setReturnValue(null); return;
        }
        if (!cfg.animPotionParticles && (path.contains("effect") || path.equals("witch"))) {
            cir.setReturnValue(null); return;
        }
        if (!cfg.animDripping && (path.startsWith("dripping_") || path.startsWith("falling_") || path.startsWith("landing_"))) {
            cir.setReturnValue(null); return;
        }
        if (!cfg.animFlame && (path.contains("flame") || path.equals("lava"))) {
            cir.setReturnValue(null); return;
        }
        if (!cfg.animSmoke && (path.contains("smoke") || path.contains("campfire") || path.equals("mycelium"))) {
            cir.setReturnValue(null); return;
        }
        if (!cfg.animExplosion && (path.contains("explosion") || path.equals("poof") || path.equals("gust") || path.equals("sonic_boom"))) {
            cir.setReturnValue(null); return;
        }
        if (!cfg.animRedstone && path.contains("dust")) {
            cir.setReturnValue(null); return;
        }
        if (!cfg.animVoidParticles && (path.equals("ash") || path.equals("white_ash") || path.contains("spore")
                || path.equals("end_rod") || path.equals("dragon_breath"))) {
            cir.setReturnValue(null); return;
        }
        if (!cfg.animFirework && (path.equals("firework") || path.equals("flash"))) {
            cir.setReturnValue(null);
        }
    }
}
