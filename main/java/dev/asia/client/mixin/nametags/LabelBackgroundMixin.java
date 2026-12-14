package dev.asia.client.mixin.nametags;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.asia.client.nametags.Nametags;
import net.minecraft.client.render.command.LabelCommandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LabelCommandRenderer.Commands.class)
public abstract class LabelBackgroundMixin {
    @ModifyExpressionValue(method = "add", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/option/GameOptions;getTextBackgroundOpacity(F)F"))
    private float asid$nametagBackground(float original) {
        return Nametags.backgroundOpacity(original);
    }
}
