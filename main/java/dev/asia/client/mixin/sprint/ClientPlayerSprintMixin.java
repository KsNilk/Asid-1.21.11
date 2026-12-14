package dev.asia.client.mixin.sprint;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.asia.client.sprint.Sprint;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerSprintMixin {
    @Unique private boolean asia$wasFlying;

    @Inject(method = "tickMovement", at = @At("HEAD"))
    private void asia$rememberFlight(CallbackInfo ci) {
        asia$wasFlying = ((ClientPlayerEntity) (Object) this).getAbilities().flying;
    }

    @Inject(method = "tickMovement", at = @At("TAIL"))
    private void asia$releaseSneakOnFlight(CallbackInfo ci) {
        if (!asia$wasFlying && ((ClientPlayerEntity) (Object) this).getAbilities().flying) Sprint.onFlightStarted();
    }

    @ModifyExpressionValue(method = "tickMovement", at = @At(value = "INVOKE", target = "Ljava/lang/Integer;intValue()I"))
    private int asia$sprintWindow(int vanilla) {
        return Sprint.doubleTapWindow(vanilla);
    }

    @ModifyExpressionValue(method = "tickMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerAbilities;getFlySpeed()F"))
    private float asia$verticalFlightSpeed(float vanilla) {
        return vanilla * Sprint.flightMultiplier(MinecraftClient.getInstance());
    }
}
