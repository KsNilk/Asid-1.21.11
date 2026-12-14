package dev.asia.client.mixin.crosshair;

import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.OptionalInt;

@Mixin(FireworkRocketEntity.class)
public interface FireworkRocketAccessor {
    @Accessor("SHOOTER_ENTITY_ID")
    static TrackedData<OptionalInt> asia$getShooterId() {
        throw new AssertionError();
    }
}
