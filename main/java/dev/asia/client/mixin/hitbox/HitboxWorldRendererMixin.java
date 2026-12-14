package dev.asia.client.mixin.hitbox;

import com.llamalad7.mixinextras.sugar.Local;
import dev.asia.client.hitbox.HitboxRenderer;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class HitboxWorldRendererMixin {
    @Unique private Frustum asia$hitboxFrustum;

    @Inject(method = "renderMain", at = @At("HEAD"))
    private void asia$captureHitboxFrustum(CallbackInfo ci, @Local(argsOnly = true) Frustum frustum) {
        asia$hitboxFrustum = frustum;
    }

    @Inject(method = "collectGizmos", at = @At("HEAD"))
    private void asia$drawCustomHitboxes(CallbackInfo ci) {
        HitboxRenderer.render(asia$hitboxFrustum);
    }
}
