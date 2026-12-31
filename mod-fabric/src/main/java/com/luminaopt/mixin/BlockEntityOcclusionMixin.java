package com.luminaopt.mixin;

import com.luminaopt.client.LuminaOptClient;
import com.luminaopt.cull.LuminaOcclusionEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityRenderDispatcher.class)
public final class BlockEntityOcclusionMixin {
    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity, S extends BlockEntityRenderState> void lumina$cullOccludedBlockEntity(
            E blockEntity, float partialTick, ModelFeatureRenderer.CrumblingOverlay overlay, boolean force,
            CallbackInfoReturnable<S> cir) {
        if (!LuminaOptClient.getConfig().occlusionCulling || force) return;

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;

        Vec3 cam = mc.player.getEyePosition();
        BlockPos bp = blockEntity.getBlockPos();
        if (LuminaOcclusionEngine.isOccluded(
                level, cam.x, cam.y, cam.z,
                bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5, 40)) {
            LuminaOcclusionEngine.recordCulledBlockEntity();
            cir.setReturnValue(null);
        }
    }
}
