package dev.asia.client.mixin.betterchat;

import com.mojang.brigadier.suggestion.Suggestions;
import dev.asia.client.betterchat.BetterChat;
import dev.asia.client.betterchat.EmojiChat;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.screen.ChatInputSuggestor;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.CompletableFuture;

@Mixin(ChatInputSuggestor.class)
public abstract class ChatEmojiSuggestionsMixin {
    @Shadow @Final private Screen owner;
    @Shadow @Final TextFieldWidget textField;
    @Shadow @Final TextRenderer textRenderer;
    @Shadow boolean completingSuggestions;
    @Shadow private boolean windowActive;
    @Shadow private CompletableFuture<Suggestions> pendingSuggestions;
    @Shadow public abstract void show(boolean immediateNarration);

    @Inject(method = "refresh", at = @At("RETURN"))
    private void asid$suggestEmoji(CallbackInfo ci) {
        if (!(owner instanceof ChatScreen) || !BetterChat.emoji() || completingSuggestions) return;
        String message = textField.getText();
        if (message.stripLeading().startsWith("/")) return;

        Suggestions suggestions = EmojiChat.suggestions(message, textField.getCursor(), textRenderer, textField.getInnerWidth());
        if (suggestions == null) return;
        pendingSuggestions = CompletableFuture.completedFuture(suggestions);
        if (windowActive) show(false);
    }
}
