/*
 * Adapted from Chat Heads, Copyright (c) 2020 dzwdz.
 * This Source Code Form is subject to the Mozilla Public License, v. 2.0.
 * See ChatHeads-LICENSE.txt in the distributed resources.
 */
package dev.asia.client.mixin.chatheads;

import dev.asia.client.chatheads.ChatHeads;
import net.minecraft.text.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "net.minecraft.client.font.PlayerHeadGlyphs$HeadGlyph")
public abstract class PlayerHeadGlyphMixin {
    @Shadow
    public abstract Style style();

    @ModifyArg(method = "draw", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/font/PlayerHeadGlyphs$HeadGlyph;drawInternal(Lorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumer;IFFFFFIFFIIII)V", ordinal = 0), index = 3)
    private float asid$offsetHeadLeft(float original) {
        return original + asid$threeDeeAmount();
    }

    @ModifyArg(method = "draw", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/font/PlayerHeadGlyphs$HeadGlyph;drawInternal(Lorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumer;IFFFFFIFFIIII)V", ordinal = 0), index = 4)
    private float asid$offsetHeadRight(float original) {
        return original + asid$threeDeeAmount();
    }

    @ModifyArg(method = "draw", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/font/PlayerHeadGlyphs$HeadGlyph;drawInternal(Lorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumer;IFFFFFIFFIIII)V", ordinal = 1), index = 4)
    private float asid$scaleHatRight(float original) {
        return original + 2.0F * asid$threeDeeAmount();
    }

    @ModifyArg(method = "draw", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/font/PlayerHeadGlyphs$HeadGlyph;drawInternal(Lorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumer;IFFFFFIFFIIII)V", ordinal = 1), index = 5)
    private float asid$scaleHatTop(float original) {
        return original - asid$threeDeeAmount();
    }

    @ModifyArg(method = "draw", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/font/PlayerHeadGlyphs$HeadGlyph;drawInternal(Lorg/joml/Matrix4f;Lnet/minecraft/client/render/VertexConsumer;IFFFFFIFFIIII)V", ordinal = 1), index = 6)
    private float asid$scaleHatBottom(float original) {
        return original + asid$threeDeeAmount();
    }

    @Unique
    private float asid$threeDeeAmount() {
        return ChatHeads.isChatHead(style()) ? ChatHeads.threeDeeAmount() : 0.0F;
    }
}
