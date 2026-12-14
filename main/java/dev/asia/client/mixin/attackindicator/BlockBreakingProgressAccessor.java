package dev.asia.client.mixin.attackindicator;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPlayerInteractionManager.class)
public interface BlockBreakingProgressAccessor {
    @Accessor("currentBreakingProgress")
    float asia$getBlockBreakingProgress();
}
