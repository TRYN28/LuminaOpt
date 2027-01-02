package com.luminaopt.mixin;

import com.luminaopt.client.LuminaConfig;
import com.luminaopt.client.LuminaOptClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Real OptiFine-style Quick Info & Lagometer HUD overlay.
 * Dual-hooked for BOTH Minecraft 26.1-26.3 (2-arg) AND 26.4+ (1-arg) Hud.extractRenderState!
 */
@Mixin(Hud.class)
public final class QuickInfoHudMixin {
    @Unique
    private long lumina$lastFrameNs = System.nanoTime();
    @Unique
    private float lumina$frameMs = 0.0f;

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("TAIL"), require = 0)
    private void lumina$renderQuickInfo264(GuiGraphicsExtractor g, CallbackInfo ci) {
        lumina$drawQuickInfo(g);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"), require = 0)
    private void lumina$renderQuickInfo263(GuiGraphicsExtractor g, DeltaTracker delta, CallbackInfo ci) {
        lumina$drawQuickInfo(g);
    }

    @Unique
    private void lumina$drawQuickInfo(GuiGraphicsExtractor g) {
        LuminaConfig cfg = LuminaOptClient.getConfig();
        if (!cfg.quickInfoEnabled && !cfg.lagometer) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        long now = System.nanoTime();
        lumina$frameMs = lumina$frameMs * 0.85f + ((now - lumina$lastFrameNs) / 1_000_000.0f) * 0.15f;
        lumina$lastFrameNs = now;

        List<String> lines = new ArrayList<>();
        if (cfg.quickInfoEnabled) {
            if (cfg.qiFramerate) {
                lines.add("FPS: " + mc.getFps());
            }
            if (cfg.qiPosition) {
                BlockPos bp = mc.player.blockPosition();
                lines.add("XYZ: " + bp.getX() + " / " + bp.getY() + " / " + bp.getZ());
            }
            if (cfg.qiFacing) {
                lines.add("Dir: " + mc.player.getDirection().getName().toUpperCase());
            }
            if (cfg.qiBiome) {
                BlockPos bp = mc.player.blockPosition();
                String biome = mc.level.getBiome(bp).unwrapKey().map(k -> k.identifier().getPath()).orElse("desconocido");
                lines.add("Bioma: " + biome);
            }
            if (cfg.qiLight) {
                BlockPos bp = mc.player.blockPosition();
                int bl = mc.level.getMaxLocalRawBrightness(bp);
                lines.add("Luz: " + bl);
            }
            if (cfg.qiChunks) {
                lines.add("Render: " + cfg.lodChunkDistance + " chunks");
            }
            if (cfg.qiEntities) {
                int count = 0;
                for (var ignored : mc.level.entitiesForRendering()) count++;
                lines.add("Entidades: " + count);
            }
            if (cfg.qiMemory || cfg.qiNativeMemory) {
                Runtime rt = Runtime.getRuntime();
                long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
                long maxMb = rt.maxMemory() / (1024 * 1024);
                lines.add("RAM: " + usedMb + " / " + maxMb + " MB");
            }
            if (cfg.qiTargetBlock && mc.hitResult instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK) {
                String blk = mc.level.getBlockState(bhr.getBlockPos()).getBlock().getName().getString();
                lines.add("Bloque: " + blk);
            }
            if (cfg.qiTargetEntity && mc.hitResult instanceof EntityHitResult ehr) {
                lines.add("Entidad: " + ehr.getEntity().getName().getString());
            }
        }
        if (cfg.lagometer) {
            lines.add(String.format("Frame: %.1f ms", lumina$frameMs));
        }

        int y = 4;
        for (String line : lines) {
            int w = mc.font.width(line);
            if (cfg.qiBackground) {
                g.fill(3, y - 1, 7 + w, y + 9, 0x90000000);
            }
            g.text(mc.font, line, 5, y, 0xFFE8F4FF, true);
            y += 10;
        }
    }
}
