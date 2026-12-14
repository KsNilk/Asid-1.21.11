package dev.asia.client.mixin.hitbox;

import dev.asia.client.hitbox.Hitbox;
import net.minecraft.client.render.debug.EntityHitboxDebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityHitboxDebugRenderer.class)
public abstract class VanillaHitboxMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void asia$replaceVanillaHitboxes(CallbackInfo ci) {
        if (Hitbox.enabled()) ci.cancel();
    }
}
