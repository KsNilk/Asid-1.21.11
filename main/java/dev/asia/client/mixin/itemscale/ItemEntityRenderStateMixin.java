package dev.asia.client.mixin.itemscale;

import dev.asia.client.itemscale.DropItemScaleRenderState;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
public abstract class ItemEntityRenderStateMixin implements DropItemScaleRenderState {
    @Unique private float asid$dropItemScale = 1.0F;

    @Override
    public float asid$getDropItemScale() {
        return asid$dropItemScale;
    }

    @Override
    public void asid$setDropItemScale(float scale) {
        asid$dropItemScale = scale;
    }
}
