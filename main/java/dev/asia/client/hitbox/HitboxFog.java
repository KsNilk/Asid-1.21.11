package dev.asia.client.hitbox;

import java.util.ArrayList;
import java.util.List;

public final class HitboxFog {
    private static float red;
    private static float green;
    private static float blue;
    private static float alpha;
    private static float environmentalStart = Float.MAX_VALUE;
    private static float environmentalEnd = Float.MAX_VALUE;
    private static float renderDistanceStart = Float.MAX_VALUE;
    private static float renderDistanceEnd = Float.MAX_VALUE;

    private HitboxFog() {
    }

    public static void capture(float red, float green, float blue, float alpha,
                               float environmentalStart, float environmentalEnd,
                               float renderDistanceStart, float renderDistanceEnd) {
        HitboxFog.red = red;
        HitboxFog.green = green;
        HitboxFog.blue = blue;
        HitboxFog.alpha = alpha;
        HitboxFog.environmentalStart = environmentalStart;
        HitboxFog.environmentalEnd = environmentalEnd;
        HitboxFog.renderDistanceStart = renderDistanceStart;
        HitboxFog.renderDistanceEnd = renderDistanceEnd;
    }

    record Vertex(double x, double y, double z, double spherical, double cylindrical, double dominance) {
        Vertex(double x, double y, double z) {
            this(x, y, z, Math.sqrt(x * x + y * y + z * z), Math.max(Math.hypot(x, z), Math.abs(y)),
                HitboxFog.dominance(Math.sqrt(x * x + y * y + z * z), Math.max(Math.hypot(x, z), Math.abs(y))));
        }

        Vertex withDominance() {
            return new Vertex(x, y, z, spherical, cylindrical,
                linear(spherical, environmentalStart, environmentalEnd) - linear(cylindrical, renderDistanceStart, renderDistanceEnd));
        }

        double channel(int channel) {
            return channel == 0 ? spherical : channel == 1 ? cylindrical : dominance;
        }

        Vertex interpolate(Vertex other, double fraction) {
            return new Vertex(x + (other.x - x) * fraction, y + (other.y - y) * fraction,
                z + (other.z - z) * fraction, spherical + (other.spherical - spherical) * fraction,
                cylindrical + (other.cylindrical - cylindrical) * fraction, dominance + (other.dominance - dominance) * fraction);
        }
    }

    private static double dominance(double spherical, double cylindrical) {
        return linear(spherical, environmentalStart, environmentalEnd) - linear(cylindrical, renderDistanceStart, renderDistanceEnd);
    }

    static boolean crossesCut(Vertex a, Vertex b, Vertex c, Vertex d) {
        if (environmentalStart < 1.0e30
            && (straddles(a.spherical, b.spherical, c.spherical, d.spherical, environmentalStart)
            || straddles(a.spherical, b.spherical, c.spherical, d.spherical,
                environmentalStart < environmentalEnd ? environmentalEnd : Math.nextUp(environmentalStart)))) return true;
        if (renderDistanceStart < 1.0e30
            && (straddles(a.cylindrical, b.cylindrical, c.cylindrical, d.cylindrical, renderDistanceStart)
            || straddles(a.cylindrical, b.cylindrical, c.cylindrical, d.cylindrical,
                renderDistanceStart < renderDistanceEnd ? renderDistanceEnd : Math.nextUp(renderDistanceStart)))) return true;
        return straddles(a.dominance, b.dominance, c.dominance, d.dominance, 0);
    }

    private static boolean straddles(double a, double b, double c, double d, double cut) {
        return Math.min(Math.min(a, b), Math.min(c, d)) < cut && Math.max(Math.max(a, b), Math.max(c, d)) > cut;
    }

    static List<List<Vertex>> clip(Vertex a, Vertex b, Vertex c, Vertex d) {
        List<List<Vertex>> pieces = new ArrayList<>();
        pieces.add(List.of(a, b, c));
        pieces.add(List.of(c, d, a));
        for (int channel = 0; channel < 2; channel++) {
            float start = channel == 0 ? environmentalStart : renderDistanceStart;
            float end = channel == 0 ? environmentalEnd : renderDistanceEnd;
            if (start >= 1.0e30) continue;
            pieces = splitAll(pieces, channel, start);
            pieces = splitAll(pieces, channel, start < end ? end : Math.nextUp(start));
        }
        List<List<Vertex>> refreshed = new ArrayList<>(pieces.size());
        for (List<Vertex> piece : pieces) refreshed.add(piece.stream().map(Vertex::withDominance).toList());
        return splitAll(refreshed, 2, 0);
    }

    private static List<List<Vertex>> splitAll(List<List<Vertex>> pieces, int channel, double cut) {
        List<List<Vertex>> result = new ArrayList<>();
        for (List<Vertex> piece : pieces) {
            double low = Double.POSITIVE_INFINITY;
            double high = Double.NEGATIVE_INFINITY;
            for (Vertex vertex : piece) {
                low = Math.min(low, vertex.channel(channel));
                high = Math.max(high, vertex.channel(channel));
            }
            if (low >= cut || high <= cut) {
                result.add(piece);
                continue;
            }
            List<Vertex> below = new ArrayList<>();
            List<Vertex> above = new ArrayList<>();
            for (int index = 0; index < piece.size(); index++) {
                Vertex from = piece.get(index);
                Vertex to = piece.get((index + 1) % piece.size());
                double fromDistance = from.channel(channel);
                double toDistance = to.channel(channel);
                if (fromDistance <= cut) below.add(from);
                if (fromDistance >= cut) above.add(from);
                if ((fromDistance < cut && toDistance > cut) || (fromDistance > cut && toDistance < cut)) {
                    Vertex crossing = from.interpolate(to, (cut - fromDistance) / (toDistance - fromDistance));
                    below.add(crossing);
                    above.add(crossing);
                }
            }
            if (below.size() >= 3) result.add(below);
            if (above.size() >= 3) result.add(above);
        }
        return result;
    }

    static int color(Vertex vertex, int argb) {
        double amount = Math.max(linear(vertex.spherical, environmentalStart, environmentalEnd),
            linear(vertex.cylindrical, renderDistanceStart, renderDistanceEnd)) * alpha;
        if (amount <= 0) return argb;
        return (argb & 0xFF000000) | (mix((argb >> 16) & 255, red, amount) << 16)
            | (mix((argb >> 8) & 255, green, amount) << 8) | mix(argb & 255, blue, amount);
    }

    private static int mix(int channel, float fog, double amount) {
        return Math.clamp((int) Math.round(channel + (fog * 255 - channel) * amount), 0, 255);
    }

    private static double linear(double distance, float start, float end) {
        if (distance <= start) return 0;
        if (distance >= end) return 1;
        return (distance - start) / (end - start);
    }
}
