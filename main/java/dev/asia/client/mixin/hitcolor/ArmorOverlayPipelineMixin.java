package dev.asia.client.mixin.hitcolor;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gl.RenderPipelines;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(RenderPipelines.class)
public abstract class ArmorOverlayPipelineMixin {
    @WrapOperation(
        method = "<clinit>",
        slice = @Slice(
            from = @At(value = "CONSTANT", args = "stringValue=pipeline/armor_cutout_no_cull"),
            to = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC,
                target = "Lnet/minecraft/client/gl/RenderPipelines;ARMOR_DECAL_CUTOUT_NO_CULL:Lcom/mojang/blaze3d/pipeline/RenderPipeline;")
        ),
        at = @At(value = "INVOKE", remap = false,
            target = "Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;withShaderDefine(Ljava/lang/String;)Lcom/mojang/blaze3d/pipeline/RenderPipeline$Builder;"),
        require = 4
    )
    private static RenderPipeline.Builder asid$enableArmorOverlay(RenderPipeline.Builder builder, String define,
                                                                   Operation<RenderPipeline.Builder> original) {
        return "NO_OVERLAY".equals(define) ? builder.withSampler("Sampler1") : original.call(builder, define);
    }
}
