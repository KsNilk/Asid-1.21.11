package dev.asia.client.hud;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.github.noamm9.nvgrenderer.nvg.Font;
import com.github.noamm9.nvgrenderer.nvg.NVG;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryStack;

import java.awt.Color;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;

final class PotionTextRenderer {
    private static final Font LATIN = new Font("assets/asia/font/sf_ui_display.ttf");
    private static final Font CJK = new Font("assets/asia/font/wqy_microhei.ttf");
    private static final Map<MetricsKey, Metrics> METRICS = new HashMap<>();
    private static long context;
    private static int latinFont;
    private static int cjkFont;

    record Metrics(float ascender, float lineHeight) {
    }

    private record MetricsKey(float size, boolean cjk) {
    }

    private PotionTextRenderer() {
    }

    static float width(String text, float size) {
        prepare(size);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            return NanoVG.nvgTextBounds(context, 0, 0, NvgText.INSTANCE.stripFormatting(text), stack.mallocFloat(4));
        }
    }

    static Metrics metrics(float size, boolean cjk) {
        prepare(size);
        return METRICS.computeIfAbsent(new MetricsKey(size, cjk), key -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                FloatBuffer ascent = stack.mallocFloat(1);
                FloatBuffer descent = stack.mallocFloat(1);
                FloatBuffer height = stack.mallocFloat(1);
                NanoVG.nvgTextMetrics(context, ascent, descent, height);
                float ascender = ascent.get(0);
                float descender = descent.get(0);
                float lineHeight = height.get(0);
                if (cjk) {
                    NanoVG.nvgFontFaceId(context, cjkFont);
                    NanoVG.nvgTextMetrics(context, ascent, descent, height);
                    ascender = Math.max(ascender, ascent.get(0));
                    descender = Math.min(descender, descent.get(0));
                    lineHeight = Math.max(lineHeight, height.get(0));
                    NanoVG.nvgFontFaceId(context, latinFont);
                }
                return new Metrics(ascender, cjk ? Math.max(lineHeight, ascender - descender) : lineHeight);
            }
        });
    }

    static void draw(String text, float x, float baselineY, Color color, float size, NvgText.Align align) {
        String clean = NvgText.INSTANCE.stripFormatting(text);
        float textWidth = align == NvgText.Align.LEFT ? 0 : width(clean, size);
        float left = switch (align) {
            case LEFT -> x;
            case CENTER -> x - textWidth * 0.5F;
            case RIGHT -> x - textWidth;
        };
        prepare(size);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            NVGColor fill = NVGColor.malloc(stack);
            NanoVG.nvgRGBA((byte) color.getRed(), (byte) color.getGreen(), (byte) color.getBlue(), (byte) color.getAlpha(), fill);
            NanoVG.nvgFillColor(context, fill);
            NanoVG.nvgText(context, left, baselineY, clean);
        }
    }

    private static void prepare(float size) {
        long current = NVG.INSTANCE.getVg();
        if (context != current) {
            context = current;
            latinFont = NanoVG.nvgCreateFontMem(context, "asia_potions_latin", LATIN.getBuffer(), false);
            cjkFont = NanoVG.nvgCreateFontMem(context, "asia_potions_cjk", CJK.getBuffer(), false);
            if (latinFont < 0 || cjkFont < 0 || NanoVG.nvgAddFallbackFontId(context, latinFont, cjkFont) == 0) {
                throw new IllegalStateException("Could not initialize potion fonts");
            }
            METRICS.clear();
        }
        NanoVG.nvgFontSize(context, size);
        NanoVG.nvgFontFaceId(context, latinFont);
        NanoVG.nvgTextAlign(context, NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_BASELINE);
    }
}
