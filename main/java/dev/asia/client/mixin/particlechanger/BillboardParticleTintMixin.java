package dev.asia.client.mixin.particlechanger;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.asia.client.particlechanger.ParticleTint;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.util.math.ColorHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BillboardParticle.class)
public abstract class BillboardParticleTintMixin implements ParticleTint {
    @Unique private int asia$particleTint = 0xFFFFFFFF;
    @Unique private boolean asia$replaceParticleColor;

    @Override
    public void asia$setParticleTint(int color, boolean replace) {
        asia$particleTint = color;
        asia$replaceParticleColor = replace;
    }

    @ModifyExpressionValue(method = "renderVertex",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/ColorHelper;fromFloats(FFFF)I"))
    private int asia$tintParticle(int color) {
        if (asia$replaceParticleColor) {
            return ColorHelper.withAlpha(ColorHelper.getAlpha(color) * ColorHelper.getAlpha(asia$particleTint) / 255,
                asia$particleTint);
        }
        return ColorHelper.mix(color, asia$particleTint);
    }

    @ModifyExpressionValue(method = "renderVertex",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/BillboardParticle;getRenderType()Lnet/minecraft/client/particle/BillboardParticle$RenderType;"))
    private BillboardParticle.RenderType asia$useTintOpacity(BillboardParticle.RenderType type) {
        return type == BillboardParticle.RenderType.PARTICLE_ATLAS_OPAQUE && ColorHelper.getAlpha(asia$particleTint) < 255
            ? BillboardParticle.RenderType.PARTICLE_ATLAS_TRANSLUCENT : type;
    }
}
