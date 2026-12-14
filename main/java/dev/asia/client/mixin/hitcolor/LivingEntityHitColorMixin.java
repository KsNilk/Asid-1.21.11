package dev.asia.client.mixin.hitcolor;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.asia.client.hitcolor.HitColorController;
import dev.asia.client.hitcolor.HitColorRenderState;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityHitColorMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V", at = @At("HEAD"))
    private void asid$captureDamage(LivingEntity entity, LivingEntityRenderState state, float tickDelta, CallbackInfo ci) {
        ((HitColorRenderState) state).asid$extractDamage(entity);
    }

    @ModifyReturnValue(method = "getOverlay", at = @At("RETURN"))
    private static int asid$tintOverlay(int original, LivingEntityRenderState state, float whiteOverlayProgress) {
        return HitColorController.overlay(original, state.hurt, (HitColorRenderState) state);
    }
}
