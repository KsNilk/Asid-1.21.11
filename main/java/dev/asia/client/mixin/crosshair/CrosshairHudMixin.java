package dev.asia.client.mixin.crosshair;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.asia.client.crosshair.CrosshairRenderer;
import dev.asia.client.crosshair.CrosshairSettings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InGameHud.class)
public abstract class CrosshairHudMixin {
    @ModifyExpressionValue(method = "renderCrosshair", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/option/Perspective;isFirstPerson()Z"))
    private boolean asia$allowThirdPersonCrosshair(boolean firstPerson) {
        return firstPerson || CrosshairRenderer.isEnabled() && CrosshairSettings.get().showInThirdPerson;
    }

    @ModifyExpressionValue(method = "renderCrosshair", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/hud/InGameHud;shouldRenderSpectatorCrosshair(Lnet/minecraft/util/hit/HitResult;)Z"))
    private boolean asia$allowSpectatorCrosshair(boolean vanilla) {
        return CrosshairRenderer.isEnabled() ? CrosshairSettings.get().showInSpectator : vanilla;
    }

    @WrapOperation(method = "renderCrosshair", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
    private void asia$replaceCrosshairSprite(DrawContext context, RenderPipeline pipeline, Identifier sprite,
                                             int x, int y, int width, int height, Operation<Void> original,
                                             @Local(argsOnly = true) RenderTickCounter ticks) {
        if (!CrosshairRenderer.renderHud(context, ticks, x + width / 2, y + height / 2)) {
            original.call(context, pipeline, sprite, x, y, width, height);
        }
    }
}
