package dev.asia.client.mixin.nametags;

import dev.asia.client.nametags.Nametags;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossBarHud.class)
public abstract class BossBarMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void asid$hideBossbar(DrawContext context, CallbackInfo ci) {
        if (!Nametags.showBossbar()) ci.cancel();
    }
}
