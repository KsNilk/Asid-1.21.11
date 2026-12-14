package dev.asia.client.mixin.hitcolor;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.asia.client.hitcolor.HitColorController;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.equipment.EquipmentModel.LayerType;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EquipmentRenderer.class)
public abstract class EquipmentHitColorMixin {
    @ModifyExpressionValue(
        method = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V",
        at = {
            @At(value = "FIELD", target = "Lnet/minecraft/client/render/OverlayTexture;DEFAULT_UV:I",
                opcode = Opcodes.GETSTATIC, ordinal = 0),
            @At(value = "FIELD", target = "Lnet/minecraft/client/render/OverlayTexture;DEFAULT_UV:I",
                opcode = Opcodes.GETSTATIC, ordinal = 2)
        }, require = 2
    )
    private int asid$tintArmor(int original, @Local(argsOnly = true) LayerType layerType,
                               @Local(argsOnly = true) Object state) {
        if (!(state instanceof LivingEntityRenderState living) || !living.hurt || !HitColorController.enabled()
            || !HitColorController.option(HitColorController.ARMOR_TINT)) return original;

        return switch (layerType) {
            case HUMANOID, HUMANOID_LEGGINGS, HORSE_BODY, WOLF_BODY, NAUTILUS_BODY ->
                LivingEntityRenderer.getOverlay(living, 0.0F);
            default -> original;
        };
    }
}
