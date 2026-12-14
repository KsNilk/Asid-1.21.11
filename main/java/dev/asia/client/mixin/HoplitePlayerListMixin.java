package dev.asia.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.asia.client.hud.HopliteKillsHud;
import java.util.List;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerListHud.class)
public class HoplitePlayerListMixin {
    @Inject(method = "collectPlayerEntries", at = @At("HEAD"), cancellable = true)
    private void asia$useKillListEntries(CallbackInfoReturnable<List<PlayerListEntry>> cir) {
        List<PlayerListEntry> entries = HopliteKillsHud.activeEntries();
        if (entries != null) cir.setReturnValue(entries);
    }

    @ModifyConstant(method = "render", constant = @Constant(intValue = 20))
    private int asia$killListRows(int rows) {
        return HopliteKillsHud.activeEntries() == null ? rows : 10;
    }

    @ModifyExpressionValue(method = "render", at = {
        @At(value = "FIELD", target = "Lnet/minecraft/client/gui/hud/PlayerListHud;header:Lnet/minecraft/text/Text;"),
        @At(value = "FIELD", target = "Lnet/minecraft/client/gui/hud/PlayerListHud;footer:Lnet/minecraft/text/Text;")
    })
    private Text asia$hideTabDecorationsInKillList(Text decoration) {
        return HopliteKillsHud.activeEntries() == null ? decoration : null;
    }
}
