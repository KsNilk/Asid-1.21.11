package dev.asia.client.mixin;

import dev.asia.client.hud.AsiaHud;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class StatusEffectOverlayMixin {
    @Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
    private void asid$hideVanillaPotions(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (AsiaHud.shouldHideVanillaPotions()) ci.cancel();
    }
}
