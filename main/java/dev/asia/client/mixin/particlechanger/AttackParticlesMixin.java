package dev.asia.client.mixin.particlechanger;

import dev.asia.client.particlechanger.ParticleChanger;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerInteractionManager.class)
public abstract class AttackParticlesMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void asia$recordAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        ParticleChanger.attack(player, target);
    }

    @Inject(method = "attackWithPiercingWeapon", at = @At("HEAD"))
    private void asia$recordPiercingAttack(CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.crosshairTarget instanceof EntityHitResult hit) ParticleChanger.attack(client.player, hit.getEntity());
    }
}
