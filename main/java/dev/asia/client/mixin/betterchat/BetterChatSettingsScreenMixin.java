package dev.asia.client.mixin.betterchat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.asia.client.betterchat.BetterChat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.util.StringHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ChatScreen.class)
public abstract class BetterChatSettingsScreenMixin {
    @Unique
    private static int asia$chatLength(String message) {
        if (!BetterChat.enabled()) return 256;
        MinecraftClient client = MinecraftClient.getInstance();
        var connection = client.getNetworkHandler();
        var server = client.getServer();
        if (BetterChat.longSingleplayer() && connection != null && connection.getConnection().isLocal()
            && server != null && !server.isRemote() && !message.startsWith("/")) return 10_000;
        var data = client.getCurrentServerEntry();
        if (data != null && !BetterChat.modernHypixelLength()) {
            String address = data.address.toLowerCase(java.util.Locale.ROOT);
            int port = address.indexOf(':');
            if (port >= 0) address = address.substring(0, port);
            if (address.endsWith(".")) address = address.substring(0, address.length() - 1);
            if (address.equals("hypixel.net") || address.endsWith(".hypixel.net")) return 100;
        }
        return 256;
    }

    @ModifyArg(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/widget/TextFieldWidget;setMaxLength(I)V"))
    private int asia$inputLength(int length) {
        return BetterChat.enabled() ? asia$chatLength("") : length;
    }

    @WrapOperation(method = "normalize", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/util/StringHelper;truncateChat(Ljava/lang/String;)Ljava/lang/String;"))
    private String asia$limitOutgoingMessage(String message, Operation<String> vanilla) {
        if (!BetterChat.enabled()) return vanilla.call(message);
        return StringHelper.truncate(message, asia$chatLength(message), false);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"), index = 4)
    private int asia$inputBackground(int color) {
        return BetterChat.inputBackground(color);
    }
}
