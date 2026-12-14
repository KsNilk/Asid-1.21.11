package dev.asia.client.mixin.itemscale;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.asia.client.itemscale.DropItemScale;
import dev.asia.client.itemscale.DropItemScaleRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.entity.state.ItemStackEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
    @ModifyExpressionValue(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/ItemEntity;getStack()Lnet/minecraft/item/ItemStack;"))
    private ItemStack asid$captureDropItemScale(ItemStack stack, ItemEntity entity, ItemEntityRenderState state, float tickDelta) {
        ((DropItemScaleRenderState) state).asid$setDropItemScale(DropItemScale.scaleFor(stack));
        return stack;
    }

    @ModifyArg(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/ItemEntityRenderer;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/ItemStackEntityRenderState;Lnet/minecraft/util/math/random/Random;Lnet/minecraft/util/math/Box;)V"), index = 0)
    private MatrixStack asid$scaleDropItem(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                          ItemStackEntityRenderState state, Random random, Box bounds) {
        float scale = ((DropItemScaleRenderState) state).asid$getDropItemScale();
        if (scale != 1.0F) {
            // Preserve the model's original gap above the ground while it bobs.
            matrices.translate(0.0F, (float) bounds.minY * (1.0F - scale), 0.0F);
            matrices.scale(scale, scale, scale);
        }
        return matrices;
    }
}
