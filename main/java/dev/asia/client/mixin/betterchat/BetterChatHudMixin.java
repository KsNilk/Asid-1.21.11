package dev.asia.client.mixin.betterchat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.asia.client.betterchat.BetterChat;
import dev.asia.client.betterchat.ChatMessageText;
import dev.asia.client.betterchat.ChatStack;
import dev.asia.client.hud.AsiaHud;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.text.Text;
import net.minecraft.util.collection.ArrayListDeque;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Consumer;

@Mixin(ChatHud.class)
public abstract class BetterChatHudMixin implements BetterChat.MessageLookup {
    @Unique private static final String ASID_RENDER = "render(Lnet/minecraft/client/gui/hud/ChatHud$Backend;IIZ)V";
    @Unique private static final String ASID_ADD_MESSAGE = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V";
    @Unique private static final int ASID_CHAT_HISTORY_LIMIT = 8192;

    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private List<ChatHudLine.Visible> visibleMessages;
    @Shadow @Final private List<ChatHudLine> messages;
    @Shadow @Final private ArrayListDeque<String> messageHistory;
    @Shadow @Final private List<?> removalQueue;
    @Shadow private int scrolledLines;
    @Shadow public abstract void reset();
    @Shadow public abstract void resetScroll();
    @Shadow public abstract int getVisibleLineCount();
    @Shadow private int getWidth() { throw new AssertionError(); }
    @Shadow private double getChatScale() { throw new AssertionError(); }

    @Unique private int asid$appliedWidth;
    @Unique private double asid$appliedScale;
    @Unique private long asid$animationStarted;
    @Unique private int asid$animatedLines;
    @Unique private float asid$animationProgress = 1.0F;
    @Unique private final ChatStack asid$stack = new ChatStack();
    @Unique private int asid$settingsHash;
    @Unique private boolean asid$refreshing;

    @Inject(method = {ASID_RENDER, ASID_ADD_MESSAGE}, at = @At("HEAD"))
    private void asid$syncChatLayout(CallbackInfo ci) {
        boolean customLayout = BetterChat.hasCustomLayout();
        int width = customLayout ? BetterChat.width() : 0;
        double scale = customLayout ? BetterChat.scale() : 0.0;
        int settings = BetterChat.displaySettingsHash();
        if (width == asid$appliedWidth && scale == asid$appliedScale && settings == asid$settingsHash) return;
        asid$settingsHash = settings;
        asid$appliedWidth = width;
        asid$appliedScale = scale;
        asid$animationStarted = 0L;
        int limit = BetterChat.unlimitedHistory() ? ASID_CHAT_HISTORY_LIMIT : 100;
        if (messages.size() > limit) messages.subList(limit, messages.size()).clear();
        while (messageHistory.size() > limit) messageHistory.removeFirst();
        reset();
    }

    @WrapMethod(method = "refresh")
    private void asid$rebuildChatStacks(Operation<Void> original) {
        asid$stack.clear();
        asid$refreshing = true;
        try {
            original.call();
        } finally {
            asid$refreshing = false;
        }
    }

    @WrapMethod(method = "addVisibleMessage")
    private void asid$processChatMessage(ChatHudLine message, Operation<Void> original) {
        ChatStack.MessageData data = ChatStack.data(message);
        Text content = ChatMessageText.filter(message.content(), data.asia$source(), data.asia$sender());
        ChatStack.Entry previous = asid$stack.add(message, content);
        if (content == null) return;
        if (previous != null) {
            for (int index = 0; index < visibleMessages.size(); index++) {
                if (ChatStack.visible(visibleMessages.get(index)).asia$parent() != previous.message()) continue;
                int end = index + 1;
                while (end < visibleMessages.size()
                    && ChatStack.visible(visibleMessages.get(end)).asia$parent() == previous.message()) end++;
                scrolledLines -= Math.max(0, Math.min(scrolledLines, end) - index);
                visibleMessages.subList(index, end).clear();
                break;
            }
        }
        if (!asid$refreshing) ChatMessageText.ping(content, data.asia$source(), data.asia$sender());
        original.call(message);
        if (!asid$refreshing && BetterChat.smoothAnimation() && scrolledLines == 0 && !visibleMessages.isEmpty()
            && ChatStack.visible(visibleMessages.getFirst()).asia$parent() == message) {
            asid$animatedLines = 1;
            while (asid$animatedLines < visibleMessages.size()
                && ChatStack.visible(visibleMessages.get(asid$animatedLines)).asia$parent() == message) asid$animatedLines++;
            asid$animationStarted = System.nanoTime();
        }
    }

    @ModifyExpressionValue(method = "addVisibleMessage", at = @At(value = "NEW",
        target = "(ILnet/minecraft/text/OrderedText;Lnet/minecraft/client/gui/hud/MessageIndicator;Z)Lnet/minecraft/client/gui/hud/ChatHudLine$Visible;"))
    private ChatHudLine.Visible asid$trackFullMessage(ChatHudLine.Visible visible, @Local(argsOnly = true) ChatHudLine parent) {
        ChatStack.visible(visible).asia$setParent(parent);
        return visible;
    }

    @ModifyExpressionValue(method = {"addVisibleMessage", "addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V", "addToMessageHistory"},
        at = @At(value = "CONSTANT", args = "intValue=100"))
    private int asid$allowMoreHistory(int vanillaLimit) {
        return BetterChat.unlimitedHistory() ? ASID_CHAT_HISTORY_LIMIT : vanillaLimit;
    }

    @Inject(method = ASID_RENDER, at = @At("HEAD"), cancellable = true)
    private void asid$hideChat(CallbackInfo ci) {
        if (BetterChat.hideChat()) ci.cancel();
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;IIIZZ)V",
        at = @At("HEAD"), cancellable = true)
    private void asid$hideChatBehindEditor(CallbackInfo ci) {
        if (AsiaHud.isEditorMode()) ci.cancel();
    }

    @Inject(method = "getWidth()I", at = @At("HEAD"), cancellable = true)
    private void asid$setChatWidth(CallbackInfoReturnable<Integer> cir) {
        if (BetterChat.hasCustomLayout()) cir.setReturnValue(BetterChat.width());
    }

    @Inject(method = "getChatScale", at = @At("HEAD"), cancellable = true)
    private void asid$setChatScale(CallbackInfoReturnable<Double> cir) {
        if (BetterChat.hasCustomLayout()) cir.setReturnValue(BetterChat.scale());
    }

    @Inject(method = "getVisibleLineCount", at = @At("RETURN"), cancellable = true)
    private void asid$fitChatAboveBottom(CallbackInfoReturnable<Integer> cir) {
        if (!BetterChat.hasCustomLayout()) return;
        int bottom = BetterChat.bottom(client.getWindow().getScaledHeight());
        int lines = (int) (bottom / (BetterChat.scale() * BetterChat.lineHeight()));
        if (lines < cir.getReturnValueI()) cir.setReturnValue(lines);
    }

    @WrapMethod(method = "clear")
    private void asid$clearChat(boolean history, Operation<Void> original) {
        if (history && BetterChat.keepChat()) {
            client.getMessageHandler().processAll();
            removalQueue.clear();
            resetScroll();
        } else {
            original.call(history);
        }
        asid$animationStarted = 0L;
        asid$stack.clear();
    }

    @Inject(method = "scroll", at = @At("RETURN"))
    private void asid$stopAnimationWhenScrolled(CallbackInfo ci) {
        if (scrolledLines > 0) asid$animationStarted = 0L;
    }

    @ModifyArg(method = ASID_RENDER, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/hud/ChatHud$Backend;updatePose(Ljava/util/function/Consumer;)V"))
    private Consumer<Matrix3x2f> asid$moveChat(Consumer<Matrix3x2f> vanilla,
                                               @Local(argsOnly = true, ordinal = 0) int windowHeight) {
        asid$animationProgress = 1.0F;
        if (!BetterChat.hasCustomLayout()) return vanilla;

        float scale = (float) BetterChat.scale();
        float vanillaBottom = MathHelper.floor((windowHeight - BetterChat.BOTTOM_MARGIN) / scale) * scale;
        float x = BetterChat.left(client.getWindow().getScaledWidth());
        float distance = asid$animationDistance();
        asid$animationProgress = 1.0F - distance;
        if (distance == 0.0F) asid$animationStarted = 0L;

        float offsetY = BetterChat.bottom(windowHeight) - vanillaBottom + distance * BetterChat.lineHeight() * scale;
        return pose -> {
            pose.translate(x, offsetY);
            vanilla.accept(pose);
        };
    }

    @ModifyExpressionValue(method = "forEachVisibleLine", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/hud/ChatHud$OpacityRule;calculate(Lnet/minecraft/client/gui/hud/ChatHudLine$Visible;)F"))
    private float asid$fadeNewestLines(float opacity, @Local(ordinal = 2) int lineIndex) {
        return lineIndex < asid$animatedLines ? opacity * asid$animationProgress : opacity;
    }

    @ModifyExpressionValue(method = ASID_RENDER, at = @At(value = "INVOKE", target = "Ljava/lang/Double;floatValue()F"),
        slice = @Slice(from = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/option/GameOptions;getTextBackgroundOpacity()Lnet/minecraft/client/option/SimpleOption;")))
    private float asid$setChatBackgroundOpacity(float opacity) {
        return BetterChat.backgroundOpacity(opacity);
    }

    @Override
    public ChatHudLine asia$findMessage(double mouseX, double mouseY) {
        if (BetterChat.hideChat() || AsiaHud.isEditorMode()) return null;
        double scale = getChatScale();
        int screenHeight = client.getWindow().getScaledHeight();
        double bottom = BetterChat.hasCustomLayout() ? BetterChat.bottom(screenHeight)
            + asid$animationDistance() * BetterChat.lineHeight() * scale
            : MathHelper.floor((screenHeight - BetterChat.BOTTOM_MARGIN) / scale) * scale;
        int left = BetterChat.hasCustomLayout() ? BetterChat.left(client.getWindow().getScaledWidth()) : 0;
        double x = (mouseX - left) / scale;
        int lineIndex = MathHelper.ceil((bottom - mouseY) / (BetterChat.lineHeight() * scale)) - 1;
        if (x < 0 || x > MathHelper.ceil(getWidth() / scale) + BetterChat.PADDING * 3
            || lineIndex < 0 || lineIndex >= getVisibleLineCount()) return null;
        int index = lineIndex + scrolledLines;
        return index < visibleMessages.size() ? ChatStack.visible(visibleMessages.get(index)).asia$parent() : null;
    }

    @Unique
    private float asid$animationDistance() {
        if (asid$animationStarted == 0L || !BetterChat.smoothAnimation()) return 0.0F;
        float elapsed = (System.nanoTime() - asid$animationStarted) / (float) BetterChat.animationNanos();
        float remaining = Math.max(0.0F, 1.0F - elapsed);
        return remaining * remaining * remaining * remaining;
    }
}
