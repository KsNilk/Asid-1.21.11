package dev.asia.client.mixin.particlechanger;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.asia.client.module.ClientModule;
import dev.asia.client.particlechanger.ParticleChanger;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.ThreadLocalRandom;

@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {
    @WrapOperation(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleManager;createParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;"))
    private Particle asia$customize(ParticleManager manager, ParticleEffect effect, double x, double y, double z,
                                    double vx, double vy, double vz, Operation<Particle> create) {
        ClientModule module = ParticleChanger.activeModule();
        if (module == null) return create.call(manager, effect, x, y, z, vx, vy, vz);
        if (ParticleChanger.hidesAll(module)) return null;
        ParticleChanger.ParticleSettings settings = ParticleChanger.settings(effect.getType());
        if (settings == null) return create.call(manager, effect, x, y, z, vx, vy, vz);
        if (settings.hidden()) return null;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int count = settings.count(random);
        if (count == 0) return null;
        Particle particle = settings.apply(create.call(manager, effect, x, y, z, vx, vy, vz));
        if (particle == null) return null;
        for (int copy = 1; copy < count; copy++) {
            Particle extra = create.call(manager, effect, x + random.nextDouble(-0.2, 0.2),
                y + random.nextDouble(-0.2, 0.2), z + random.nextDouble(-0.2, 0.2),
                vx * random.nextDouble(0.6, 1.3), vy * random.nextDouble(0.6, 1.3), vz * random.nextDouble(0.6, 1.3));
            if (extra != null) manager.addParticle(settings.apply(extra));
        }
        return particle;
    }

    @Inject(method = {
        "addParticle(Lnet/minecraft/client/particle/Particle;)V",
        "addToBatch",
        "addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/particle/ParticleEffect;)V",
        "addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/particle/ParticleEffect;I)V"
    },
        at = @At("HEAD"), cancellable = true)
    private void asia$hideParticles(CallbackInfo ci) {
        if (ParticleChanger.hidesAll()) ci.cancel();
    }
}
