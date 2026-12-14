package dev.asia.client.mixin.teammates;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.asia.client.teammates.Teammates;
import dev.asia.client.teammates.render.TeammateRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.FramePass;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.memory.ObjectAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Inject(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/WorldRenderer;renderLateDebug(Lnet/minecraft/client/render/FrameGraphBuilder;Lnet/minecraft/client/render/state/CameraRenderState;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Matrix4f;)V",
            shift = At.Shift.AFTER
        )
    )
    private void asia$renderTeammates(ObjectAllocator allocator, RenderTickCounter tickCounter,
                                      boolean renderBlockOutline, Camera camera, Matrix4f positionMatrix,
                                      Matrix4f modelViewMatrix, Matrix4f projectionMatrix, GpuBufferSlice fogBuffer,
                                      Vector4f fogColor, boolean renderSky, CallbackInfo ci,
                                      @Local FrameGraphBuilder frameGraphBuilder) {
        if (!Teammates.enabled() || Teammates.all().isEmpty()) return;
        FramePass framePass = frameGraphBuilder.createPass("asia_teammate_markers");
        DefaultFramebufferSet framebuffers = ((WorldRendererAccessor) this).asia$getFramebufferSet();
        framebuffers.mainFramebuffer = framePass.transfer(framebuffers.mainFramebuffer);
        framePass.setRenderer(() -> {
            RenderSystem.setShaderFog(fogBuffer);
            TeammateRenderer.render(new MatrixStack(), camera, Teammates.all(), tickCounter.getTickProgress(true));
        });
    }
}
