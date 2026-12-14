package dev.asia.client.mixin.betterchat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.asia.client.betterchat.BetterChat;
import dev.asia.client.betterchat.ChatImagePreview;
import dev.asia.client.betterchat.ChatStack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatInputSuggestor;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.net.URI;
import java.util.List;

@Mixin(ChatScreen.class)
abstract class BetterChatScreenInteractionMixin {
    @Unique private ChatHudLine asia$previewMessage;
    @Unique private List<URI> asia$previewLinks = List.of();
    @Unique private int asia$previewIndex;
    @Unique private int asia$failedPreviews;
    @Unique private long asia$hoverStarted;
    @Unique private boolean asia$controlDown;

    @WrapOperation(method = "mouseClicked", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/screen/ChatInputSuggestor;mouseClicked(Lnet/minecraft/client/gui/Click;)Z"))
    private boolean asia$copyChatMessage(ChatInputSuggestor suggestions, Click event, Operation<Boolean> original) {
        if (original.call(suggestions, event)) return true;
        if (!BetterChat.copyChat()) return false;
        boolean copy = event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && BetterChat.copyChatRightClick()
            || event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && BetterChat.copyKeyDown();
        if (!copy) return false;

        MinecraftClient minecraft = MinecraftClient.getInstance();
        ChatHudLine message = asia$findMessage(minecraft, event.x(), event.y());
        if (message == null) return false;
        Text content = ChatStack.data(message).asia$chatDisplay();
        if (content == null) return false;
        minecraft.keyboard.setClipboard(content.getString());
        return true;
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void asia$extractImagePreview(DrawContext graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!BetterChat.hoverImagePreview()) {
            asia$previewMessage = null;
            asia$previewLinks = List.of();
            return;
        }
        MinecraftClient minecraft = MinecraftClient.getInstance();
        boolean controlDown = minecraft.isCtrlPressed();
        ChatHudLine message = asia$findMessage(minecraft, mouseX, mouseY);
        if (message != asia$previewMessage) {
            asia$previewMessage = message;
            Text content = message == null ? null : ChatStack.data(message).asia$chatDisplay();
            asia$previewLinks = content == null ? List.of() : ChatImagePreview.links(content);
            asia$hoverStarted = System.nanoTime();
            asia$previewIndex = 0;
            asia$failedPreviews = 0;
        } else if (controlDown && !asia$controlDown && asia$previewLinks.size() > 1) {
            asia$previewIndex = (asia$previewIndex + 1) % asia$previewLinks.size();
            asia$failedPreviews = 0;
        }
        asia$controlDown = controlDown;
        while (asia$failedPreviews < asia$previewLinks.size()) {
            URI link = asia$previewLinks.get(asia$previewIndex);
            if (ChatImagePreview.render(minecraft, graphics, link, mouseX, mouseY, asia$hoverStarted)) break;
            asia$previewIndex = (asia$previewIndex + 1) % asia$previewLinks.size();
            asia$failedPreviews++;
        }
    }

    @Unique
    private static ChatHudLine asia$findMessage(MinecraftClient minecraft, double mouseX, double mouseY) {
        return ((BetterChat.MessageLookup) minecraft.inGameHud.getChatHud()).asia$findMessage(mouseX, mouseY);
    }
}
