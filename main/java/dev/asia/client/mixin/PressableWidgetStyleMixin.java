package dev.asia.client.mixin;

import dev.asia.client.ui.AsiaClickGuiScreen;
import dev.asia.client.ui.AsidTitleScreen;
import dev.asia.client.ui.PvpClickGuiScreen;
import dev.asia.client.ui.VanillaButtonStyler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PressableWidget.class)
public class PressableWidgetStyleMixin {
    @Inject(method = "drawButton", at = @At("HEAD"), cancellable = true)
    private void asia$drawAstolfoBackground(DrawContext context, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen instanceof AsidTitleScreen || client.currentScreen instanceof AsiaClickGuiScreen
            || client.currentScreen instanceof PvpClickGuiScreen) return;
        VanillaButtonStyler.renderBackground((PressableWidget) (Object) this, context);
        ci.cancel();
    }
}
