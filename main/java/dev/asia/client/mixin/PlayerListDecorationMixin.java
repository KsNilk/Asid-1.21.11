package dev.asia.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerListHud.class)
public class PlayerListDecorationMixin {
    @Unique
    private static final Identifier ASIA_LOGO = Identifier.of("asia", "textures/client/logo.png");

    @Unique
    private static final StyleSpriteSource.Font ASIA_LOGO_FONT =
        new StyleSpriteSource.Font(Identifier.of("asia", "client_logo"));

    @ModifyReturnValue(method = "getPlayerName", at = @At("RETURN"), order = 1100)
    private Text asia$appendClientLogo(Text original, PlayerListEntry entry) {
        if (!asia$isLocalPlayer(entry)) return original;
        Text logo = Text.literal("\ue000").setStyle(Style.EMPTY.withFont(ASIA_LOGO_FONT)
            .withColor(0xFFFFFF).withBold(false).withItalic(false));
        return Text.empty().append(original).append(logo);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/DrawContext;drawTextWithShadow(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;III)V"))
    private void asia$drawClientLogo(DrawContext context, TextRenderer textRenderer, Text name,
                                     int x, int y, int color, Operation<Void> original,
                                     @Local PlayerListEntry entry) {
        if (asia$isLocalPlayer(entry) && name.getString().endsWith("\ue000")) {
            int logoX = x + textRenderer.getWidth(name) - 12 + 1;
            context.drawTexture(RenderPipelines.GUI_TEXTURED, ASIA_LOGO,
                logoX, y, 68.0F, 77.0F, 9, 8, 376, 339, 512, 512, color);
        }
        original.call(context, textRenderer, name, x, y, color);
    }

    @Unique
    private static boolean asia$isLocalPlayer(PlayerListEntry entry) {
        var player = MinecraftClient.getInstance().player;
        return player != null && player.getUuid().equals(entry.getProfile().id());
    }
}
