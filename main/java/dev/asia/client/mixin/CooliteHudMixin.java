package dev.asia.client.mixin;

import dev.asia.client.coolite.CooldownHud;
import net.minecraft.client.gui.DrawContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.kztmc.mc.coolite.CooldownHud", remap = false)
public class CooliteHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, remap = false)
    private static void asia$renderCooldowns(DrawContext context, CallbackInfo ci) {
        CooldownHud.render(context);
        ci.cancel();
    }
}
