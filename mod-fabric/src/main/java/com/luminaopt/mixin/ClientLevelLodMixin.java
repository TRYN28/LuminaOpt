package com.luminaopt.mixin;

import com.luminaopt.lod.LuminaLodManager;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public final class ClientLevelLodMixin {
    @Inject(method = "onChunkLoaded", at = @At("TAIL"))
    private void lumina$captureChunkLod(ChunkPos pos, CallbackInfo ci) {
        LuminaLodManager.onChunkLoaded((ClientLevel) (Object) this, pos);
    }
}
