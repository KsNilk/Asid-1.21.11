package dev.asia.client.mixin.hitcolor;

import dev.asia.client.hitcolor.HitColorController;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class HitColorFrameMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void asid$updateDamageOverlay(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        HitColorController.updateOverlay();
    }
}
