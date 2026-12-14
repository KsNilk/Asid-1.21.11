package dev.asia.client.mixin.sprint;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.asia.client.sprint.Sprint;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerEntity.class)
public abstract class PlayerFlightSpeedMixin {
    @ModifyExpressionValue(method = "getOffGroundSpeed", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerAbilities;getFlySpeed()F"))
    private float asia$horizontalFlightSpeed(float vanilla) {
        MinecraftClient client = MinecraftClient.getInstance();
        return (Object) this == client.player ? vanilla * Sprint.flightMultiplier(client) : vanilla;
    }
}
