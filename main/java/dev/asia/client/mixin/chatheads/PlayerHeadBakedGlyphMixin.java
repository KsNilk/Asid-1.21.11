/*
 * Adapted from Chat Heads, Copyright (c) 2020 dzwdz.
 * This Source Code Form is subject to the Mozilla Public License, v. 2.0.
 * See ChatHeads-LICENSE.txt in the distributed resources.
 */
package dev.asia.client.mixin.chatheads;

import com.llamalad7.mixinextras.sugar.Local;
import dev.asia.client.chatheads.ChatHeads;
import net.minecraft.text.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "net.minecraft.client.font.PlayerHeadGlyphs$1$1")
public abstract class PlayerHeadBakedGlyphMixin {
    @ModifyArg(method = "create", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/font/PlayerHeadGlyphs$HeadGlyph;<init>(Ljava/util/function/Supplier;ZFFIIFLnet/minecraft/text/Style;)V"), index = 3)
    private float asid$alignHeadWithoutShadow(float original, @Local(argsOnly = true) Style style) {
        return ChatHeads.isChatHead(style) && !ChatHeads.shadow() ? original + 1.0F : original;
    }

    @ModifyArg(method = "create", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/font/PlayerHeadGlyphs$HeadGlyph;<init>(Ljava/util/function/Supplier;ZFFIIFLnet/minecraft/text/Style;)V"), index = 5)
    private int asid$disableShadow(int original, @Local(argsOnly = true) Style style) {
        return ChatHeads.isChatHead(style) && !ChatHeads.shadow() ? 0 : original;
    }
}
