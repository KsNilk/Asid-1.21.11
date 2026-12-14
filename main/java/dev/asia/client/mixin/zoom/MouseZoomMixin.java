/*
 * Copyright (c) 2019-2026 Wurst-Imperium and contributors.
 *
 * Adapted from WI Zoom for Asid and Minecraft 1.21.11.
 * Licensed under the GNU General Public License, version 3 or later.
 * See LICENSE-WI-Zoom.txt.
 */
package dev.asia.client.mixin.zoom;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.asia.client.module.ClientModule;
import dev.asia.client.zoom.ZoomController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public abstract class MouseZoomMixin {
    @Shadow @Final private MinecraftClient client;

    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void asid$zoomMouseButton(long window, MouseInput input, int action, CallbackInfo ci) {
        if (window == client.getWindow().getHandle()) {
            ZoomController.onKey(client, ClientModule.mouseKeybind(input.button()), action);
        }
    }

    @ModifyExpressionValue(
        method = "updateMouse(D)V",
        at = @At(value = "INVOKE", target = "Ljava/lang/Double;doubleValue()D", ordinal = 0)
    )
    private double asid$zoomSensitivity(double original) {
        return ZoomController.changeSensitivity(client, original);
    }
}
