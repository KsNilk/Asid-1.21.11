package dev.asia.client.mixin.hitcolor;

import dev.asia.client.hitcolor.DamageVariantTracker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.s2c.play.EntityAnimationS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class CriticalHitColorMixin {
    @Inject(method = "onEntityAnimation", at = @At("TAIL"))
    private void asid$recordCritical(EntityAnimationS2CPacket packet, CallbackInfo ci) {
        if (packet.getAnimationId() != EntityAnimationS2CPacket.CRIT) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) return;
        Entity entity = client.world.getEntityById(packet.getEntityId());
        if (entity instanceof LivingEntity living) DamageVariantTracker.recordCritical(living);
    }
}
