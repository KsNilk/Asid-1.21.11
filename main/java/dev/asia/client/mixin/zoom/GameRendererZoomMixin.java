/*
 * Copyright (c) 2019-2026 Wurst-Imperium and contributors.
 *
 * Adapted from WI Zoom for Asid and Minecraft 1.21.11.
 * Licensed under the GNU General Public License, version 3 or later.
 * See LICENSE-WI-Zoom.txt.
 */
package dev.asia.client.mixin.zoom;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.asia.client.zoom.ZoomController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public abstract class GameRendererZoomMixin {
    @Shadow @Final private MinecraftClient client;

    @ModifyReturnValue(method = "getFov(Lnet/minecraft/client/render/Camera;FZ)F", at = @At("RETURN"))
    private float asid$zoomFov(float original, Camera camera, float tickProgress, boolean changingFov) {
        return ZoomController.changeFov(client, original, tickProgress);
    }
}
