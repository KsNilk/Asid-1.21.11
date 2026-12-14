package dev.asia.client.mixin.confirmedhit;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.asia.client.confirmedhit.ConfirmedHit;
import dev.asia.client.confirmedhit.HitSounds;
import dev.asia.client.reachdisplay.ReachDisplay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Util;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.IdentityHashMap;
import java.util.Map;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class HitPacketMixin {
    @Unique private final Map<Packet<?>, Long> asia$receivedTimes = new IdentityHashMap<>();

    @Inject(method = "onEntityDamage", at = @At("HEAD"))
    private void asia$stampDamage(EntityDamageS2CPacket packet, CallbackInfo ci) {
        asia$stamp(packet);
    }

    @Inject(method = "onPlaySound", at = @At("HEAD"))
    private void asia$stampSound(PlaySoundS2CPacket packet, CallbackInfo ci) {
        asia$stamp(packet);
    }

    @Inject(method = "onPlaySoundFromEntity", at = @At("HEAD"))
    private void asia$stampAttachedSound(PlaySoundFromEntityS2CPacket packet, CallbackInfo ci) {
        asia$stamp(packet);
    }

    @Unique
    private void asia$stamp(Packet<?> packet) {
        if (MinecraftClient.getInstance().isOnThread() || !ConfirmedHit.tracksPackets()) return;
        long now = Util.getMeasuringTimeMs();
        synchronized (asia$receivedTimes) {
            asia$receivedTimes.values().removeIf(time -> now - time > 1_000);
            asia$receivedTimes.put(packet, now);
        }
    }

    @Unique
    private long asia$receivedAt(Packet<?> packet) {
        synchronized (asia$receivedTimes) {
            Long time = asia$receivedTimes.remove(packet);
            return time != null ? time : Util.getMeasuringTimeMs();
        }
    }

    @WrapOperation(method = "onEntityDamage", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/Entity;onDamaged(Lnet/minecraft/entity/damage/DamageSource;)V"))
    private void asia$matchHit(Entity target, DamageSource source, Operation<Void> original, EntityDamageS2CPacket packet) {
        ReachDisplay.confirmAttack(target, source);
        if (ConfirmedHit.tracksPackets()) {
            ConfirmedHit.damage(target, source, asia$receivedAt(packet), () -> original.call(target, source));
        } else {
            original.call(target, source);
        }
    }

    @WrapOperation(method = "onPlaySound", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/world/ClientWorld;playSound(Lnet/minecraft/entity/Entity;DDDLnet/minecraft/registry/entry/RegistryEntry;Lnet/minecraft/sound/SoundCategory;FFJ)V"))
    private void asia$matchSound(ClientWorld world, Entity listener, double x, double y, double z,
                                 RegistryEntry<SoundEvent> sound, SoundCategory category, float volume, float pitch,
                                 long seed, Operation<Void> original, PlaySoundS2CPacket packet) {
        if (ConfirmedHit.tracksPackets()) {
            HitSounds.playServerSound(world, sound.value(), null, new Vec3d(x, y, z), asia$receivedAt(packet),
                () -> original.call(world, listener, x, y, z, sound, category, volume, pitch, seed));
        } else {
            original.call(world, listener, x, y, z, sound, category, volume, pitch, seed);
        }
    }

    @WrapOperation(method = "onPlaySoundFromEntity", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/world/ClientWorld;playSoundFromEntity(Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lnet/minecraft/registry/entry/RegistryEntry;Lnet/minecraft/sound/SoundCategory;FFJ)V"))
    private void asia$matchAttachedSound(ClientWorld world, Entity listener, Entity source, RegistryEntry<SoundEvent> sound,
                                         SoundCategory category, float volume, float pitch, long seed,
                                         Operation<Void> original, PlaySoundFromEntityS2CPacket packet) {
        if (ConfirmedHit.tracksPackets()) {
            HitSounds.playServerSound(world, sound.value(), source, source.getEntityPos(), asia$receivedAt(packet),
                () -> original.call(world, listener, source, sound, category, volume, pitch, seed));
        } else {
            original.call(world, listener, source, sound, category, volume, pitch, seed);
        }
    }

    @WrapOperation(method = "onEntityAnimation", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/particle/ParticleManager;addEmitter(Lnet/minecraft/entity/Entity;Lnet/minecraft/particle/ParticleEffect;)V"))
    private void asia$skipReplacedParticles(ParticleManager manager, Entity target, ParticleEffect particle,
                                           Operation<Void> original) {
        if (!ConfirmedHit.replacesServerParticles(target, particle == ParticleTypes.CRIT)) {
            original.call(manager, target, particle);
        }
    }
}
