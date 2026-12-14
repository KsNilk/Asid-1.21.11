package dev.asia.client.mixin.nickname;

import dev.asia.client.nickname.Nickname;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRemoveS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class NicknamePlayerListMixin {
    @Inject(method = "onPlayerList", at = @At("TAIL"))
    private void asia$onPlayerList(PlayerListS2CPacket packet, CallbackInfo ci) {
        if (packet.getActions().contains(PlayerListS2CPacket.Action.ADD_PLAYER)) {
            Nickname.markRegistrationDirty();
        }
    }

    @Inject(method = "onPlayerRemove", at = @At("TAIL"))
    private void asia$onPlayerRemove(PlayerRemoveS2CPacket packet, CallbackInfo ci) {
        Nickname.markRegistrationDirty();
    }
}
