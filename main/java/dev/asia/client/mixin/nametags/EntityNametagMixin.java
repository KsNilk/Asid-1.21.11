package dev.asia.client.mixin.nametags;

import dev.asia.client.nametags.Nametags;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityNametagMixin {
    @Inject(method = "updateRenderState", at = @At("HEAD"))
    private void asid$captureNametag(Entity entity, EntityRenderState state, float tickDelta, CallbackInfo ci) {
        Nametags.updateState(entity, state);
    }

    @Inject(method = "renderLabelIfPresent", at = @At("HEAD"), cancellable = true)
    private void asid$hideNametag(EntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
                                 CameraRenderState camera, CallbackInfo ci) {
        if (Nametags.shouldHide(state)) ci.cancel();
    }
}
