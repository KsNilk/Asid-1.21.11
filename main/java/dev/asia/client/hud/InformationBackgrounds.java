package dev.asia.client.hud;

import com.github.noamm9.nvgrenderer.nvg.NVG;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryStack;

import java.awt.geom.Area;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

final class InformationBackgrounds {
    private static Layout cachedLayout;
    private final List<Background> backgrounds = new ArrayList<>();
    private final List<Shadow> shadows = new ArrayList<>();

    void add(float x, float y, float width, float height, int opacity, float radius) {
        add(x, y, width, height, opacity, radius, true);
    }

    void addSeparate(float x, float y, float width, float height, int opacity) {
        add(x, y, width, height, opacity, 0.0F, false);
    }

    private void add(float x, float y, float width, float height, int opacity, float radius, boolean merge) {
        if (width <= 0 || height <= 0 || opacity <= 0) return;
        backgrounds.add(new Background(x, y, width, height, Math.min(255, opacity), radius, merge));
    }

    void shadow(float x, float y, float width, float height, float blur, float spread, float radius) {
        if (width <= 0 || height <= 0 || blur <= 0) return;
        shadows.add(new Shadow(x, y, width, height, blur, spread, radius));
    }

    void render(NVG nvg) {
        if (backgrounds.isEmpty() && shadows.isEmpty()) return;
        long context = nvg.getVg();
        Layout layout = layout();
        nvg.push();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            NVGColor color = NVGColor.malloc(stack);
            NVGColor transparent = NVGColor.malloc(stack);
            NVGPaint paint = NVGPaint.malloc(stack);
            NanoVG.nvgRGBA((byte) 0, (byte) 0, (byte) 0, (byte) 125, color);
            NanoVG.nvgRGBA((byte) 0, (byte) 0, (byte) 0, (byte) 0, transparent);
            if (!layout.shadowPaths.isEmpty()) {
                nvg.push();
                try {
                    NanoVG.nvgShapeAntiAlias(context, false);
                    for (ShadowPath shadowPath : layout.shadowPaths) {
                        Shadow shadow = shadowPath.shadow;
                        NanoVG.nvgBoxGradient(context, shadow.x - shadow.spread, shadow.y - shadow.spread,
                            shadow.width + 2 * shadow.spread, shadow.height + 2 * shadow.spread,
                            shadow.radius + shadow.spread, shadow.blur, color, transparent, paint);
                        path(context, shadowPath.contours);
                        NanoVG.nvgFillPaint(context, paint);
                        NanoVG.nvgFill(context);
                    }
                } finally {
                    nvg.pop();
                }
            }

            for (Background group : layout.groups) {
                NanoVG.nvgBeginPath(context);
                if (group.radius > 0) {
                    NanoVG.nvgRoundedRect(context, group.x, group.y, group.width, group.height, group.radius);
                } else {
                    NanoVG.nvgRect(context, group.x, group.y, group.width, group.height);
                }
                NanoVG.nvgRGBA((byte) 0, (byte) 0, (byte) 0, (byte) group.opacity, color);
                NanoVG.nvgFillColor(context, color);
                NanoVG.nvgFill(context);
            }
        } finally {
            nvg.pop();
        }
    }

    private Layout layout() {
        if (cachedLayout != null && cachedLayout.backgrounds.equals(backgrounds)
            && cachedLayout.shadows.equals(shadows)) return cachedLayout;
        List<Background> groups = groups();
        List<ShadowPath> paths = new ArrayList<>();
        if (!shadows.isEmpty()) {
            Area occupied = new Area();
            for (Background group : groups) {
                occupied.add(shape(group.x, group.y, group.width, group.height, group.radius));
            }
            for (Shadow shadow : shadows) {
                Area area = shape(shadow.x - shadow.spread - shadow.blur,
                    shadow.y - shadow.spread - shadow.blur,
                    shadow.width + 2 * (shadow.spread + shadow.blur),
                    shadow.height + 2 * (shadow.spread + shadow.blur), shadow.radius + shadow.spread);
                area.subtract(occupied);
                area.subtract(shape(shadow.x, shadow.y, shadow.width, shadow.height, shadow.radius));
                if (!area.isEmpty()) paths.add(new ShadowPath(shadow, contours(area)));
            }
        }
        cachedLayout = new Layout(List.copyOf(backgrounds), List.copyOf(shadows),
            List.copyOf(groups), List.copyOf(paths));
        return cachedLayout;
    }

    private List<Background> groups() {
        List<Background> groups = new ArrayList<>();
        for (Background background : backgrounds) {
            if (!background.merge) {
                groups.add(background);
                continue;
            }
            Background merged = background;
            for (int index = 0; index < groups.size();) {
                Background other = groups.get(index);
                if (!other.merge) {
                    index++;
                    continue;
                }
                float overlapX = Math.min(merged.x + merged.width, other.x + other.width)
                    - Math.max(merged.x, other.x);
                float overlapY = Math.min(merged.y + merged.height, other.y + other.height)
                    - Math.max(merged.y, other.y);
                if ((overlapX > 0 && overlapY >= -0.5F) || (overlapY > 0 && overlapX >= -0.5F)) {
                    float left = Math.min(merged.x, other.x);
                    float top = Math.min(merged.y, other.y);
                    float right = Math.max(merged.x + merged.width, other.x + other.width);
                    float bottom = Math.max(merged.y + merged.height, other.y + other.height);
                    merged = new Background(left, top, right - left, bottom - top,
                        Math.max(merged.opacity, other.opacity), 0.0F, true);
                    groups.remove(index);
                    index = 0;
                } else {
                    index++;
                }
            }
            groups.add(merged);
        }
        return groups;
    }

    private static Area shape(float x, float y, float width, float height, float radius) {
        return new Area(radius > 0
            ? new RoundRectangle2D.Float(x, y, width, height, radius * 2, radius * 2)
            : new Rectangle2D.Float(x, y, width, height));
    }

    private static List<Contour> contours(Area area) {
        List<Contour> contours = new ArrayList<>();
        List<Point> points = new ArrayList<>();
        PathIterator iterator = area.getPathIterator(null, 0.1D);
        double[] point = new double[6];
        double firstX = 0;
        double firstY = 0;
        double previousX = 0;
        double previousY = 0;
        double signedArea = 0;
        while (!iterator.isDone()) {
            switch (iterator.currentSegment(point)) {
                case PathIterator.SEG_MOVETO -> {
                    firstX = previousX = point[0];
                    firstY = previousY = point[1];
                    signedArea = 0;
                    points = new ArrayList<>();
                    points.add(new Point((float) point[0], (float) point[1]));
                }
                case PathIterator.SEG_LINETO -> {
                    signedArea += previousX * point[1] - point[0] * previousY;
                    previousX = point[0];
                    previousY = point[1];
                    points.add(new Point((float) point[0], (float) point[1]));
                }
                case PathIterator.SEG_CLOSE -> {
                    signedArea += previousX * firstY - firstX * previousY;
                    // Area emits negative signed area for outer contours and positive area for holes.
                    contours.add(new Contour(List.copyOf(points), signedArea < 0 ? NanoVG.NVG_SOLID : NanoVG.NVG_HOLE));
                }
                default -> throw new IllegalStateException("Unflattened background path");
            }
            iterator.next();
        }
        return List.copyOf(contours);
    }

    private static void path(long context, List<Contour> contours) {
        NanoVG.nvgBeginPath(context);
        for (Contour contour : contours) {
            Point first = contour.points.getFirst();
            NanoVG.nvgMoveTo(context, first.x, first.y);
            for (int index = 1; index < contour.points.size(); index++) {
                Point point = contour.points.get(index);
                NanoVG.nvgLineTo(context, point.x, point.y);
            }
            NanoVG.nvgClosePath(context);
            NanoVG.nvgPathWinding(context, contour.winding);
        }
    }

    private record Shadow(float x, float y, float width, float height, float blur, float spread, float radius) {
    }

    private record Background(float x, float y, float width, float height, int opacity, float radius, boolean merge) {
    }

    private record Layout(List<Background> backgrounds, List<Shadow> shadows, List<Background> groups,
                          List<ShadowPath> shadowPaths) {
    }

    private record ShadowPath(Shadow shadow, List<Contour> contours) {
    }

    private record Contour(List<Point> points, int winding) {
    }

    private record Point(float x, float y) {
    }
}
