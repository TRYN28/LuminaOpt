package com.luminaopt.mixin;

import com.luminaopt.client.LuminaOptClient;
import com.luminaopt.cull.LuminaOcclusionEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public final class EntityOcclusionMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void lumina$cullOccludedEntity(
            E entity, Frustum frustum, double camX, double camY, double camZ, float partialTick,
            CallbackInfoReturnable<Boolean> cir) {
        if (!LuminaOptClient.getConfig().occlusionCulling) return;
        if (entity instanceof Player || entity.isCurrentlyGlowing()) return;

        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        double targetY = entity.getY() + entity.getBbHeight() * 0.5;
        if (LuminaOcclusionEngine.isOccluded(level, camX, camY, camZ, entity.getX(), targetY, entity.getZ(), 48)) {
            LuminaOcclusionEngine.recordCulledEntity();
            cir.setReturnValue(false);
        }
    }
}
