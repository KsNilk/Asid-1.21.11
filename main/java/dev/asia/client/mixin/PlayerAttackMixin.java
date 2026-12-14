package dev.asia.client.mixin;

import dev.asia.client.confirmedhit.ConfirmedHit;
import dev.asia.client.reachdisplay.ReachDisplay;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerInteractionManager.class)
public class PlayerAttackMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void asia$trackAttackedPlayer(PlayerEntity player, Entity target, CallbackInfo ci) {
        ReachDisplay.recordAttack(player, target);
        ConfirmedHit.attack(player, target);
    }

    @Inject(method = "attackWithPiercingWeapon", at = @At("HEAD"))
    private void asia$recordPiercingReach(CallbackInfo ci) {
        ReachDisplay.recordPiercingAttack();
    }

    @Inject(method = "attackEntity", at = @At("RETURN"))
    private void asia$finishHitFeedback(PlayerEntity player, Entity target, CallbackInfo ci) {
        ConfirmedHit.finishAttack();
    }
}
