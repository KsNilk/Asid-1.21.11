package dev.asia.client.mixin.coolite;

import dev.asia.client.coolite.CooldownIconData;
import net.kztmc.mc.coolite.CooldownEntry;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CooldownEntry.class, remap = false)
public abstract class CooldownEntryMixin implements CooldownIconData {
    @Shadow @Final public long startTime;
    @Shadow @Final public long duration;

    @Unique
    private int asia$customModelData;

    @Redirect(method = {"<init>", "getProgress", "getRemainingTicks"},
        at = @At(value = "INVOKE", target = "Ljava/lang/System;currentTimeMillis()J"), require = 3)
    private long asia$useMonotonicClock() {
        return Util.getMeasuringTimeMs();
    }

    @Inject(method = "isFinished", at = @At("HEAD"), cancellable = true)
    private void asia$checkDeadline(CallbackInfoReturnable<Boolean> callback) {
        callback.setReturnValue(Util.getMeasuringTimeMs() - startTime >= duration);
    }

    @Override
    public int asia$getCustomModelData() {
        return asia$customModelData;
    }

    @Override
    public void asia$setCustomModelData(int customModelData) {
        asia$customModelData = customModelData;
    }
}
