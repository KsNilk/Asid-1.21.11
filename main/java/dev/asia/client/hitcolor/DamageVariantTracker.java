package dev.asia.client.hitcolor;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.registry.tag.DamageTypeTags;

public final class DamageVariantTracker {
    private DamageVariantTracker() {
    }

    public static void record(LivingEntity entity, DamageSource source) {
        DamageVariantHolder data = (DamageVariantHolder) entity;
        data.asid$setDamageVariant(classify(source));
        data.asid$setDamageTick(entity.age);
    }

    public static void recordCritical(LivingEntity entity) {
        DamageVariantHolder data = (DamageVariantHolder) entity;
        DamageVariant variant = data.asid$getDamageVariant();
        if (variant != null && entity.age - data.asid$getDamageTick() <= 1
            && entity.hurtTime > 0 && variant != DamageVariant.MACE) {
            data.asid$setDamageVariant(DamageVariant.CRITICAL);
        }
    }

    public static DamageVariant get(LivingEntity entity) {
        DamageVariant variant = ((DamageVariantHolder) entity).asid$getDamageVariant();
        return variant == null ? DamageVariant.OTHER : variant;
    }

    private static DamageVariant classify(DamageSource source) {
        if (source.isIn(DamageTypeTags.MACE_SMASH)) return DamageVariant.MACE;
        if (source.isIn(DamageTypeTags.IS_PROJECTILE)) return DamageVariant.RANGED;
        if (source.isIn(DamageTypeTags.IS_EXPLOSION)) return DamageVariant.EXPLOSION;
        if (source.isOf(DamageTypes.MAGIC) || source.isOf(DamageTypes.INDIRECT_MAGIC)
            || source.isOf(DamageTypes.SONIC_BOOM) || source.isOf(DamageTypes.DRAGON_BREATH)
            || source.isOf(DamageTypes.WITHER)) return DamageVariant.MAGIC;
        if (source.isIn(DamageTypeTags.IS_PLAYER_ATTACK) || source.isOf(DamageTypes.MOB_ATTACK)
            || source.isOf(DamageTypes.MOB_ATTACK_NO_AGGRO)) return DamageVariant.MELEE;
        Entity direct = source.getSource();
        if (direct instanceof ProjectileEntity) return DamageVariant.RANGED;
        if (direct instanceof LivingEntity && direct == source.getAttacker()) return DamageVariant.MELEE;
        return DamageVariant.OTHER;
    }
}
