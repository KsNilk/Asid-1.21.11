package dev.asia.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {
    private static final Identifier SPLASH_BACKGROUND = Identifier.of("asia", "textures/client/splash.png");

    @Shadow
    private float progress;

    @Inject(method = "renderProgressBar", at = @At("HEAD"), cancellable = true)
    private void asia$renderProgressBar(DrawContext context, int x, int y, int right, int bottom, float alpha,
                                        CallbackInfo ci) {
        var window = MinecraftClient.getInstance().getWindow();
        int centerX = window.getScaledWidth() / 2;
        int centerY = window.getScaledHeight() / 2;
        int left = centerX - 45;
        int top = centerY - 5;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, SPLASH_BACKGROUND, 0, 0, 0.0F, 0.0F,
            window.getScaledWidth(), window.getScaledHeight(), 1920, 1017, 1920, 1017);
        context.fill(left, top, left + 90, top + 10, 0x32000000);
        int filledWidth = Math.round(90.0F * MathHelper.clamp(progress, 0.0F, 1.0F));
        context.fill(left, top, left + filledWidth, top + 10, 0xF7A778FF);
        ci.cancel();
    }
}
