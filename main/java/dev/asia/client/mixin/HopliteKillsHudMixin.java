package dev.asia.client.mixin;

import dev.asia.client.hud.HopliteKillsHud;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class HopliteKillsHudMixin {
    @Inject(method = "renderPlayerList", at = @At("TAIL"))
    private void asia$renderKillList(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        HopliteKillsHud.render(context, context.getScaledWindowWidth(), false);
    }
}
