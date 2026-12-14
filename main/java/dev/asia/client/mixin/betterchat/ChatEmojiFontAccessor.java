package dev.asia.client.mixin.betterchat;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.font.GlyphProvider;
import net.minecraft.text.StyleSpriteSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(TextRenderer.class)
public interface ChatEmojiFontAccessor {
    @Invoker("getGlyphs")
    GlyphProvider asid$glyphSource(StyleSpriteSource description);
}
