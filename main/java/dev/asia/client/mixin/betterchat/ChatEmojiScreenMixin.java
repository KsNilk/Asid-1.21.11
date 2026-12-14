package dev.asia.client.mixin.betterchat;

import dev.asia.client.betterchat.EmojiChat;
import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ChatScreen.class)
public abstract class ChatEmojiScreenMixin {
    @ModifyArg(method = "sendMessage", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/network/ClientPlayNetworkHandler;sendChatMessage(Ljava/lang/String;)V"))
    private String asid$sendEmojiUnicode(String message) {
        return EmojiChat.outgoing(message);
    }
}
