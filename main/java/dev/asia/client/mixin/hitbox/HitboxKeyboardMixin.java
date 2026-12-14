package dev.asia.client.mixin.hitbox;

import dev.asia.client.hitbox.Hitbox;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Keyboard.class)
public abstract class HitboxKeyboardMixin {
    @Inject(method = "processDebugKeys", at = @At("HEAD"), cancellable = true)
    private void asia$toggleStyledHitboxes(KeyInput input, CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (Hitbox.enabled() && client.options.debugShowHitboxesKey.matchesKey(input)) {
            Hitbox.toggleDrawing();
            cir.setReturnValue(true);
        }
    }
}
