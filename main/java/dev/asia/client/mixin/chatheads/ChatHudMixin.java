/*
 * Adapted from Chat Heads, Copyright (c) 2020 dzwdz.
 * This Source Code Form is subject to the Mozilla Public License, v. 2.0.
 * See ChatHeads-LICENSE.txt in the distributed resources.
 */
package dev.asia.client.mixin.chatheads;

import dev.asia.client.chatheads.ChatHeads;
import dev.asia.client.nickname.Nickname;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    @Unique
    private int asid$chatHeadSettings = Integer.MIN_VALUE;

    @Unique
    private int asid$nicknameVersion = -1;

    @Shadow
    @Final
    private List<ChatHudLine> messages;

    @Shadow
    private void refresh() {
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;IIIZZ)V", at = @At("HEAD"))
    private void asid$refreshChatHeadSettings(CallbackInfo ci) {
        int settings = ChatHeads.settingsHash();
        boolean changed = settings != asid$chatHeadSettings
            || Nickname.chatNeedsRefresh(asid$nicknameVersion, messages);
        asid$chatHeadSettings = settings;
        asid$nicknameVersion = Nickname.version();
        if (changed) refresh();
    }
}
