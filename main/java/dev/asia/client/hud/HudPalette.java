package dev.asia.client.hud;

import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;

import java.awt.Color;

public final class HudPalette {
    private static final String GROUP = "Palette...";
    private static final int DEFAULT_ACCENT = 0xFF6F247F;

    private enum Mode {
        RAINBOW, CHROMA, ASTOLFO, CUSTOM1, CUSTOM12, CUSTOM123
    }

    private final Mode mode;
    private final long now;
    private final long period;
    private final float saturation;
    private final float brightness;
    private final Color first;
    private final Color second;
    private final Color third;

    private HudPalette(Mode mode, long now, long period, float saturation, float brightness,
                       Color first, Color second, Color third) {
        this.mode = mode;
        this.now = now;
        this.period = period;
        this.saturation = saturation;
        this.brightness = brightness;
        this.first = first;
        this.second = second;
        this.third = third;
    }

    public static HudPalette from(ClientModule hud, long now) {
        ClientSetting modeSetting = setting(hud, "Color Mode");
        Mode mode = modeSetting == null ? Mode.CUSTOM1 : Mode.valueOf(modeSetting.option());
        double speed = Math.clamp(number(hud, "Color Speed", .9), .5, 1.5);
        long period = (long) (3000 / Math.pow(speed, 3));
        float saturation = Math.clamp((float) number(hud, "Saturation", 50) / 100, 0, 1);
        float brightness = Math.clamp((float) number(hud, "Brightness", 100) / 100, 0, 1);
        return new HudPalette(mode, now, period, saturation, brightness,
            color(hud, "Accent", DEFAULT_ACCENT), color(hud, "Accent 2", Color.WHITE.getRGB()),
            color(hud, "Accent 3", Color.WHITE.getRGB()));
    }

    public boolean isStatic() {
        return mode == Mode.CUSTOM1;
    }

    public Color color(int offset) {
        return switch (mode) {
            case RAINBOW -> Color.getHSBColor(phase(now, offset), saturation, brightness);
            case CHROMA -> Color.getHSBColor(phase(now / 3, 0), saturation, brightness);
            case ASTOLFO -> {
                float hue = phase(now, offset) % 1;
                yield Color.getHSBColor(hue < .5F ? 1 - hue : hue, saturation, brightness);
            }
            case CUSTOM1 -> adjust(first);
            case CUSTOM12 -> adjust(mix(first, second, triangle(offset)));
            case CUSTOM123 -> {
                float fraction = triangle(offset);
                yield adjust(fraction <= .5F ? mix(first, second, fraction * 2) : mix(second, third, fraction * 2 - 1));
            }
        };
    }

    private float phase(long time, int offset) {
        return 1 - Math.abs(time - offset * 300L) % period / (float) period;
    }

    private float triangle(int offset) {
        float phase = phase(now, offset);
        return 2 * Math.min(phase, 1 - phase);
    }

    private Color adjust(Color color) {
        if (saturation == 1 && brightness == 1) return color;
        float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
        int rgb = Color.HSBtoRGB(hsb[0], hsb[1] * saturation, hsb[2] * brightness);
        return new Color((rgb & 0xFFFFFF) | color.getAlpha() << 24, true);
    }

    private static Color mix(Color from, Color to, float fraction) {
        return new Color((int) (from.getRed() + fraction * (to.getRed() - from.getRed())),
            (int) (from.getGreen() + fraction * (to.getGreen() - from.getGreen())),
            (int) (from.getBlue() + fraction * (to.getBlue() - from.getBlue())),
            (int) (from.getAlpha() + fraction * (to.getAlpha() - from.getAlpha())));
    }

    private static ClientSetting setting(ClientModule hud, String name) {
        return hud == null ? null : hud.findChild(GROUP, name);
    }

    private static double number(ClientModule hud, String name, double fallback) {
        ClientSetting setting = setting(hud, name);
        return setting != null && Double.isFinite(setting.number()) ? setting.number() : fallback;
    }

    private static Color color(ClientModule hud, String name, int fallback) {
        ClientSetting setting = setting(hud, name);
        return new Color(setting == null ? fallback : setting.color(), true);
    }
}
