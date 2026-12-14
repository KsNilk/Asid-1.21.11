package dev.asia.client.ui;

import com.github.noamm9.nvgrenderer.nvg.NVG;
import dev.asia.client.betterchat.BetterChat;
import dev.asia.client.itemcounter.ItemCounterHud;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ModuleCategory;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryStack;

import java.awt.Color;

public final class PvpGuiIcons {
    private PvpGuiIcons() {
    }

    public static void draw(NVG nvg, String id, float x, float y, float size, Color color) {
        draw(nvg, id, x, y, size, color, false);
    }

    public static void drawModule(NVG nvg, ClientModule module, float x, float y, float size, Color color) {
        draw(nvg, module.id(), x, y, size, color, module.category() == ModuleCategory.MOVEMENT);
    }

    private static void draw(NVG nvg, String id, float x, float y, float size, Color color,
                             boolean movementFallback) {
        if (size <= 0) return;
        if ("music".equals(id)) {
            nvg.image("assets/asia/textures/client/music/music.png", 48, 48, 0, 0, 48, 48, x, y, size, size, 0, color);
            return;
        }
        long vg = nvg.getVg();
        nvg.push();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            NanoVG.nvgTranslate(vg, x, y);
            NanoVG.nvgScale(vg, size / 24.0F, size / 24.0F);
            NanoVG.nvgStrokeWidth(vg, 1.65F);
            NanoVG.nvgLineCap(vg, NanoVG.NVG_ROUND);
            NanoVG.nvgLineJoin(vg, NanoVG.NVG_ROUND);
            NVGColor ink = NVGColor.calloc(stack)
                .r(color.getRed() / 255.0F)
                .g(color.getGreen() / 255.0F)
                .b(color.getBlue() / 255.0F)
                .a(color.getAlpha() / 255.0F);
            NanoVG.nvgStrokeColor(vg, ink);
            NanoVG.nvgFillColor(vg, ink);
            drawIcon(vg, id, movementFallback);
        } finally {
            nvg.pop();
        }
    }

    private static void drawIcon(long vg, String id, boolean movementFallback) {
        switch (id) {
            case "hit_color" -> palette(vg);
            case "hitbox" -> {
                path(vg, true, 12, 3, 21, 8, 21, 17, 12, 22, 3, 17, 3, 8);
                path(vg, false, 3, 8, 12, 13, 21, 8);
                path(vg, false, 12, 13, 12, 22);
            }
            case "block_highlight" -> {
                NanoVG.nvgBeginPath(vg);
                NanoVG.nvgMoveTo(vg, 3, 7);
                NanoVG.nvgArcTo(vg, 3, 3, 7, 3, 2);
                NanoVG.nvgLineTo(vg, 7, 3);
                NanoVG.nvgMoveTo(vg, 17, 3);
                NanoVG.nvgArcTo(vg, 21, 3, 21, 7, 2);
                NanoVG.nvgLineTo(vg, 21, 7);
                NanoVG.nvgMoveTo(vg, 21, 17);
                NanoVG.nvgArcTo(vg, 21, 21, 17, 21, 2);
                NanoVG.nvgLineTo(vg, 17, 21);
                NanoVG.nvgMoveTo(vg, 7, 21);
                NanoVG.nvgArcTo(vg, 3, 21, 3, 17, 2);
                NanoVG.nvgLineTo(vg, 3, 17);
                NanoVG.nvgStroke(vg);
                path(vg, true, 12, 7.5F, 16, 9.8F, 16, 14.2F, 12, 16.5F, 8, 14.2F, 8, 9.8F);
                path(vg, false, 8.25F, 9.96F, 12, 12, 15.75F, 9.96F);
                path(vg, false, 12, 12, 12, 16);
            }
            case "airdrop_locating" -> {
                NanoVG.nvgBeginPath(vg);
                NanoVG.nvgArc(vg, 12, 12, 10, (float) Math.PI, (float) (2 * Math.PI), NanoVG.NVG_CW);
                NanoVG.nvgMoveTo(vg, 2, 12);
                NanoVG.nvgBezierTo(vg, 2, 8, 8.5F, 8, 8.5F, 12);
                NanoVG.nvgBezierTo(vg, 8.5F, 8, 15.5F, 8, 15.5F, 12);
                NanoVG.nvgBezierTo(vg, 15.5F, 8, 22, 8, 22, 12);
                NanoVG.nvgStroke(vg);
                path(vg, false, 2, 12, 12, 22, 22, 12);
                path(vg, false, 8.5F, 12, 12, 22, 15.5F, 12);
            }
            case "nametags" -> {
                roundedRect(vg, 4, 5, 16, 16, 2);
                path(vg, false, 8, 3, 8, 7);
                path(vg, false, 16, 3, 16, 7);
                circle(vg, 12, 11, 2.2F);
                NanoVG.nvgBeginPath(vg);
                NanoVG.nvgMoveTo(vg, 8, 18);
                NanoVG.nvgBezierTo(vg, 8, 13.5F, 16, 13.5F, 16, 18);
                NanoVG.nvgStroke(vg);
            }
            case "nickname" -> {
                path(vg, true, 3, 9, 9, 11, 12, 10, 15, 11, 21, 9, 20, 15, 16, 18, 12, 16, 8, 18, 4, 15);
                path(vg, false, 7, 13, 9, 14);
                path(vg, false, 15, 14, 17, 13);
            }
            case "hud" -> {
                roundedRect(vg, 3, 4, 18, 16, 2);
                path(vg, false, 3, 9, 21, 9);
                path(vg, false, 9, 9, 9, 20);
            }
            case "notification" -> {
                NanoVG.nvgBeginPath(vg);
                NanoVG.nvgMoveTo(vg, 5, 17);
                NanoVG.nvgLineTo(vg, 7, 14);
                NanoVG.nvgLineTo(vg, 7, 9);
                NanoVG.nvgBezierTo(vg, 7, 2, 17, 2, 17, 9);
                NanoVG.nvgLineTo(vg, 17, 14);
                NanoVG.nvgLineTo(vg, 19, 17);
                NanoVG.nvgClosePath(vg);
                NanoVG.nvgStroke(vg);
                path(vg, false, 10, 21, 14, 21);
                path(vg, false, 12, 2, 12, 3);
            }
            case "zoom" -> {
                path(vg, false, 3, 8, 3, 4, 7, 4);
                path(vg, false, 17, 4, 21, 4, 21, 8);
                path(vg, false, 21, 16, 21, 20, 17, 20);
                path(vg, false, 7, 20, 3, 20, 3, 16);
                circle(vg, 11, 11, 3.5F);
                path(vg, false, 13.5F, 13.5F, 17, 17);
            }
            case "coolite" -> {
                circle(vg, 12, 14, 7.5F);
                path(vg, false, 9, 2, 15, 2);
                path(vg, false, 12, 2, 12, 6);
                path(vg, false, 18.5F, 6, 20, 4.5F);
                path(vg, false, 12, 14, 15, 11);
            }
            case BetterChat.MODULE_ID -> {
                roundedRect(vg, 3, 4, 18, 13, 2);
                path(vg, false, 6, 17, 6, 21, 10, 17);
                path(vg, false, 7, 9, 17, 9);
                path(vg, false, 7, 12.5F, 14, 12.5F);
            }
            case "clickgui", "other" -> sliders(vg);
            case "ping" -> {
                path(vg, false, 4, 20, 4, 18);
                path(vg, false, 9, 20, 9, 13);
                path(vg, false, 14, 20, 14, 8);
                path(vg, false, 19, 20, 19, 3);
            }
            case ItemCounterHud.MODULE_ID -> {
                path(vg, true, 3, 7, 10, 3, 17, 7, 17, 16, 10, 20, 3, 16);
                path(vg, false, 3, 7, 10, 11, 17, 7);
                path(vg, false, 10, 11, 10, 20);
                path(vg, false, 19, 12, 22, 12);
                path(vg, false, 19, 16, 22, 16);
                path(vg, false, 18, 20, 22, 20);
            }
            case "waypoint" -> {
                NanoVG.nvgBeginPath(vg);
                NanoVG.nvgMoveTo(vg, 12, 22);
                NanoVG.nvgBezierTo(vg, 9, 18, 4, 13, 4, 9);
                NanoVG.nvgBezierTo(vg, 4, -1, 20, -1, 20, 9);
                NanoVG.nvgBezierTo(vg, 20, 13, 15, 18, 12, 22);
                NanoVG.nvgClosePath(vg);
                NanoVG.nvgStroke(vg);
                circle(vg, 12, 9, 2.8F);
            }
            case "legendwatch" -> {
                path(vg, true, 6, 4, 18, 4, 22, 10, 12, 22, 2, 10);
                path(vg, false, 2, 10, 22, 10);
                path(vg, false, 6, 4, 9, 10, 12, 22, 15, 10, 18, 4);
            }
            case "teammates", "player" -> users(vg);
            case "combat" -> {
                path(vg, true, 4, 3, 8, 4, 19, 16, 16, 19, 4, 8);
                path(vg, false, 14, 18, 19, 13);
                path(vg, false, 18, 18, 21, 21);
                path(vg, true, 20, 3, 16, 4, 13.5F, 7, 17, 10, 20, 8);
                path(vg, false, 9, 15, 5, 19);
                path(vg, false, 5, 13, 11, 19);
                path(vg, false, 6, 18, 3, 21);
            }
            case "movement" -> movement(vg);
            case "visual", "visuals" -> {
                NanoVG.nvgBeginPath(vg);
                NanoVG.nvgMoveTo(vg, 2, 12);
                NanoVG.nvgBezierTo(vg, 7, 3, 17, 3, 22, 12);
                NanoVG.nvgBezierTo(vg, 17, 21, 7, 21, 2, 12);
                NanoVG.nvgClosePath(vg);
                NanoVG.nvgStroke(vg);
                circle(vg, 12, 12, 3);
            }
            case "search" -> {
                circle(vg, 10.5F, 10.5F, 6.5F);
                path(vg, false, 15, 15, 21, 21);
            }
            case "settings" -> sliders(vg);
            case "close" -> {
                path(vg, false, 6, 6, 18, 18);
                path(vg, false, 6, 18, 18, 6);
            }
            case "chevron_left" -> path(vg, false, 15, 5, 8, 12, 15, 19);
            case "chevron_right" -> path(vg, false, 9, 5, 16, 12, 9, 19);
            default -> {
                if (movementFallback) {
                    movement(vg);
                } else {
                    roundedRect(vg, 3, 3, 7, 7, 1.2F);
                    roundedRect(vg, 14, 3, 7, 7, 1.2F);
                    roundedRect(vg, 3, 14, 7, 7, 1.2F);
                    roundedRect(vg, 14, 14, 7, 7, 1.2F);
                }
            }
        }
    }

    private static void movement(long vg) {
        NanoVG.nvgBeginPath(vg);
        NanoVG.nvgEllipse(vg, 8, 7, 2.5F, 4);
        NanoVG.nvgStroke(vg);
        NanoVG.nvgBeginPath(vg);
        NanoVG.nvgEllipse(vg, 17, 15, 2.5F, 4);
        NanoVG.nvgStroke(vg);
        path(vg, false, 5.5F, 14, 9.5F, 15);
        path(vg, false, 15, 22, 19, 21);
    }

    private static void palette(long vg) {
        NanoVG.nvgBeginPath(vg);
        NanoVG.nvgMoveTo(vg, 12, 22);
        NanoVG.nvgBezierTo(vg, -1, 22, -1, 2, 12, 2);
        NanoVG.nvgBezierTo(vg, 23, 2, 26, 15, 17, 15);
        NanoVG.nvgLineTo(vg, 15, 15);
        NanoVG.nvgBezierTo(vg, 11, 15, 16, 22, 12, 22);
        NanoVG.nvgClosePath(vg);
        NanoVG.nvgStroke(vg);
        dot(vg, 8, 7, 1.15F);
        dot(vg, 14, 6, 1.15F);
        dot(vg, 18, 10, 1.15F);
        dot(vg, 5.5F, 12, 1.15F);
    }

    private static void users(long vg) {
        circle(vg, 10, 7, 3.3F);
        NanoVG.nvgBeginPath(vg);
        NanoVG.nvgMoveTo(vg, 3, 21);
        NanoVG.nvgLineTo(vg, 3, 18);
        NanoVG.nvgBezierTo(vg, 3, 11, 17, 11, 17, 18);
        NanoVG.nvgLineTo(vg, 17, 21);
        NanoVG.nvgStroke(vg);
        NanoVG.nvgBeginPath(vg);
        NanoVG.nvgMoveTo(vg, 16, 4);
        NanoVG.nvgBezierTo(vg, 22, 4, 22, 11, 17, 11);
        NanoVG.nvgMoveTo(vg, 19, 14);
        NanoVG.nvgBezierTo(vg, 23, 15, 22, 19, 22, 21);
        NanoVG.nvgStroke(vg);
    }

    private static void sliders(long vg) {
        path(vg, false, 3, 6, 7, 6);
        path(vg, false, 11, 6, 21, 6);
        path(vg, false, 9, 3, 9, 9);
        path(vg, false, 3, 12, 14, 12);
        path(vg, false, 18, 12, 21, 12);
        path(vg, false, 16, 9, 16, 15);
        path(vg, false, 3, 18, 6, 18);
        path(vg, false, 10, 18, 21, 18);
        path(vg, false, 8, 15, 8, 21);
    }

    private static void path(long vg, boolean closed, float... points) {
        NanoVG.nvgBeginPath(vg);
        NanoVG.nvgMoveTo(vg, points[0], points[1]);
        for (int index = 2; index < points.length; index += 2) {
            NanoVG.nvgLineTo(vg, points[index], points[index + 1]);
        }
        if (closed) NanoVG.nvgClosePath(vg);
        NanoVG.nvgStroke(vg);
    }

    private static void roundedRect(long vg, float x, float y, float width, float height, float radius) {
        NanoVG.nvgBeginPath(vg);
        NanoVG.nvgRoundedRect(vg, x, y, width, height, radius);
        NanoVG.nvgStroke(vg);
    }

    private static void circle(long vg, float x, float y, float radius) {
        NanoVG.nvgBeginPath(vg);
        NanoVG.nvgCircle(vg, x, y, radius);
        NanoVG.nvgStroke(vg);
    }

    private static void dot(long vg, float x, float y, float radius) {
        NanoVG.nvgBeginPath(vg);
        NanoVG.nvgCircle(vg, x, y, radius);
        NanoVG.nvgFill(vg);
    }
}
