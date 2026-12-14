package dev.asia.client.mixin.sprint;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.asia.client.sprint.Sprint;
import net.minecraft.client.Mouse;
import net.minecraft.client.util.InputUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Mouse.class)
public abstract class SprintMouseMixin {
    @WrapOperation(method = "onMouseButton", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/option/KeyBinding;onKeyPressed(Lnet/minecraft/client/util/InputUtil$Key;)V"))
    private void asia$onSprintMouseButton(InputUtil.Key key, Operation<Void> original) {
        original.call(key);
        Sprint.onKeyPressed(key);
    }
}
