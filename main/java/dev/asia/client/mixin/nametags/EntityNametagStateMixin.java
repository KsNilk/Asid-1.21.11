package dev.asia.client.mixin.nametags;

import dev.asia.client.nametags.NametagRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
public abstract class EntityNametagStateMixin implements NametagRenderState {
    @Unique private Text asid$pingText;
    @Unique private boolean asid$ownNametag;

    @Override
    public Text asid$getPingText() {
        return asid$pingText;
    }

    @Override
    public void asid$setPingText(Text text) {
        asid$pingText = text;
    }

    @Override
    public boolean asid$isOwnNametag() {
        return asid$ownNametag;
    }

    @Override
    public void asid$setOwnNametag(boolean own) {
        asid$ownNametag = own;
    }
}
