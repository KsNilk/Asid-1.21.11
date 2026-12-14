/*
 * Adapted from Chat Heads, Copyright (c) 2020 dzwdz.
 * This Source Code Form is subject to the Mozilla Public License, v. 2.0.
 * See ChatHeads-LICENSE.txt in the distributed resources.
 */
package dev.asia.client.mixin.chatheads;

import dev.asia.client.betterchat.BetterChat;
import dev.asia.client.betterchat.ChatMessageText;
import dev.asia.client.betterchat.ChatStack;
import dev.asia.client.betterchat.EmojiChat;
import dev.asia.client.chatheads.ChatHeads;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.time.Instant;
import java.util.List;

@Mixin(ChatHudLine.class)
public abstract class ChatHudLineMixin implements ChatStack.MessageData {
    @Unique
    private ChatHeads.MessageContext asid$chatHeadContext;
    @Unique private Instant asid$receivedAt;
    @Unique private Text asid$display;
    @Unique private int asid$repeatCount;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void asid$captureChatSender(int tick, Text content, MessageSignatureData signature, MessageIndicator indicator, CallbackInfo ci) {
        asid$chatHeadContext = ChatHeads.captureContext(content);
        asid$receivedAt = Instant.now();
        asid$display = content;
        asid$repeatCount = 1;
    }

    @Override
    public Instant asia$receivedAt() { return asid$receivedAt; }

    @Override
    public void asia$setChatDisplay(Text content, int count) {
        asid$display = content;
        asid$repeatCount = count;
    }

    @Override
    public Text asia$chatDisplay() { return asid$display; }

    @Override
    public ChatMessageText.Source asia$source() { return asid$chatHeadContext.source(); }

    @Override
    public PlayerListEntry asia$sender() { return asid$chatHeadContext.sender(); }

    @Redirect(method = "breakLines", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/util/ChatMessages;breakRenderedChatMessageLines(Lnet/minecraft/text/StringVisitable;ILnet/minecraft/client/font/TextRenderer;)Ljava/util/List;"))
    private List<OrderedText> asid$addChatHeads(StringVisitable message, int width, TextRenderer renderer) {
        if (asid$display == null) return List.of();
        Text content = ChatMessageText.decorate(asid$display, asia$source(), asid$receivedAt, asia$sender());
        content = EmojiChat.display(content);
        if (asid$repeatCount > 1) {
            content = Text.empty().append(content).append(Text.literal(" ×" + asid$repeatCount).formatted(Formatting.GRAY));
        }
        List<OrderedText> lines = ChatHeads.breakLines(content, (Text) message, asid$chatHeadContext, renderer, width);
        if (BetterChat.shadow()) return lines;
        return lines.stream().map(line -> (OrderedText) visitor ->
            line.accept((index, style, codePoint) -> visitor.accept(index, style.withoutShadow(), codePoint))).toList();
    }
}
