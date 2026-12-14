package dev.asia.client.crosshair;

import dev.asia.client.AsiaClient;
import dev.asia.client.crosshair.CrosshairSettings.Profile;
import dev.asia.client.crosshair.CrosshairSettings.Shape;
import dev.asia.client.mixin.crosshair.FireworkRocketAccessor;
import dev.asia.client.teammates.Teammates;
import dev.asia.client.teammates.model.Teammate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.Items;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CrosshairRenderer {
    private static final int GRID_RADIUS = CrosshairSettings.GRID_SIZE / 2;
    private static final Map<Geometry, List<Span>> GEOMETRY = new LinkedHashMap<>(32, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Geometry, List<Span>> eldest) {
            return size() > 32;
        }
    };

    private CrosshairRenderer() {
    }

    public static boolean isEnabled() {
        AsiaClient asia = AsiaClient.get();
        return asia != null && asia.modules().isEnabled(CrosshairSettings.MODULE_ID);
    }

    public static boolean renderHud(DrawContext context, RenderTickCounter ticks, int centerX, int centerY) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (!isEnabled() || player == null || client.world == null) {
            return false;
        }

        CrosshairSettings settings = CrosshairSettings.get();
        if (player.isSpectator() && !settings.showInSpectator) {
            return true;
        }

        Entity target = client.crosshairTarget instanceof EntityHitResult hit ? hit.getEntity() : client.targetedEntity;
        Profile profile = selectProfile(player, target, settings);
        float tickProgress = ticks.getTickProgress(false);
        float spread = 0.0F;
        if (profile.enabled) {
            spread = getSpread(player, profile, tickProgress);
            renderPreview(context, centerX, centerY, profile, spread, player.getHealth() <= profile.healthThreshold);
        }

        if (settings.elytra.enabled && !player.isSpectator()
            && player.getEquippedStack(EquipmentSlot.CHEST).contains(DataComponentTypes.GLIDER)) {
            Profile elytra = settings.elytra;
            float elytraSpread = getSpread(player, elytra, tickProgress);
            int mainExtent = profile.enabled ? getVerticalExtent(profile, spread) : 0;
            int elytraExtent = getVerticalExtent(elytra, elytraSpread);
            int verticalOffset = Math.max(12, mainExtent + elytraExtent + 3);
            int elytraY = centerY + verticalOffset;
            renderPreview(context, centerX, elytraY, elytra, elytraSpread, player.getHealth() <= elytra.healthThreshold);
            if (settings.showFireworkIndicator && player.isGliding()
                && !client.world.getEntitiesByClass(FireworkRocketEntity.class, player.getBoundingBox().expand(2),
                    rocket -> rocket.getDataTracker().get(FireworkRocketAccessor.asia$getShooterId()).orElse(-1)
                        == player.getId()).isEmpty()) {
                drawFireworkIndicator(context, centerX, elytraY + elytraExtent + 6, elytra.color);
            }
        }
        return true;
    }

    private static Profile selectProfile(ClientPlayerEntity player, Entity target, CrosshairSettings settings) {
        if (!(target instanceof LivingEntity living) || !living.isAlive() || living.isInvisibleTo(player)) {
            return settings.normal;
        }
        boolean ally = player.isTeammate(living);
        if (!ally && living instanceof PlayerEntity) {
            Teammate teammate = Teammates.all().get(living.getUuid());
            ally = teammate != null && System.currentTimeMillis() - teammate.getLastUpdate() <= 30_000L;
        } else if (!ally && !(living instanceof Monster)) {
            if (!(living instanceof MobEntity)) {
                return settings.normal;
            }
            ally = true;
        }
        Profile selected = ally ? settings.friendly : settings.enemy;
        return selected.enabled ? selected : settings.normal;
    }

    private static float getSpread(ClientPlayerEntity player, Profile profile, float tickProgress) {
        float spread = 0.0F;
        if (profile.dynamicBow && player.isUsingItem() && player.getActiveItem().isOf(Items.BOW)) {
            float draw = MathHelper.clamp(player.getItemUseTime(tickProgress) / 20.0F, 0.0F, 1.0F);
            spread += profile.bowSpread * draw * (2.0F - draw);
        }
        if (profile.dynamicAttack && player.handSwinging) {
            float swing = MathHelper.clamp(player.getHandSwingProgress(tickProgress), 0.0F, 1.0F);
            spread += profile.attackSpread * (1.0F - swing);
        }
        return spread;
    }

    public static void renderPreview(DrawContext context, int centerX, int centerY, Profile profile,
                                     float spread, boolean lowHealth) {
        Geometry geometry = new Geometry(profile.shape, profile.width, profile.height, profile.gap,
            profile.thickness, profile.dotSize, profile.centerDot, profile.outline, Math.max(0, Math.round(spread)),
            profile.shape == Shape.CUSTOM ? profile.pixels : "");
        List<Span> spans = GEOMETRY.computeIfAbsent(geometry, CrosshairRenderer::buildSpans);
        int color = lowHealth && profile.healthColorShift ? profile.healthColor : profile.color;
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(centerX, centerY);
        matrices.scale(profile.scale / 100.0F);
        for (Span span : spans) {
            context.fill(span.start, span.y, span.end, span.y + 1, span.outline ? profile.outlineColor : color);
        }
        matrices.popMatrix();
    }

    private static int getVerticalExtent(Profile profile, float spread) {
        int spreadPixels = Math.max(0, Math.round(spread));
        int height = switch (profile.shape) {
            case CUSTOM -> GRID_RADIUS + spreadPixels;
            case CROSS, X -> Math.max(profile.height + profile.gap + spreadPixels, profile.thickness / 2);
            case DOT -> profile.dotSize / 2;
            case CIRCLE, CIRCLE_DOT, ARROW, TRIANGLE, SQUARE -> profile.height + profile.gap + spreadPixels;
        };
        if (profile.centerDot || profile.shape == Shape.CIRCLE_DOT) {
            height = Math.max(height, profile.dotSize / 2);
        }
        return MathHelper.ceil((height + (profile.outline ? 1 : 0)) * (profile.scale / 100.0F));
    }

    private static void drawFireworkIndicator(DrawContext context, int x, int y, int color) {
        context.fill(x, y - 3, x + 1, y + 4, color);
        context.fill(x - 3, y, x + 4, y + 1, color);
        context.fill(x - 2, y - 2, x - 1, y - 1, color);
        context.fill(x + 2, y - 2, x + 3, y - 1, color);
        context.fill(x - 2, y + 2, x - 1, y + 3, color);
        context.fill(x + 2, y + 2, x + 3, y + 3, color);
    }

    private static List<Span> buildSpans(Geometry geometry) {
        int inset = geometry.gap + geometry.spread;
        int dotRadius = (geometry.dotSize + 1) / 2;
        int customRadius = geometry.shape == Shape.CUSTOM ? GRID_RADIUS + geometry.spread : 0;
        int radiusX = Math.max(customRadius, Math.max(dotRadius, geometry.width + inset)) + geometry.thickness + 1;
        int radiusY = Math.max(customRadius, Math.max(dotRadius, geometry.height + inset)) + geometry.thickness + 1;
        int stride = 2 * radiusX + 1;
        boolean[] mask = new boolean[stride * (2 * radiusY + 1)];
        for (int y = -radiusY + 1; y < radiusY; y++) {
            for (int x = -radiusX + 1; x < radiusX; x++) {
                mask[(y + radiusY) * stride + x + radiusX] = contains(geometry, x, y, inset);
            }
        }

        List<Span> spans = new ArrayList<>();
        for (int y = -radiusY + 1; y < radiusY; y++) {
            int row = (y + radiusY) * stride + radiusX;
            int start = -radiusX + 1;
            int last = 0;
            for (int x = start; x <= radiusX; x++) {
                int index = row + x;
                int next = x == radiusX ? 0 : mask[index] ? 2 : geometry.outline
                    && (mask[index - 1] || mask[index + 1] || mask[index - stride] || mask[index + stride]) ? 1 : 0;
                if (next != last) {
                    if (last != 0) {
                        spans.add(new Span(start, x, y, last == 1));
                    }
                    start = x;
                    last = next;
                }
            }
        }
        return spans;
    }

    private static boolean contains(Geometry geometry, int x, int y, int inset) {
        int absoluteX = Math.abs(x);
        int absoluteY = Math.abs(y);
        boolean dot = geometry.centerDot || geometry.shape == Shape.DOT || geometry.shape == Shape.CIRCLE_DOT;
        if (dot && centered(x, geometry.dotSize) && centered(y, geometry.dotSize)) {
            return true;
        }

        int width = geometry.width;
        int height = geometry.height;
        int thickness = geometry.thickness;
        return switch (geometry.shape) {
            case CROSS -> (centered(y, thickness) && absoluteX >= inset && absoluteX < width + inset)
                || (centered(x, thickness) && absoluteY >= inset && absoluteY < height + inset);
            case X -> absoluteX >= inset && absoluteY >= inset
                && absoluteX <= width + inset && absoluteY <= height + inset
                && alongSlope(absoluteX - inset, absoluteY - inset, width, height, thickness);
            case CIRCLE, CIRCLE_DOT -> inEllipse(x, y, width + inset, height + inset)
                && !inEllipse(x, y, width + inset - thickness, height + inset - thickness);
            case TRIANGLE, ARROW -> {
                int halfWidth = width + inset;
                int halfHeight = height + inset;
                int row = y + halfHeight;
                yield row >= 0 && row <= 2 * halfHeight && absoluteX <= halfWidth
                    && (alongSlope(absoluteX, row, halfWidth, 2 * halfHeight, thickness)
                        || (geometry.shape == Shape.TRIANGLE && row > 2 * halfHeight - thickness));
            }
            case SQUARE -> absoluteX <= width + inset && absoluteY <= height + inset
                && (absoluteX > width + inset - thickness || absoluteY > height + inset - thickness);
            case CUSTOM -> customPixel(geometry.pixels, x, y, geometry.spread);
            case DOT -> false;
        };
    }

    private static boolean centered(int coordinate, int size) {
        return coordinate >= -size / 2 && coordinate < (size + 1) / 2;
    }

    private static boolean alongSlope(int x, int y, int width, int height, int thickness) {
        return Math.abs(x * height - y * width) <= (thickness * Math.max(width, height)) / 2;
    }

    private static boolean inEllipse(int x, int y, int radiusX, int radiusY) {
        if (radiusX < 0 || radiusY < 0 || Math.abs(x) > radiusX || Math.abs(y) > radiusY) {
            return false;
        }
        int squaredX = radiusX * radiusX;
        int squaredY = radiusY * radiusY;
        return x * x * squaredY + y * y * squaredX <= squaredX * squaredY;
    }

    private static boolean customPixel(String pixels, int x, int y, int spread) {
        if ((x != 0 && Math.abs(x) <= spread) || (y != 0 && Math.abs(y) <= spread)) {
            return false;
        }
        int column = x - Integer.signum(x) * spread + GRID_RADIUS;
        int row = y - Integer.signum(y) * spread + GRID_RADIUS;
        int size = CrosshairSettings.GRID_SIZE;
        return column >= 0 && column < size && row >= 0 && row < size && pixels.charAt(row * size + column) == '1';
    }

    private record Geometry(Shape shape, int width, int height, int gap, int thickness, int dotSize,
                            boolean centerDot, boolean outline, int spread, String pixels) {
    }

    private record Span(int start, int end, int y, boolean outline) {
    }
}
