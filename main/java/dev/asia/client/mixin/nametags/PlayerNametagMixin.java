package dev.asia.client.mixin.nametags;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.asia.client.nametags.Nametags;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerNametagMixin {
    @Inject(method = "renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
        at = @At("HEAD"), cancellable = true)
    private void asid$hidePlayerNametag(PlayerEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
                                       CameraRenderState camera, CallbackInfo ci) {
        if (Nametags.shouldHide(state)) ci.cancel();
    }

    @WrapOperation(method = "renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitLabel(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/util/math/Vec3d;ILnet/minecraft/text/Text;ZIDLnet/minecraft/client/render/state/CameraRenderState;)V", ordinal = 1))
    private void asid$appendPing(OrderedRenderCommandQueue queue, MatrixStack matrices, Vec3d position, int y,
                                 Text name, boolean seeThrough, int light, double distance, CameraRenderState camera,
                                 Operation<Void> original, @Local(argsOnly = true) PlayerEntityRenderState state) {
        original.call(queue, matrices, position, y, Nametags.appendClientLogo(name, state), seeThrough, light, distance, camera);
        Text ping = Nametags.pingText(state);
        if (ping != null) queue.submitLabel(matrices, position, y - 10, ping, seeThrough, light, distance, camera);
    }
}
