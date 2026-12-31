package com.luminaopt.mixin;

import com.luminaopt.client.LuminaOptClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Server-Bypass Chunk Retention (Bobby-style):
 * Keeps server-sent chunks loaded on the client up to the player's configured render distance
 * even when a multiplayer server tries to force-unload chunks beyond a low server limit!
 */
@Mixin(ClientChunkCache.class)
public final class ClientChunkRetainMixin {
    @Inject(method = "drop", at = @At("HEAD"), cancellable = true)
    private void lumina$retainChunksWithinClientRadius(ChunkPos pos, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options == null) return;

        int clientDist = Math.max(mc.options.renderDistance().get(), Math.min(32, LuminaOptClient.getConfig().lodChunkDistance));
        int playerChunkX = player.chunkPosition().x();
        int playerChunkZ = player.chunkPosition().z();
        int dx = Math.abs(pos.x() - playerChunkX);
        int dz = Math.abs(pos.z() - playerChunkZ);

        // Keep chunk loaded in client memory while inside player's own render distance!
        if (Math.max(dx, dz) <= clientDist) {
            ci.cancel();
        }
    }
}
