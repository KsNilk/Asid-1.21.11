package dev.asia.client.mixin.confirmedhit;

import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPlayerEntity.class)
public interface LocalSprintAccessor {
    @Accessor("lastSprinting")
    boolean asia$getLastSprinting();
}
