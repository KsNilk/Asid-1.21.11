package dev.asia.client.mixin.zoom;

import dev.asia.client.zoom.ZoomController;
import net.minecraft.client.input.Scroller;
import net.minecraft.util.Util;
import org.joml.Vector2i;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Scroller.class)
public abstract class ScrollZoomMixin {
    @Shadow private double cumulHorizontal;
    @Shadow private double cumulVertical;

    @Inject(method = "update", at = @At(value = "FIELD", target = "Lnet/minecraft/client/input/Scroller;cumulVertical:D",
        opcode = Opcodes.PUTFIELD, ordinal = 1, shift = At.Shift.AFTER), cancellable = true)
    private void asid$scrollZoom(double horizontal, double vertical, CallbackInfoReturnable<Vector2i> cir) {
        double amount = cumulVertical;
        if (amount == 0.0D && Util.getOperatingSystem() == Util.OperatingSystem.OSX) amount = horizontal;
        if (ZoomController.onScroll(amount)) {
            cumulHorizontal = 0.0D;
            cumulVertical = 0.0D;
            cir.setReturnValue(new Vector2i());
        }
    }
}
