package com.luminaopt.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

/**
 * 100% Client-side water physics particles (works on all multiplayer servers & Realms):
 * 1. Dive/Splash burst when player jumps or falls into water (scaled by impact velocity).
 * 2. Continuous water wake & droplet particles while swimming or wading.
 */
public final class WaterEffectsHandler {
    private boolean wasInWater = false;
    private double lastVerticalVelocity = 0.0;
    private final Random random = new Random();

    public void onClientTick(Minecraft client, LuminaConfig config) {
        if (!config.waterSplashEffects) {
            wasInWater = false;
            return;
        }

        LocalPlayer player = client.player;
        ClientLevel level = client.level;
        if (player == null || level == null || client.isPaused()) {
            wasInWater = false;
            return;
        }

        boolean inWater = player.isInWater();
        Vec3 vel = player.getDeltaMovement();

        // 1. Impact Splash Burst ("chapuzon" when jumping/falling into water)
        if (inWater && !wasInWater) {
            double impactSpeed = Math.min(Math.abs(lastVerticalVelocity), 1.5);
            int splashCount = 14 + (int) (impactSpeed * 28.0);
            double px = player.getX();
            double py = player.getY() + 0.15;
            double pz = player.getZ();

            for (int i = 0; i < splashCount; i++) {
                double angle = random.nextDouble() * Math.PI * 2.0;
                double radius = 0.15 + random.nextDouble() * (0.45 + impactSpeed * 0.4);
                double vx = Math.cos(angle) * (0.08 + random.nextDouble() * 0.18 * (1.0 + impactSpeed));
                double vy = 0.14 + random.nextDouble() * (0.26 + impactSpeed * 0.32);
                double vz = Math.sin(angle) * (0.08 + random.nextDouble() * 0.18 * (1.0 + impactSpeed));

                level.addParticle(
                    ParticleTypes.SPLASH,
                    px + Math.cos(angle) * radius,
                    py,
                    pz + Math.sin(angle) * radius,
                    vx, vy, vz
                );

                if (i % 3 == 0) {
                    level.addParticle(
                        ParticleTypes.BUBBLE,
                        px + (random.nextDouble() - 0.5) * 0.8,
                        py - 0.1,
                        pz + (random.nextDouble() - 0.5) * 0.8,
                        vx * 0.4, 0.08, vz * 0.4
                    );
                }
            }
        }

        // 2. Swimming & Moving Water Wake Particles
        if (inWater) {
            double horizontalSpeed = Math.hypot(vel.x, vel.z);
            if (horizontalSpeed > 0.04) {
                int wakeCount = player.isSwimming() ? 5 : 2;
                double px = player.getX();
                double py = player.getY() + (player.isSwimming() ? 0.35 : 0.25);
                double pz = player.getZ();

                for (int i = 0; i < wakeCount; i++) {
                    double ox = (random.nextDouble() - 0.5) * 0.65;
                    double oz = (random.nextDouble() - 0.5) * 0.65;
                    level.addParticle(
                        ParticleTypes.SPLASH,
                        px + ox,
                        py,
                        pz + oz,
                        -vel.x * 0.35 + (random.nextDouble() - 0.5) * 0.06,
                        0.06 + random.nextDouble() * 0.08,
                        -vel.z * 0.35 + (random.nextDouble() - 0.5) * 0.06
                    );
                }

                if (player.isSwimming() && random.nextInt(2) == 0) {
                    level.addParticle(
                        ParticleTypes.BUBBLE,
                        px - vel.x * 1.5 + (random.nextDouble() - 0.5) * 0.4,
                        py - 0.15,
                        pz - vel.z * 1.5 + (random.nextDouble() - 0.5) * 0.4,
                        0.0, 0.05, 0.0
                    );
                }
            }
        }

        wasInWater = inWater;
        lastVerticalVelocity = vel.y;
    }
}
