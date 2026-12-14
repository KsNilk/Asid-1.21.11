package dev.asia.client.mixin.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.asia.client.nightvision.NightVision;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FogRenderer.class)
public abstract class NightVisionFogMixin {
    @WrapOperation(method = "getFogColor", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/entity/LivingEntity;hasStatusEffect(Lnet/minecraft/registry/entry/RegistryEntry;)Z"))
    private boolean asia$enableNightVision(LivingEntity entity, RegistryEntry<StatusEffect> effect, Operation<Boolean> original) {
        return original.call(entity, effect) || (entity instanceof ClientPlayerEntity && NightVision.isVanillaEnabled());
    }

    @WrapOperation(method = "getFogColor", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/GameRenderer;getNightVisionStrength(Lnet/minecraft/entity/LivingEntity;F)F"))
    private float asia$nightVisionScale(LivingEntity entity, float partialTick, Operation<Float> original) {
        if (entity instanceof ClientPlayerEntity && NightVision.isVanillaEnabled() && !entity.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
            return 1.0F;
        }
        return original.call(entity, partialTick);
    }
}
