package dev.asia.client.mixin.hitcolor;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.asia.client.hitcolor.HitColorController;
import dev.asia.client.hitcolor.HitColorRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EnderDragonEntityRenderer;
import net.minecraft.client.render.entity.state.EnderDragonEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderDragonEntityRenderer.class)
public abstract class DragonHitColorMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/boss/dragon/EnderDragonEntity;Lnet/minecraft/client/render/entity/state/EnderDragonEntityRenderState;F)V", at = @At("HEAD"))
    private void asid$captureDragonDamage(EnderDragonEntity entity, EnderDragonEntityRenderState state,
                                          float tickDelta, CallbackInfo ci) {
        ((HitColorRenderState) state).asid$extractDamage(entity);
    }

    @ModifyExpressionValue(
        method = "render(Lnet/minecraft/client/render/entity/state/EnderDragonEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/OverlayTexture;getUv(FZ)I")
    )
    private int asid$tintDragon(int original, EnderDragonEntityRenderState state, MatrixStack matrices,
                                 OrderedRenderCommandQueue queue, CameraRenderState camera) {
        return HitColorController.overlay(original, state.hurt, (HitColorRenderState) state);
    }
}
