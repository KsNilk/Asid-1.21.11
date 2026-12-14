package dev.asia.client.mixin.attackindicator;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.asia.client.attackindicator.AttackIndicatorRenderer;
import dev.asia.client.attackindicator.AttackIndicatorSettings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class AttackIndicatorHudMixin {
    private static final String ATTACK_OPTION =
        "Lnet/minecraft/client/option/GameOptions;getAttackIndicator()Lnet/minecraft/client/option/SimpleOption;";

    @ModifyExpressionValue(method = {"renderCrosshair", "renderHotbar"},
        slice = @Slice(from = @At(value = "INVOKE", target = ATTACK_OPTION)),
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;", ordinal = 0))
    private Object asia$hideVanillaAttackIndicator(Object value) {
        return AttackIndicatorSettings.isEnabled() ? AttackIndicator.OFF : value;
    }

    @Inject(method = "renderCrosshair", at = @At(value = "INVOKE", target = ATTACK_OPTION))
    private void asia$renderCrosshairAttackIndicator(DrawContext context, RenderTickCounter ticks, CallbackInfo ci) {
        AttackIndicatorRenderer.renderHud(context, ticks.getTickProgress(false), false);
    }

    @Inject(method = "renderHotbar", at = @At(value = "INVOKE", target = ATTACK_OPTION))
    private void asia$renderHotbarAttackIndicator(DrawContext context, RenderTickCounter ticks, CallbackInfo ci) {
        AttackIndicatorRenderer.renderHud(context, ticks.getTickProgress(false), true);
    }
}
