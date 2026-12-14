package dev.asia.client.mixin.hitbox;

import dev.asia.client.hitbox.HitboxFog;
import net.minecraft.client.render.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;

@Mixin(FogRenderer.class)
public abstract class HitboxFogMixin {
    @Inject(method = "applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V", at = @At("HEAD"))
    private void asia$captureHitboxFog(ByteBuffer buffer, int offset, Vector4f color, float environmentalStart,
                                      float environmentalEnd, float renderDistanceStart, float renderDistanceEnd,
                                      float skyEnd, float cloudEnd, CallbackInfo ci) {
        HitboxFog.capture(color.x, color.y, color.z, color.w,
            environmentalStart, environmentalEnd, renderDistanceStart, renderDistanceEnd);
    }
}
