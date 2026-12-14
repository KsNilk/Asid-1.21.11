package dev.asia.client.mixin.zoom;

import dev.asia.client.zoom.ZoomController;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
public abstract class KeyboardZoomMixin {
    @Shadow @Final private MinecraftClient client;

    @Inject(method = "onKey", at = @At("HEAD"))
    private void asid$zoomKey(long window, int action, KeyInput input, CallbackInfo ci) {
        if (window == client.getWindow().getHandle()) {
            ZoomController.onKey(client, input.key(), action);
        }
    }
}
