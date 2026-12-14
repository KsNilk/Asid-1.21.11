package dev.asia.client.mixin.nametags;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.asia.client.nametags.Nametags;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityNametagMixin {
    @ModifyExpressionValue(method = "hasLabel(Lnet/minecraft/entity/LivingEntity;D)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;getCameraEntity()Lnet/minecraft/entity/Entity;"))
    private Entity asid$allowOwnNametag(Entity camera, LivingEntity entity, double distance) {
        return Nametags.cameraForNametag(camera, entity);
    }
}
