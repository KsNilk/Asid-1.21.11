package dev.asia.client.mixin.render;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.asia.client.nightvision.NightVision;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.LivingEntity;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(LightmapTextureManager.class)
public abstract class NightVisionLightmapMixin {
    @Unique
    private static final Vector3fc ASIA_WHITE_AMBIENT = new Vector3f(1.0F, 1.0F, 1.0F);

    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", ordinal = 0,
        target = "Ljava/lang/Double;floatValue()F"), slice = @Slice(from = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/option/GameOptions;getGamma()Lnet/minecraft/client/option/SimpleOption;")))
    private float asia$overrideGamma(float gamma) {
        return NightVision.isGammaEnabled() ? 1.0F : gamma;
    }

    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/dimension/DimensionType;ambientLight()F"))
    private float asia$raiseGammaAmbientLight(float ambientLight) {
        return NightVision.isGammaEnabled() ? 1.0F : ambientLight;
    }

    @ModifyArg(method = "update", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putVec3(Lorg/joml/Vector3fc;)Lcom/mojang/blaze3d/buffers/Std140Builder;"))
    private Vector3fc asia$setGammaAmbientColor(Vector3fc ambientColor) {
        return NightVision.isGammaEnabled() ? ASIA_WHITE_AMBIENT : ambientColor;
    }

    @WrapOperation(method = "update", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/client/network/ClientPlayerEntity;hasStatusEffect(Lnet/minecraft/registry/entry/RegistryEntry;)Z"))
    private boolean asia$enableNightVision(ClientPlayerEntity player, RegistryEntry<StatusEffect> effect, Operation<Boolean> original) {
        return original.call(player, effect) || NightVision.isVanillaEnabled();
    }

    @WrapOperation(method = "update", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/render/GameRenderer;getNightVisionStrength(Lnet/minecraft/entity/LivingEntity;F)F"))
    private float asia$nightVisionScale(LivingEntity player, float partialTick, Operation<Float> original) {
        if (NightVision.isVanillaEnabled() && !player.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
            return 1.0F;
        }
        return original.call(player, partialTick);
    }
}
