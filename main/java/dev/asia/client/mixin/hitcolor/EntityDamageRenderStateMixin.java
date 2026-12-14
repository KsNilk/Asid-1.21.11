package dev.asia.client.mixin.hitcolor;

import dev.asia.client.hitcolor.DamageVariant;
import dev.asia.client.hitcolor.DamageVariantTracker;
import dev.asia.client.hitcolor.HitColorRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
public abstract class EntityDamageRenderStateMixin implements HitColorRenderState {
    @Unique private int asid$hurtTime;
    @Unique private int asid$deathTime;
    @Unique private DamageVariant asid$damageVariant = DamageVariant.OTHER;

    @Override
    public void asid$extractDamage(LivingEntity entity) {
        asid$hurtTime = entity.hurtTime;
        asid$deathTime = entity.deathTime;
        asid$damageVariant = DamageVariantTracker.get(entity);
    }

    @Override
    public int asid$getHurtTime() {
        return asid$hurtTime;
    }

    @Override
    public int asid$getDeathTime() {
        return asid$deathTime;
    }

    @Override
    public DamageVariant asid$getDamageVariant() {
        return asid$damageVariant;
    }
}
