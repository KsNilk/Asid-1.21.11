package dev.asia.client.mixin.confirmedhit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.asia.client.confirmedhit.ConfirmedHit;
import net.minecraft.entity.LimbAnimator;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.sound.SoundEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
public abstract class HitFeedbackMixin {
    @WrapOperation(method = "onDamaged", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/LimbAnimator;setSpeed(F)V"))
    private void asia$skipPredictedLimbAnimation(LimbAnimator animator, float speed, Operation<Void> original) {
        if (!ConfirmedHit.replacesDamageFeedback((LivingEntity) (Object) this)) original.call(animator, speed);
    }

    @ModifyExpressionValue(method = "onDamaged", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
        target = "Lnet/minecraft/entity/LivingEntity;maxHurtTime:I"))
    private int asia$keepPredictedHurtTime(int hurtTime) {
        LivingEntity target = (LivingEntity) (Object) this;
        return ConfirmedHit.replacesDamageFeedback(target) ? target.hurtTime : hurtTime;
    }

    @WrapOperation(method = "onDamaged", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/LivingEntity;getHurtSound(Lnet/minecraft/entity/damage/DamageSource;)Lnet/minecraft/sound/SoundEvent;"))
    private SoundEvent asia$skipPredictedHurtSound(LivingEntity target, DamageSource source, Operation<SoundEvent> original) {
        return ConfirmedHit.replacesDamageFeedback(target, source) ? null : original.call(target, source);
    }
}
