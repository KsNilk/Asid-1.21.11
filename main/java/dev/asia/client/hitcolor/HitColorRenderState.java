package dev.asia.client.hitcolor;

import net.minecraft.entity.LivingEntity;

public interface HitColorRenderState {
    void asid$extractDamage(LivingEntity entity);

    int asid$getHurtTime();

    int asid$getDeathTime();

    DamageVariant asid$getDamageVariant();
}
