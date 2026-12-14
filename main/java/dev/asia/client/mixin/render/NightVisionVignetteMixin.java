package dev.asia.client.mixin.render;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.asia.client.nightvision.NightVision;
import net.minecraft.client.gui.hud.InGameHud;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InGameHud.class)
public abstract class NightVisionVignetteMixin {
    @ModifyExpressionValue(method = "renderVignetteOverlay", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
        target = "Lnet/minecraft/client/gui/hud/InGameHud;vignetteDarkness:F"))
    private float asia$removeNightVisionVignette(float brightness) {
        return NightVision.isVanillaEnabled() ? 0.0F : brightness;
    }
}
