package dev.asia.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.asia.client.hud.ScoreboardHud;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class ScoreboardHudMixin {
    @Unique
    private static final String SCOREBOARD_SIDEBAR =
        "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V";
    @Unique
    private ScoreboardHud.ServerIpDisplay asia$serverIpDisplay;

    @Inject(method = "render", at = @At("HEAD"))
    private void asia$clearScoreboardBounds(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        ScoreboardHud.clearBounds();
    }

    @WrapMethod(method = SCOREBOARD_SIDEBAR)
    private void asia$withScoreboardTransform(DrawContext context, ScoreboardObjective objective,
                                               Operation<Void> original) {
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            asia$serverIpDisplay = ScoreboardHud.serverIpDisplay();
            original.call(context, objective);
        } finally {
            asia$serverIpDisplay = null;
            matrices.popMatrix();
        }
    }

    @ModifyExpressionValue(method = SCOREBOARD_SIDEBAR, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/scoreboard/ScoreboardObjective;getDisplayName()Lnet/minecraft/text/Text;"))
    private Text asia$replaceScoreboardTitleIp(Text title) {
        MutableText replacement = asia$serverIpDisplay == null ? null : asia$serverIpDisplay.replace(title);
        return replacement == null ? title : replacement;
    }

    @ModifyExpressionValue(method = "method_55439", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/scoreboard/Team;decorateName(Lnet/minecraft/scoreboard/AbstractTeam;Lnet/minecraft/text/Text;)Lnet/minecraft/text/MutableText;"),
        @At(value = "INVOKE", target = "Lnet/minecraft/scoreboard/ScoreboardEntry;formatted(Lnet/minecraft/scoreboard/number/NumberFormat;)Lnet/minecraft/text/MutableText;")
    }, require = 2)
    private MutableText asia$replaceScoreboardEntryIp(MutableText entry) {
        MutableText replacement = asia$serverIpDisplay == null ? null : asia$serverIpDisplay.replace(entry);
        return replacement == null ? entry : replacement;
    }

    @WrapOperation(method = SCOREBOARD_SIDEBAR, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V", ordinal = 0))
    private void asia$scaleScoreboard(DrawContext context, int left, int top, int right, int headerBottom, int color,
                                     Operation<Void> original, @Local(index = 13) int panelBottom) {
        ScoreboardHud.transform(context, left, top, right, panelBottom);
        original.call(context, left, top, right, headerBottom, color);
    }
}
