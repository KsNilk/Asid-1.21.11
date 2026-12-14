package dev.asia.client.mixin.hitcolor;

import dev.asia.client.hitcolor.OverlayModifier;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(OverlayTexture.class)
public abstract class DamageOverlayTextureMixin implements OverlayModifier {
    @Shadow @Final private NativeImageBackedTexture texture;
    @Unique private int[] asid$originalDamagePixels;
    @Unique private int[] asid$writtenDamagePixels;

    @Override
    public void asid$setDamageColors(int[] colors, boolean fade) {
        NativeImage image = texture.getImage();
        if (image == null) return;
        int width = image.getWidth();
        int rows = image.getHeight() / 2;
        boolean owned = asid$writtenDamagePixels != null;
        if (!owned) {
            asid$originalDamagePixels = new int[width * rows];
            asid$writtenDamagePixels = new int[width * rows];
        }
        for (int x = 0; x < width; x++) {
            int color = colors[Math.min(x, colors.length - 1)];
            for (int y = 0; y < rows; y++) {
                float opacity = fade ? 1.0F - y / 7.0F : 1.0F;
                int alpha = 255 - (int) ((color >>> 24) * opacity);
                int packed = alpha << 24 | color & 0x00FFFFFF;
                int index = y * width + x;
                int current = image.getColorArgb(x, y);
                asid$originalDamagePixels[index] = owned
                    ? asid$mergeDamagePixel(current, asid$writtenDamagePixels[index], asid$originalDamagePixels[index])
                    : current;
                image.setColorArgb(x, y, packed);
                asid$writtenDamagePixels[index] = packed;
            }
        }
        texture.upload();
    }

    @Override
    public void asid$restoreDamageColors() {
        if (asid$writtenDamagePixels == null) return;
        NativeImage image = texture.getImage();
        if (image == null) return;
        int width = image.getWidth();
        for (int y = 0; y < image.getHeight() / 2; y++) {
            for (int x = 0; x < width; x++) {
                int index = y * width + x;
                image.setColorArgb(x, y, asid$mergeDamagePixel(image.getColorArgb(x, y),
                    asid$writtenDamagePixels[index], asid$originalDamagePixels[index]));
            }
        }
        asid$originalDamagePixels = null;
        asid$writtenDamagePixels = null;
        texture.upload();
    }

    @Unique
    private static int asid$mergeDamagePixel(int current, int written, int original) {
        // Keep changes made by another renderer while restoring only the channels we still own.
        if (((current ^ written) & 0x00FFFFFF) != 0) return current;
        int alpha = (current & 0xFF000000) == (written & 0xFF000000) ? original : current;
        return original & 0x00FFFFFF | alpha & 0xFF000000;
    }
}
