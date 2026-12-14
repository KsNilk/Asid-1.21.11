package dev.asia.client.mixin.ping;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.asia.client.hud.HopliteKillsHud;
import dev.asia.client.ping.PingDisplay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import java.util.List;

@Mixin(PlayerListHud.class)
public class PlayerListPingMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Unique
    private int asia$pingExtraWidth;

    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/hud/PlayerListHud;collectPlayerEntries()Ljava/util/List;"))
    private List<PlayerListEntry> asia$measurePingWidth(List<PlayerListEntry> entries) {
        asia$pingExtraWidth = PingDisplay.extraWidth(entries);
        if (HopliteKillsHud.activeEntries() != null) asia$pingExtraWidth += HopliteKillsHud.extraCountWidth(entries);
        return entries;
    }

    @ModifyConstant(method = "render", constant = @Constant(intValue = 13))
    private int asia$makeRoomForPing(int original) {
        return original + asia$pingExtraWidth;
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/hud/PlayerListHud;renderLatencyIcon(Lnet/minecraft/client/gui/DrawContext;IIILnet/minecraft/client/network/PlayerListEntry;)V"))
    private void asia$renderNumericPing(PlayerListHud hud, DrawContext context, int width, int x, int y,
                                       PlayerListEntry entry, Operation<Void> original) {
        if (HopliteKillsHud.activeEntries() != null) HopliteKillsHud.drawCount(context, width, x, y, entry);
        if (!PingDisplay.isEnabled()) {
            original.call(hud, context, width, x, y, entry);
            return;
        }
        PingDisplay.render(client, context, width, x, y, entry,
            () -> original.call(hud, context, width, x, y, entry));
    }
}
