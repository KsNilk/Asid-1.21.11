package dev.asia.client.mixin;

import dev.asia.client.coolite.CooldownHud;
import dev.asia.client.notification.AsiaNotificationManager;
import dev.asia.client.render.AsiaNanoVgRenderer;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    @Inject(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/GameRenderer;render(Lnet/minecraft/client/render/RenderTickCounter;Z)V"
        )
    )
    private void asia$prepareHudFrame(boolean tick, CallbackInfo ci) {
        CooldownHud.beginFrame();
        AsiaNotificationManager.syncMusicIsland((MinecraftClient) (Object) this);
    }

    @Inject(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gl/Framebuffer;blitToScreen()V"
        )
    )
    private void asia$renderNanoVg(boolean tick, CallbackInfo ci) {
        AsiaNanoVgRenderer.renderFrame((MinecraftClient) (Object) this);
    }
}
