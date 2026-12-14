package dev.asia.client.mixin.hitcolor;

import dev.asia.client.hitcolor.DamageVariant;
import dev.asia.client.hitcolor.DamageVariantHolder;
import dev.asia.client.hitcolor.DamageVariantTracker;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageMixin implements DamageVariantHolder {
    @Unique private DamageVariant asid$damageVariant;
    @Unique private int asid$damageTick;

    @Inject(method = "onDamaged", at = @At("HEAD"))
    private void asid$recordDamageType(DamageSource source, CallbackInfo ci) {
        DamageVariantTracker.record((LivingEntity) (Object) this, source);
    }

    @Override
    public DamageVariant asid$getDamageVariant() {
        return asid$damageVariant;
    }

    @Override
    public void asid$setDamageVariant(DamageVariant variant) {
        asid$damageVariant = variant;
    }

    @Override
    public int asid$getDamageTick() {
        return asid$damageTick;
    }

    @Override
    public void asid$setDamageTick(int tick) {
        asid$damageTick = tick;
    }
}
