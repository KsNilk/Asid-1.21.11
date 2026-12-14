package dev.asia.client.mixin.confirmedhit;

import dev.asia.client.confirmedhit.ConfirmedHit;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerEntity.class)
public abstract class LocalHitParticlesMixin {
    @Inject(method = {"addCritParticles", "addEnchantedHitParticles"}, at = @At("HEAD"), cancellable = true)
    private void asia$skipReplacedParticles(Entity target, CallbackInfo ci) {
        if (ConfirmedHit.replacesLocalParticles(target)) ci.cancel();
    }
}
