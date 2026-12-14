package dev.asia.client.mixin.sprint;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.asia.client.sprint.Sprint;
import net.minecraft.client.Keyboard;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Keyboard.class)
public abstract class SprintKeyboardMixin {
    @WrapOperation(method = "onKey", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/option/KeyBinding;onKeyPressed(Lnet/minecraft/client/util/InputUtil$Key;)V"))
    private void asia$onSprintKey(InputUtil.Key key, Operation<Void> original, @Local(argsOnly = true) int action) {
        original.call(key);
        if (action == GLFW.GLFW_PRESS) Sprint.onKeyPressed(key);
    }
}
