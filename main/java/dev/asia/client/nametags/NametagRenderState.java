package dev.asia.client.nametags;

import net.minecraft.text.Text;

public interface NametagRenderState {
    Text asid$getPingText();

    void asid$setPingText(Text text);

    boolean asid$isOwnNametag();

    void asid$setOwnNametag(boolean own);
}
