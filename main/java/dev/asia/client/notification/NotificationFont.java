package dev.asia.client.notification;

import dev.asia.client.nickname.Nickname;

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

final class NotificationFont {
    private final Glyph[] glyphs = new Glyph[256];
    private final FontMetrics metrics;
    private final FontMetrics fallbackMetrics;
    private final Map<Integer, UnicodeGlyph> unicodeGlyphs = new LinkedHashMap<>(16, 0.75F, true);
    private final BufferedImage atlas;
    private int image;

    NotificationFont() {
        Font font = loadFont();
        Canvas canvas = new Canvas();
        metrics = canvas.getFontMetrics(font);
        fallbackMetrics = canvas.getFontMetrics(new Font(Font.DIALOG, Font.PLAIN, 18));
        int x = 0;
        int y = 0;
        int rowHeight = 0;
        int width = 0;
        int height = 0;
        for (int i = 0; i < glyphs.length; i++) {
            int glyphWidth = metrics.charWidth((char) i);
            int glyphHeight = metrics.getHeight();
            if (i != 0 && i % 16 == 0) {
                x = 2;
                y += rowHeight + 2;
                rowHeight = 0;
            }
            rowHeight = Math.max(rowHeight, glyphHeight);
            glyphs[i] = new Glyph(x, y, glyphWidth, glyphHeight);
            x += glyphWidth + 2;
            width = Math.max(width, x + glyphWidth + 2);
            height = Math.max(height, y + glyphHeight + 2);
        }

        atlas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = atlas.createGraphics();
        try {
            graphics.setFont(font);
            int ascent = graphics.getFontMetrics(font).getAscent();
            graphics.setColor(Color.WHITE);
            graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_GASP);
            graphics.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
            for (int i = 0; i < glyphs.length; i++) {
                Glyph glyph = glyphs[i];
                graphics.drawString(String.valueOf((char) i), glyph.x, glyph.y + ascent);
            }
        } finally {
            graphics.dispose();
        }
    }

    int width(String text) {
        text = Nickname.mask(text);
        int width = 0;
        for (int i = 0; i < text.length();) {
            int character = text.codePointAt(i);
            width += character < glyphs.length ? glyphs[character].width : unicodeMetrics(character).charWidth(character);
            i += Character.charCount(character);
        }
        return width / 2;
    }

    void drawWithShadow(NotificationRenderer renderer, String text, float x, float y, Color color) {
        text = Nickname.mask(text);
        if (image == 0) image = renderer.createTexture(atlas, true);
        Color shadow = new Color(
            (color.getRed() & 0xFC) >> 2,
            (color.getGreen() & 0xFC) >> 2,
            (color.getBlue() & 0xFC) >> 2,
            color.getAlpha()
        );
        draw(renderer, text, x + 0.5F, y + 0.5F, shadow);
        draw(renderer, text, x, y, color);
    }

    private void draw(NotificationRenderer renderer, String text, float x, float y, Color color) {
        for (int i = 0; i < text.length();) {
            int character = text.codePointAt(i);
            i += Character.charCount(character);
            if (character >= glyphs.length) {
                UnicodeGlyph glyph = unicodeGlyph(renderer, character);
                renderer.image(glyph.image, glyph.width, glyph.height, 0, 0, glyph.width, glyph.height,
                    x, y + glyph.offsetY * 0.5F, glyph.width * 0.5F, glyph.height * 0.5F, color);
                x += glyph.advance * 0.5F;
                continue;
            }
            Glyph glyph = glyphs[character];
            if (glyph.width == 0) continue;
            renderer.image(image, atlas.getWidth(), atlas.getHeight(),
                glyph.x, glyph.y, glyph.width, glyph.height,
                x, y, glyph.width * 0.5F, glyph.height * 0.5F, color);
            x += glyph.width * 0.5F;
        }
    }

    private FontMetrics unicodeMetrics(int character) {
        return metrics.getFont().canDisplay(character) ? metrics : fallbackMetrics;
    }

    private UnicodeGlyph unicodeGlyph(NotificationRenderer renderer, int character) {
        UnicodeGlyph cached = unicodeGlyphs.get(character);
        if (cached != null) return cached;
        FontMetrics selected = unicodeMetrics(character);
        int advance = selected.charWidth(character);
        int width = Math.max(1, advance + 2);
        int baseline = Math.max(metrics.getAscent(), selected.getAscent());
        int height = baseline + Math.max(metrics.getDescent(), selected.getDescent())
            + Math.max(metrics.getLeading(), selected.getLeading());
        BufferedImage bitmap = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = bitmap.createGraphics();
        try {
            graphics.setFont(selected.getFont());
            graphics.setColor(Color.WHITE);
            graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_GASP);
            graphics.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
            graphics.drawString(new String(Character.toChars(character)), 0, baseline);
        } finally {
            graphics.dispose();
        }
        UnicodeGlyph glyph = new UnicodeGlyph(renderer.createTexture(bitmap, true), advance, width, height,
            metrics.getAscent() - baseline);
        if (unicodeGlyphs.size() >= 256) {
            int oldest = unicodeGlyphs.keySet().iterator().next();
            renderer.deleteTexture(unicodeGlyphs.remove(oldest).image);
        }
        unicodeGlyphs.put(character, glyph);
        return glyph;
    }

    private static Font loadFont() {
        try (InputStream input = NotificationFont.class.getResourceAsStream("/assets/asia/font/sf_ui_display.ttf")) {
            if (input == null) throw new IllegalStateException("Missing notification font");
            return Font.createFont(Font.TRUETYPE_FONT, input).deriveFont(18.0F);
        } catch (FontFormatException | IOException exception) {
            throw new IllegalStateException("Could not load notification font", exception);
        }
    }

    private record Glyph(int x, int y, int width, int height) {
    }

    private record UnicodeGlyph(int image, int advance, int width, int height, int offsetY) {
    }
}
