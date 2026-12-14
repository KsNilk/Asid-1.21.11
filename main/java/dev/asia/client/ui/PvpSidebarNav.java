package dev.asia.client.ui;

import com.github.noamm9.nvgrenderer.nvg.NVG;
import com.github.noamm9.nvgrenderer.nvg.enums.Gradient;
import dev.asia.client.module.ModuleCategory;
import org.lwjgl.BufferUtils;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryStack;

import java.awt.Color;
import java.io.IOException;
import java.nio.ByteBuffer;

final class PvpSidebarNav {
    static final float WIDTH = 138;
    static final float HEADER_HEIGHT = 46;
    static final float CONTENT_PAD = 12;
    static final float ITEM_LEFT = 8;
    static final float ITEM_WIDTH = WIDTH - ITEM_LEFT * 2;
    static final float ITEM_HEIGHT = 26;

    private static final Color LOGO_LEFT = new Color(0x432448);
    private static final Color LOGO_RIGHT = new Color(0x2C203D);
    private static final Color LOGO_GLOW = new Color(132, 53, 145, 89);
    private static final Color SIDEBAR_GLASS = new Color(0, 0, 0, 29);
    private static final Color SIDEBAR_SOLID = new Color(28, 28, 35);
    private static final Color DIVIDER = new Color(255, 255, 255, 26);
    private static long logoContext;
    private static int logoImage;

    private PvpSidebarNav() {
    }

    static float itemTop(float index) {
        return 54 + index * (ITEM_HEIGHT + 2);
    }

    static void draw(NVG nvg, float height, float radius, boolean glass) {
        Color color = glass ? SIDEBAR_GLASS : SIDEBAR_SOLID;
        long context = nvg.getVg();
        nvg.push();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            NVGColor fill = rgba(stack, color);
            NanoVG.nvgBeginPath(context);
            NanoVG.nvgRoundedRectVarying(context, 0.5F, 0.5F, WIDTH - 0.5F, height - 1,
                radius - 0.5F, 0, 0, radius - 0.5F);
            NanoVG.nvgFillColor(context, fill);
            NanoVG.nvgFill(context);
        } finally {
            nvg.pop();
        }
        fill(nvg, WIDTH - 0.5F, CONTENT_PAD, 0.5F, height - CONTENT_PAD * 2, DIVIDER, 0);
        glow(nvg, 14, 15, 16, 16, 5, 7, LOGO_GLOW);
        nvg.gradientRect(14, 15, 16, 16, LOGO_LEFT, LOGO_RIGHT, Gradient.LEFT_RIGHT, 5);
        nvg.gradientRect(14, 15, 16, 16, alpha(Color.WHITE, 0.22F), alpha(Color.WHITE, 0), Gradient.TOP_BOTTOM, 5);
        if (context != logoContext) {
            logoImage = loadLogo(context);
            logoContext = context;
        }
        if (logoImage > 0) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                NVGPaint logo = NanoVG.nvgImagePattern(context, 14, 15, 16, 16, 0, logoImage, 1, NVGPaint.malloc(stack));
                NanoVG.nvgBeginPath(context);
                NanoVG.nvgRoundedRect(context, 14, 15, 16, 16, 5);
                NanoVG.nvgFillPaint(context, logo);
                NanoVG.nvgFill(context);
            }
        }
    }

    private static int loadLogo(long context) {
        try (var input = PvpSidebarNav.class.getResourceAsStream("/" + AsidTitleScreen.LOGO_IMAGE)) {
            if (input == null) return 0;
            byte[] bytes = input.readAllBytes();
            ByteBuffer encoded = BufferUtils.createByteBuffer(bytes.length);
            encoded.put(bytes).flip();
            return NanoVG.nvgCreateImageMem(context, NanoVG.NVG_IMAGE_GENERATE_MIPMAPS, encoded);
        } catch (IOException e) {
            return 0;
        }
    }

    static void fill(NVG nvg, float x, float y, float width, float height, Color color, float radius) {
        long context = nvg.getVg();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            NanoVG.nvgBeginPath(context);
            NanoVG.nvgRoundedRect(context, x, y, width, height, radius);
            NanoVG.nvgFillColor(context, rgba(stack, color));
            NanoVG.nvgFill(context);
        }
    }

    static void searchPill(NVG nvg, float x, float y, float width, float height, Color well, Color rim) {
        long context = nvg.getVg();
        float radius = height * 0.5F;
        float rimOpacity = rim.getAlpha() / 255F;
        float opacity = rimOpacity + well.getAlpha() / 255F * (1 - rimOpacity);
        float tint = opacity == 0 ? 0 : rimOpacity / opacity;
        Color edge = new Color(channel(well.getRed(), rim.getRed(), tint),
            channel(well.getGreen(), rim.getGreen(), tint), channel(well.getBlue(), rim.getBlue(), tint),
            Math.round(opacity * 255));
        try (MemoryStack stack = MemoryStack.stackPush()) {
            NVGPaint paint = NanoVG.nvgBoxGradient(context, x + 1, y + 1, width - 2, height - 2,
                radius - 1, 2, rgba(stack, well), rgba(stack, edge), NVGPaint.malloc(stack));
            NanoVG.nvgBeginPath(context);
            NanoVG.nvgRoundedRect(context, x, y, width, height, radius);
            NanoVG.nvgFillPaint(context, paint);
            NanoVG.nvgFill(context);
        }
    }

    static void checkerTiles(NVG nvg, float x, float y, float width, float height, float radius, Color dark) {
        if (width <= 0 || height <= 0) return;
        // NanoVG limits each corner radius to half the tile's shorter side.
        float minTile = Math.max(7, radius * 2);
        int columns = Math.max(1, (int) (width / minTile));
        int rows = Math.max(1, (int) (height / minTile));
        float tileWidth = width / columns, tileHeight = height / rows;
        long context = nvg.getVg();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            NanoVG.nvgBeginPath(context);
            for (int row = 0; row < rows; row++) {
                for (int col = 1 - row % 2; col < columns; col += 2) {
                    boolean left = col == 0, right = col == columns - 1;
                    boolean top = row == 0, bottom = row == rows - 1;
                    NanoVG.nvgRoundedRectVarying(context, x + col * tileWidth, y + row * tileHeight,
                        tileWidth, tileHeight, top && left ? radius : 0, top && right ? radius : 0,
                        bottom && right ? radius : 0, bottom && left ? radius : 0);
                }
            }
            NanoVG.nvgFillColor(context, rgba(stack, dark));
            NanoVG.nvgFill(context);
        }
    }

    static void selection(NVG nvg, float animatedIndex, float opacity, Color accent) {
        if (opacity <= 0.01F) return;
        float top = itemTop(animatedIndex);
        fill(nvg, ITEM_LEFT, top, ITEM_WIDTH, ITEM_HEIGHT, alpha(accent, 0.14F * opacity), 8);
        cardBorder(nvg, ITEM_LEFT, top, ITEM_WIDTH, ITEM_HEIGHT, 8, 0.6F,
            alpha(accent, 0.30F * opacity), alpha(accent, 0.10F * opacity), false);
        glow(nvg, ITEM_LEFT, top + 7, 2.5F, ITEM_HEIGHT - 14, 1.25F, 5, alpha(accent, 0.55F * opacity));
        fill(nvg, ITEM_LEFT, top + 7, 2.5F, ITEM_HEIGHT - 14, alpha(accent, opacity), 1.25F);
    }

    static void cardBorder(NVG nvg, float x, float y, float w, float h, float radius, float stroke,
                           Color start, Color end, boolean horizontal) {
        long context = nvg.getVg();
        float inset = stroke * 0.5F;
        nvg.push();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            NVGPaint outline = NanoVG.nvgLinearGradient(context, x, y, horizontal ? x + w : x,
                horizontal ? y : y + h, rgba(stack, start), rgba(stack, end),
                NVGPaint.malloc(stack));
            NanoVG.nvgBeginPath(context);
            NanoVG.nvgRoundedRect(context, x + inset, y + inset, w - stroke, h - stroke, Math.max(0, radius - inset));
            NanoVG.nvgStrokeWidth(context, stroke);
            NanoVG.nvgStrokePaint(context, outline);
            NanoVG.nvgStroke(context);
        } finally {
            nvg.pop();
        }
    }

    static void cardSpotlight(NVG nvg, float x, float y, float w, float h, float radius,
                              float mouseX, float mouseY, float feather, Color core) {
        long context = nvg.getVg();
        nvg.push();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            NVGPaint spotlight = NanoVG.nvgRadialGradient(context, mouseX, mouseY, 0, feather,
                rgba(stack, core), rgba(stack, alpha(core, 0)), NVGPaint.malloc(stack));
            NanoVG.nvgBeginPath(context);
            NanoVG.nvgRoundedRect(context, x, y, w, h, radius);
            NanoVG.nvgFillPaint(context, spotlight);
            NanoVG.nvgFill(context);
        } finally {
            nvg.pop();
        }
    }

    static void item(NVG nvg, ModuleCategory category, int index, boolean selected, float hover,
                     Color accent, Color muted, Color text) {
        float top = itemTop(index);
        if (!selected && hover > 0.01F) {
            fill(nvg, ITEM_LEFT, top, ITEM_WIDTH, ITEM_HEIGHT, alpha(Color.WHITE, 0.05F * hover), 8);
        }
        Color tint = selected ? accent : interpolate(muted, text, hover);
        float centerX = ITEM_LEFT + 17;
        float centerY = top + ITEM_HEIGHT / 2;
        if (category == null) {
            cardBorder(nvg, centerX - 2.6F, centerY - 4.4F, 7, 7.6F, 1.6F, 1, tint, tint, false);
            fill(nvg, centerX - 4.6F, centerY - 2.4F, 7, 7.6F, tint, 1.6F);
            return;
        }
        switch (category) {
            case COMBAT -> {
                nvg.line(centerX - 4, centerY + 4, centerX + 4, centerY - 4, 1.2F, tint);
                nvg.line(centerX - 3.4F, centerY - 0.2F, centerX + 0.2F, centerY + 3.4F, 1.2F, tint);
            }
            case MOVEMENT -> {
                long context = nvg.getVg();
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    NanoVG.nvgBeginPath(context);
                    for (int i = 0; i < 2; i++) {
                        float left = centerX - 4 + 4.5F * i;
                        NanoVG.nvgMoveTo(context, left, centerY - 3);
                        NanoVG.nvgLineTo(context, left + 3, centerY);
                        NanoVG.nvgLineTo(context, left, centerY + 3);
                    }
                    NanoVG.nvgStrokeWidth(context, 1.2F);
                    NanoVG.nvgStrokeColor(context, rgba(stack, tint));
                    NanoVG.nvgStroke(context);
                }
            }
            case VISUALS -> {
                cardBorder(nvg, centerX - 5, centerY - 3, 10, 6, 3, 1, tint, tint, false);
                nvg.circle(centerX, centerY, 1.3F, tint);
            }
            case PLAYER -> {
                nvg.circle(centerX, centerY - 2.6F, 1.9F, tint);
                long context = nvg.getVg();
                nvg.push();
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    NanoVG.nvgBeginPath(context);
                    NanoVG.nvgRoundedRectVarying(context, centerX - 3.6F, centerY + 0.5F, 7.2F, 3.8F, 3.6F, 3.6F, 1, 1);
                    NanoVG.nvgFillColor(context, rgba(stack, tint));
                    NanoVG.nvgFill(context);
                } finally {
                    nvg.pop();
                }
            }
            case OTHER -> {
                for (int row = 0; row < 2; row++) {
                    for (int column = 0; column < 2; column++) {
                        fill(nvg, centerX - 3.7F + column * 4.4F, centerY - 3.7F + row * 4.4F, 3, 3, tint, 1);
                    }
                }
            }
        }
    }

    static void glow(NVG nvg, float x, float y, float width, float height, float radius, float spread, Color color) {
        softShape(nvg, x, y, width, height, radius, spread, color, NanoVG.NVG_LIGHTER);
    }

    static void switchShadow(NVG nvg, float centerX, float centerY) {
        softShape(nvg, centerX - 4.1F, centerY - 4.1F, 8.2F, 8.2F, 4.1F, 2.5F,
            new Color(0, 0, 0, 80), NanoVG.NVG_SOURCE_OVER);
    }

    private static void softShape(NVG nvg, float x, float y, float width, float height, float radius, float spread,
                                  Color color, int composite) {
        long context = nvg.getVg();
        nvg.push();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            NVGPaint paint = NanoVG.nvgBoxGradient(context, x, y, width, height, radius, spread * 2,
                rgba(stack, color), rgba(stack, alpha(color, 0)), NVGPaint.malloc(stack));
            NanoVG.nvgGlobalCompositeOperation(context, composite);
            NanoVG.nvgBeginPath(context);
            NanoVG.nvgRect(context, x - spread, y - spread, width + spread * 2, height + spread * 2);
            NanoVG.nvgFillPaint(context, paint);
            NanoVG.nvgFill(context);
        } finally {
            nvg.pop();
        }
    }

    private static NVGColor rgba(MemoryStack stack, Color color) {
        return NanoVG.nvgRGBA((byte) color.getRed(), (byte) color.getGreen(), (byte) color.getBlue(),
            (byte) color.getAlpha(), NVGColor.malloc(stack));
    }

    private static Color alpha(Color color, float opacity) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.round(color.getAlpha() * Math.clamp(opacity, 0, 1)));
    }

    private static Color interpolate(Color from, Color to, float amount) {
        amount = Math.clamp(amount, 0, 1);
        return new Color(channel(from.getRed(), to.getRed(), amount), channel(from.getGreen(), to.getGreen(), amount),
            channel(from.getBlue(), to.getBlue(), amount), channel(from.getAlpha(), to.getAlpha(), amount));
    }

    private static int channel(int from, int to, float amount) {
        return Math.round(from + (to - from) * amount);
    }
}
