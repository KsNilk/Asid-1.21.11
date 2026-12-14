package dev.asia.client.mixin.betterchat;

import dev.asia.client.betterchat.ChatStack;
import net.minecraft.client.gui.hud.ChatHudLine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChatHudLine.Visible.class)
public abstract class BetterChatVisibleLineMixin implements ChatStack.VisibleLine {
    @Unique private ChatHudLine asid$parent;

    @Override
    public ChatHudLine asia$parent() { return asid$parent; }

    @Override
    public void asia$setParent(ChatHudLine parent) { asid$parent = parent; }
}
