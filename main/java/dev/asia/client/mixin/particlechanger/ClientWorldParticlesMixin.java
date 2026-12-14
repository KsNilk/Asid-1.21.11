package dev.asia.client.mixin.particlechanger;

import dev.asia.client.particlechanger.ParticleChanger;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientWorld.class)
public abstract class ClientWorldParticlesMixin {
    @Inject(method = {"addBlockBreakParticles", "spawnBlockBreakingParticle"}, at = @At("HEAD"), cancellable = true)
    private void asia$hideBlockBreakParticles(CallbackInfo ci) {
        if (ParticleChanger.hidesBlockBreak() || ParticleChanger.hidesAll()) ci.cancel();
    }
}
