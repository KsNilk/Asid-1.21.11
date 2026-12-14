package dev.asia.client.mixin.particlechanger;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.asia.client.particlechanger.ParticleChanger;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityParticlesMixin {
    @WrapOperation(method = "tickStatusEffects", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;addParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"))
    private void asia$hideOwnPotionParticles(World world, ParticleEffect effect, double x, double y, double z,
                                             double vx, double vy, double vz, Operation<Void> original) {
        if (!ParticleChanger.hidesFirstPersonEffects((LivingEntity) (Object) this)) {
            original.call(world, effect, x, y, z, vx, vy, vz);
        }
    }

    @Inject(method = "onDamaged", at = @At("TAIL"))
    private void asia$spawnBlood(DamageSource source, CallbackInfo ci) {
        ParticleChanger.damaged((LivingEntity) (Object) this);
    }
}
