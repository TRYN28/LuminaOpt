package com.luminaopt.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

/**
 * 100% Client-side Water Effects (Works identically on OpenGL AND Vulkan, Singleplayer, Servers & Realms!):
 * 1. Dive/Splash burst ("chapuzón") when jumping/falling into water.
 * 2. Swimming & wading wake/droplet particles.
 * 3. Shoreline Foam ("espumita en las orillas") where water meets sand, dirt, grass, gravel, or stone!
 */
public final class WaterEffectsHandler {
    private boolean wasInWater = false;
    private double lastVerticalVelocity = 0.0;
    private int foamTick = 0;
    private final Random random = new Random();
    private final BlockPos.MutableBlockPos scanPos = new BlockPos.MutableBlockPos();
    private final BlockPos.MutableBlockPos adjPos = new BlockPos.MutableBlockPos();

    public void onClientTick(Minecraft client, LuminaConfig config) {
        LocalPlayer player = client.player;
        ClientLevel level = client.level;
        if (player == null || level == null || client.isPaused()) {
            wasInWater = false;
            return;
        }

        // 1 & 2. Dive Splash & Swim Wake Particles
        if (config.waterSplashEffects && config.animWaterParticles) {
            boolean inWater = player.isInWater();
            Vec3 vel = player.getDeltaMovement();

            if (inWater && !wasInWater) {
                double impactSpeed = Math.min(Math.abs(lastVerticalVelocity), 1.5);
                int splashCount = 16 + (int) (impactSpeed * 30.0);
                double px = player.getX();
                double py = player.getY() + 0.15;
                double pz = player.getZ();

                for (int i = 0; i < splashCount; i++) {
                    double angle = random.nextDouble() * Math.PI * 2.0;
                    double radius = 0.15 + random.nextDouble() * (0.45 + impactSpeed * 0.4);
                    double vx = Math.cos(angle) * (0.08 + random.nextDouble() * 0.18 * (1.0 + impactSpeed));
                    double vy = 0.14 + random.nextDouble() * (0.28 + impactSpeed * 0.34);
                    double vz = Math.sin(angle) * (0.08 + random.nextDouble() * 0.18 * (1.0 + impactSpeed));

                    level.addParticle(ParticleTypes.SPLASH, px + Math.cos(angle) * radius, py, pz + Math.sin(angle) * radius, vx, vy, vz);
                    if (i % 3 == 0) {
                        level.addParticle(ParticleTypes.BUBBLE, px + (random.nextDouble() - 0.5) * 0.8, py - 0.1, pz + (random.nextDouble() - 0.5) * 0.8, vx * 0.4, 0.08, vz * 0.4);
                    }
                }
            }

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
                        level.addParticle(ParticleTypes.SPLASH, px + ox, py, pz + oz,
                                -vel.x * 0.35 + (random.nextDouble() - 0.5) * 0.06,
                                0.06 + random.nextDouble() * 0.08,
                                -vel.z * 0.35 + (random.nextDouble() - 0.5) * 0.06);
                    }
                }
            }

            wasInWater = inWater;
            lastVerticalVelocity = vel.y;
        }

        // 3. Shoreline Foam ("Espumita" on beaches / sand / dirt / shorelines — works on OpenGL AND Vulkan!)
        if (config.shadersEnabled && config.shorelineFoam && (++foamTick & 1) == 0) {
            int baseX = (int) Math.floor(player.getX());
            int baseY = (int) Math.floor(player.getY());
            int baseZ = (int) Math.floor(player.getZ());

            // Sample 18 random positions near the player for water-to-shore contact edges
            for (int s = 0; s < 18; s++) {
                int x = baseX + random.nextInt(33) - 16;
                int y = baseY + random.nextInt(9) - 4;
                int z = baseZ + random.nextInt(33) - 16;
                scanPos.set(x, y, z);
                BlockState state = level.getBlockState(scanPos);
                if (!state.is(Blocks.WATER)) continue;

                // Must be surface water (air above)
                adjPos.set(x, y + 1, z);
                if (!level.getBlockState(adjPos).isAir()) continue;

                // Check if adjacent to sand, red sand, dirt, grass, gravel, clay, or stone shore
                int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                for (int[] d : dirs) {
                    adjPos.set(x + d[0], y, z + d[1]);
                    BlockState neighbor = level.getBlockState(adjPos);
                    if (neighbor.isSolidRender()) {
                        double fx = x + 0.5 + d[0] * 0.42 + (random.nextDouble() - 0.5) * 0.35;
                        double fy = y + 0.90;
                        double fz = z + 0.5 + d[1] * 0.42 + (random.nextDouble() - 0.5) * 0.35;
                        // Gentle lapping foam micro-spray right at the shoreline edge
                        level.addParticle(ParticleTypes.CLOUD, fx, fy, fz, -d[0] * 0.012, 0.004, -d[1] * 0.012);
                        if (config.waterWaves && random.nextInt(3) == 0) {
                            level.addParticle(ParticleTypes.SPLASH, fx, fy + 0.02, fz, -d[0] * 0.02, 0.03, -d[1] * 0.02);
                        }
                        break;
                    }
                }
            }
        }
    }
}
