package com.luminaopt.mixin;

import com.luminaopt.client.LuminaOptClient;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents multiplayer servers from clamping the client's effective render distance below
 * the player's chosen render distance so retained chunks stay visibly rendered!
 */
@Mixin(Options.class)
public abstract class OptionsRenderDistanceMixin {
    @Shadow
    public abstract OptionInstance<Integer> renderDistance();

    @Inject(method = "getEffectiveRenderDistance", at = @At("HEAD"), cancellable = true)
    private void lumina$useClientRenderDistance(CallbackInfoReturnable<Integer> cir) {
        int clientDist = Math.max(this.renderDistance().get(), Math.min(32, LuminaOptClient.getConfig().lodChunkDistance));
        cir.setReturnValue(clientDist);
    }
}
