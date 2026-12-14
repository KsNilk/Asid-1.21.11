package dev.asia.client.render;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.github.noamm9.nvgrenderer.nvg.Font;
import com.github.noamm9.nvgrenderer.nvg.NVG;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryStack;

import java.awt.Color;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;

public final class AsiaTextRenderer {
    private static final String METRICS_PROBE = "Ag";
    private static final Map<MetricsKey, Metrics> METRICS = new HashMap<>();

    private AsiaTextRenderer() {
    }

    public static float width(String text, float size, Font font) {
        return NvgText.INSTANCE.width(text, size, font);
    }

    public static void draw(
        String text,
        float x,
        float baselineY,
        Color color,
        float size,
        Font font,
        NvgText.Align align,
        boolean shadow
    ) {
        NvgText.INSTANCE.draw(text, x, baselineY, color, size, font, align, shadow);
    }

    public static void drawCentered(
        String text,
        float x,
        float centerY,
        Color color,
        float size,
        Font font,
        NvgText.Align align,
        boolean shadow
    ) {
        draw(text, x, baselineForCenter(centerY, size, font), color, size, font, align, shadow);
    }

    public static void drawRow(
        String text,
        float x,
        float rowY,
        float rowHeight,
        Color color,
        float size,
        Font font,
        NvgText.Align align,
        boolean shadow
    ) {
        drawCentered(text, x, rowY + rowHeight * 0.5F, color, size, font, align, shadow);
    }

    public static float baselineForCenter(float centerY, float size, Font font) {
        Metrics metrics = metrics(size, font);
        return centerY + (metrics.ascender + metrics.descender) * 0.5F;
    }

    public static float ascender(float size, Font font) {
        return metrics(size, font).ascender();
    }

    public static float lineHeight(float size, Font font) {
        return metrics(size, font).lineHeight();
    }

    private static Metrics metrics(float size, Font font) {
        MetricsKey key = new MetricsKey(font.getLocation(), size);
        return METRICS.computeIfAbsent(key, ignored -> measure(size, font));
    }

    private static Metrics measure(float size, Font font) {
        float fallbackAscender = size * 0.78F;
        float fallbackDescender = -size * 0.22F;

        if (width(METRICS_PROBE, size, font) <= 0.0F) {
            return new Metrics(fallbackAscender, fallbackDescender, size);
        }
        long context = NVG.INSTANCE.getVg();

        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer ascender = stack.mallocFloat(1);
            FloatBuffer descender = stack.mallocFloat(1);
            FloatBuffer lineHeight = stack.mallocFloat(1);
            NanoVG.nvgTextMetrics(context, ascender, descender, lineHeight);

            float ascent = ascender.get(0);
            float descent = descender.get(0);
            float line = lineHeight.get(0);
            if (!Float.isFinite(ascent)
                || !Float.isFinite(descent)
                || !Float.isFinite(line)
                || ascent <= 0.0F
                || descent >= 0.0F
                || line <= 0.0F) {
                return new Metrics(fallbackAscender, fallbackDescender, size);
            }
            return new Metrics(ascent, descent, line);
        }
    }

    private record Metrics(float ascender, float descender, float lineHeight) {
    }

    private record MetricsKey(String font, float size) {
    }
}
