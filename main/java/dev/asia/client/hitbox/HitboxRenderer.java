package dev.asia.client.hitbox;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.asia.client.mixin.hitbox.GameRendererFovAccessor;
import dev.asia.client.mixin.hitbox.PersistentProjectileAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Map;

public final class HitboxRenderer {
    private static final double NEAR_PLANE = 0.05;
    private static final double EPSILON = 1.0e-12;
    private static final double VANILLA_WIDTH = 2.5;
    private static final double VIEW_RAY_LENGTH = 2;
    private static final double CONTACT = 1.0e-4;
    private static final BlockPos.Mutable SCAN_POS = new BlockPos.Mutable();
    private static final double[] BOX_MIN = new double[3];
    private static final double[] BOX_MAX = new double[3];
    private static final double[] BLOCK_MIN = new double[3];
    private static final double[] BLOCK_MAX = new double[3];
    private static double cameraX;
    private static double cameraY;
    private static double cameraZ;
    private static double forwardX;
    private static double forwardY;
    private static double forwardZ;
    private static double ribbonScale;
    private static boolean thinWithDistance;
    private static boolean clamping;
    private static double clampInvTarget;
    private static double clampInvFar;
    private static double clampSquash;
    private static double offsetX;
    private static double offsetY;
    private static double offsetZ;

    private HitboxRenderer() {
    }

    public static void render(Frustum frustum) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!Hitbox.drawingEnabled(client) || frustum == null || !usableTarget(client)) return;
        Camera camera = client.gameRenderer.getCamera();
        if (camera == null || !camera.isReady()) return;
        Vec3d position = camera.getCameraPos();
        cameraX = position.x;
        cameraY = position.y;
        cameraZ = position.z;
        var forward = camera.getHorizontalPlane();
        forwardX = forward.x();
        forwardY = forward.y();
        forwardZ = forward.z();
        float tickDelta = client.getRenderTickCounter().getTickProgress(false);
        float fov = ((GameRendererFovAccessor) client.gameRenderer).asia$hitboxFov(camera, tickDelta, true);
        double focal = 1 / Math.tan(Math.toRadians(fov) * 0.5);
        ribbonScale = 0.5 * VANILLA_WIDTH / (focal * client.getWindow().getFramebufferHeight() * 0.5);
        thinWithDistance = Hitbox.thinWithDistance();
        Map<Hitbox.Category, Hitbox.Style> styles = Hitbox.styles();
        boolean toggled = Hitbox.toggled();
        boolean hideNpcs = Hitbox.hideNpcs();
        boolean showGrounded = Hitbox.showGrounded();
        RenderLayer layer = RenderLayers.debugQuads();
        VertexConsumerProvider.Immediate buffers = client.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer vertices = buffers.getBuffer(layer);
        for (Entity entity : client.world.getEntities()) {
            if ((!camera.isThirdPerson() && entity == camera.getFocusedEntity()) || entity.isInvisible()
                || entity.isInvisibleTo(client.player)) continue;
            if (hideNpcs && Hitbox.shouldHideWithNpcs(entity, client)) continue;
            if (!showGrounded && entity instanceof PersistentProjectileEntity arrow
                && ((PersistentProjectileAccessor) arrow).asia$hitboxInGround()) continue;
            Hitbox.Style style = styles.get(Hitbox.category(entity, client));
            if (!style.visible() || "Toggled".equals(style.condition()) && !toggled
                || "Hovered".equals(style.condition()) && entity != client.targetedEntity) continue;
            Box box = entity.getBoundingBox();
            double centerX = (box.minX + box.maxX) * 0.5 - cameraX;
            double centerY = (box.minY + box.maxY) * 0.5 - cameraY;
            double centerZ = (box.minZ + box.maxZ) * 0.5 - cameraZ;
            double reach = 0.5 + (style.viewRay().enabled() ? VIEW_RAY_LENGTH : 0);
            if (box.isNaN() || !entity.shouldRender(centerX * centerX + centerY * centerY + centerZ * centerZ)
                || !frustum.isVisible(box.expand(reach))) continue;
            drawEntity(vertices, entity, style, tickDelta, entity == client.targetedEntity);
        }
        buffers.draw(layer);
    }

    private static boolean usableTarget(MinecraftClient client) {
        var framebuffer = client.getFramebuffer();
        var color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : framebuffer.getColorAttachmentView();
        if (color == null || color.isClosed()) return false;
        if (!framebuffer.useDepthAttachment) return true;
        var depth = RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : framebuffer.getDepthAttachmentView();
        return depth != null && !depth.isClosed();
    }

    private static void drawEntity(VertexConsumer vertices, Entity entity, Hitbox.Style style, float tickDelta, boolean hovered) {
        double x = MathHelper.lerp(tickDelta, entity.lastX, entity.getX());
        double y = MathHelper.lerp(tickDelta, entity.lastY, entity.getY());
        double z = MathHelper.lerp(tickDelta, entity.lastZ, entity.getZ());
        Box bounds = entity.getBoundingBox().offset(x - entity.getX() - cameraX, y - entity.getY() - cameraY, z - entity.getZ() - cameraZ);
        double eyeY = bounds.minY + entity.getEyeHeight(entity.getPose());
        boolean hover = style.hoverColor() && hovered;
        boolean iframe = style.iframeColor() && entity instanceof LivingEntity living && living.hurtTime > 0;
        clamping = style.drawOverEntity() && setClamp(style, bounds);
        if (style.sides().enabled()) fillBox(vertices, bounds, style.sides().color(hover, iframe));
        if (style.outline().enabled()) styledBox(vertices, style, bounds, style.outline().color(hover, iframe), style.outline().thickness());
        if (style.eyeHeight().enabled()) styledBox(vertices, style,
            new Box(bounds.minX, eyeY - 0.01, bounds.minZ, bounds.maxX, eyeY + 0.01, bounds.maxZ),
            style.eyeHeight().color(hover, iframe), style.eyeHeight().thickness());
        if (style.viewRay().enabled()) {
            clamping = false;
            Vec3d view = entity.getRotationVec(tickDelta).multiply(VIEW_RAY_LENGTH);
            styledEdge(vertices, style, x - cameraX, eyeY, z - cameraZ,
                x - cameraX + view.x, eyeY + view.y, z - cameraZ + view.z,
                style.viewRay().color(hover, iframe), style.viewRay().thickness());
        }
    }

    private static void styledBox(VertexConsumer vertices, Hitbox.Style style, Box b, int color, float thickness) {
        styledEdge(vertices, style, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, color, thickness);
        styledEdge(vertices, style, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, color, thickness);
        styledEdge(vertices, style, b.maxX, b.minY, b.maxZ, b.minX, b.minY, b.maxZ, color, thickness);
        styledEdge(vertices, style, b.minX, b.minY, b.maxZ, b.minX, b.minY, b.minZ, color, thickness);
        styledEdge(vertices, style, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, color, thickness);
        styledEdge(vertices, style, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, color, thickness);
        styledEdge(vertices, style, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ, color, thickness);
        styledEdge(vertices, style, b.minX, b.maxY, b.maxZ, b.minX, b.maxY, b.minZ, color, thickness);
        styledEdge(vertices, style, b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, color, thickness);
        styledEdge(vertices, style, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, color, thickness);
        styledEdge(vertices, style, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, color, thickness);
        styledEdge(vertices, style, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, color, thickness);
    }

    private static void styledEdge(VertexConsumer vertices, Hitbox.Style style,
                                   double ax, double ay, double az, double bx, double by, double bz, int color, float thickness) {
        if ((color >>> 24) == 0) return;
        if (!style.dashed()) {
            ribbon(vertices, ax, ay, az, bx, by, bz, color, thickness);
            return;
        }
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double total = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!Double.isFinite(total) || total < 1.0e-6) return;
        double length = Math.max(Math.max(style.dashFactor() * 0.005, 0.03), total / 1024);
        for (double start = 0; start < total; start += length * 2) {
            double end = Math.min(start + length, total);
            ribbon(vertices, ax + dx * start / total, ay + dy * start / total, az + dz * start / total,
                ax + dx * end / total, ay + dy * end / total, az + dz * end / total, color, thickness);
        }
    }

    private static void ribbon(VertexConsumer vertices, double ax, double ay, double az, double bx, double by, double bz,
                               int color, float thickness) {
        double startDepth = depth(ax, ay, az);
        double endDepth = depth(bx, by, bz);
        if (startDepth < NEAR_PLANE && endDepth < NEAR_PLANE) return;
        if (startDepth < NEAR_PLANE) {
            double fraction = (NEAR_PLANE - startDepth) / (endDepth - startDepth);
            ax += (bx - ax) * fraction;
            ay += (by - ay) * fraction;
            az += (bz - az) * fraction;
        } else if (endDepth < NEAR_PLANE) {
            double fraction = (NEAR_PLANE - endDepth) / (startDepth - endDepth);
            bx += (ax - bx) * fraction;
            by += (ay - by) * fraction;
            bz += (az - bz) * fraction;
        }
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        if (dx * dx + dy * dy + dz * dz < EPSILON) return;
        billboardOffset(dx, dy, dz, ax, ay, az, thickness);
        double firstX = offsetX;
        double firstY = offsetY;
        double firstZ = offsetZ;
        billboardOffset(dx, dy, dz, bx, by, bz, thickness);
        quad(vertices, ax + firstX, ay + firstY, az + firstZ, bx + offsetX, by + offsetY, bz + offsetZ,
            bx - offsetX, by - offsetY, bz - offsetZ, ax - firstX, ay - firstY, az - firstZ, color);
    }

    private static void billboardOffset(double dx, double dy, double dz, double x, double y, double z, float thickness) {
        double nx = dy * z - dz * y;
        double ny = dz * x - dx * z;
        double nz = dx * y - dy * x;
        double along = nx * forwardX + ny * forwardY + nz * forwardZ;
        double cx = nx - along * forwardX;
        double cy = ny - along * forwardY;
        double cz = nz - along * forwardZ;
        double lengthSquared = cx * cx + cy * cy + cz * cz;
        if (lengthSquared < EPSILON) {
            offsetX = offsetY = offsetZ = 0;
            return;
        }
        double distance = Math.max(depth(x, y, z), NEAR_PLANE);
        if (thinWithDistance) {
            double minimum = Math.min(1, 1 / (thickness * VANILLA_WIDTH));
            distance = Math.max(Math.min(distance, 4), distance * minimum);
        }
        double scale = thickness * ribbonScale * distance / Math.sqrt(lengthSquared);
        offsetX = cx * scale;
        offsetY = cy * scale;
        offsetZ = cz * scale;
    }

    private static double depth(double x, double y, double z) {
        return x * forwardX + y * forwardY + z * forwardZ;
    }

    private static boolean setClamp(Hitbox.Style style, Box b) {
        float thickness = Math.max(style.outline().enabled() ? style.outline().thickness() : 0,
            style.eyeHeight().enabled() ? style.eyeHeight().thickness() : 0);
        double centerDepth = depth((b.minX + b.maxX) * 0.5, (b.minY + b.maxY) * 0.5, (b.minZ + b.maxZ) * 0.5);
        double extent = ((b.maxX - b.minX) * Math.abs(forwardX) + (b.maxY - b.minY) * Math.abs(forwardY)
            + (b.maxZ - b.minZ) * Math.abs(forwardZ)) * 0.5;
        double far = centerDepth + extent;
        double margin = Math.max(thickness * ribbonScale * far, 0);
        double boxFar = far + margin;
        double boxNear = centerDepth - extent - margin;
        double target = Math.max(boxNear - 0.5 * (Math.abs(forwardX) + Math.abs(forwardY) + Math.abs(forwardZ)), NEAR_PLANE);
        if (boxFar <= target) return false;
        clampInvTarget = 1 / target;
        clampInvFar = 1 / boxFar;
        double span = 1 / Math.max(boxNear, NEAR_PLANE) - clampInvFar;
        clampSquash = span > 0 ? Math.min(1, (1 / NEAR_PLANE - clampInvTarget) / span) : 1;
        return !pullCrossesBlock(b, target / boxFar);
    }

    private static boolean pullCrossesBlock(Box bounds, double minimumScale) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) return true;
        BOX_MIN[0] = bounds.minX;
        BOX_MIN[1] = bounds.minY;
        BOX_MIN[2] = bounds.minZ;
        BOX_MAX[0] = bounds.maxX;
        BOX_MAX[1] = bounds.maxY;
        BOX_MAX[2] = bounds.maxZ;
        int x0 = MathHelper.floor(Math.min(bounds.minX, bounds.minX * minimumScale) + cameraX) - 1;
        int y0 = MathHelper.floor(Math.min(bounds.minY, bounds.minY * minimumScale) + cameraY) - 1;
        int z0 = MathHelper.floor(Math.min(bounds.minZ, bounds.minZ * minimumScale) + cameraZ) - 1;
        int x1 = MathHelper.floor(Math.max(bounds.maxX, bounds.maxX * minimumScale) + cameraX) + 1;
        int y1 = MathHelper.floor(Math.max(bounds.maxY, bounds.maxY * minimumScale) + cameraY) + 1;
        int z1 = MathHelper.floor(Math.max(bounds.maxZ, bounds.maxZ * minimumScale) + cameraZ) + 1;
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) {
            var state = client.world.getBlockState(SCAN_POS.set(x, y, z));
            if (state.isAir()) continue;
            Box block;
            if (state.hasBlockEntity()) {
                block = new Box(-1, -1, -1, 2, 2, 2);
            } else if (state.isOpaque() && state.getFluidState().isEmpty()) {
                var shape = state.getOutlineShape(client.world, SCAN_POS);
                block = shape.isEmpty() ? new Box(0, 0, 0, 1, 1, 1) : shape.getBoundingBox();
            } else {
                block = new Box(0, 0, 0, 1, 1, 1);
            }
            BLOCK_MIN[0] = x + block.minX - cameraX + CONTACT;
            BLOCK_MIN[1] = y + block.minY - cameraY + CONTACT;
            BLOCK_MIN[2] = z + block.minZ - cameraZ + CONTACT;
            BLOCK_MAX[0] = x + block.maxX - cameraX - CONTACT;
            BLOCK_MAX[1] = y + block.maxY - cameraY - CONTACT;
            BLOCK_MAX[2] = z + block.maxZ - cameraZ - CONTACT;
            if (sweepHitsBlock(minimumScale)) return true;
        }
        return false;
    }

    private static boolean sweepHitsBlock(double minimumScale) {
        double low = 1;
        double high = 1 / minimumScale;
        for (int axis = 0; axis < 3; axis++) {
            double a = BLOCK_MIN[axis];
            double b = BLOCK_MAX[axis];
            if (a > 0) high = Math.min(high, BOX_MAX[axis] / a);
            else if (a < 0) low = Math.max(low, BOX_MAX[axis] / a);
            else if (BOX_MAX[axis] <= 0) return false;
            if (b > 0) low = Math.max(low, BOX_MIN[axis] / b);
            else if (b < 0) high = Math.min(high, BOX_MIN[axis] / b);
            else if (BOX_MIN[axis] >= 0) return false;
        }
        return low < high;
    }

    private static double depthScale(double x, double y, double z) {
        double depth = depth(x, y, z);
        if (depth <= NEAR_PLANE) return 1;
        return 1 / ((clampInvTarget + (1 / depth - clampInvFar) * clampSquash) * depth);
    }

    private static void fillBox(VertexConsumer vertices, Box b, int color) {
        if ((color >>> 24) == 0) return;
        quad(vertices, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, b.minX, b.minY, b.maxZ, color);
        quad(vertices, b.minX, b.maxY, b.minZ, b.minX, b.maxY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.maxY, b.minZ, color);
        quad(vertices, b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.minY, b.minZ, color);
        quad(vertices, b.minX, b.minY, b.maxZ, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ, color);
        quad(vertices, b.minX, b.minY, b.minZ, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, b.minX, b.maxY, b.minZ, color);
        quad(vertices, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.minY, b.maxZ, color);
    }

    private static void quad(VertexConsumer vertices, double x1, double y1, double z1, double x2, double y2, double z2,
                             double x3, double y3, double z3, double x4, double y4, double z4, int color) {
        HitboxFog.Vertex a = new HitboxFog.Vertex(x1, y1, z1);
        HitboxFog.Vertex b = new HitboxFog.Vertex(x2, y2, z2);
        HitboxFog.Vertex c = new HitboxFog.Vertex(x3, y3, z3);
        HitboxFog.Vertex d = new HitboxFog.Vertex(x4, y4, z4);
        if (!HitboxFog.crossesCut(a, b, c, d)) {
            vertex(vertices, a, color);
            vertex(vertices, b, color);
            vertex(vertices, c, color);
            vertex(vertices, d, color);
            return;
        }
        List<List<HitboxFog.Vertex>> pieces = HitboxFog.clip(a, b, c, d);
        for (List<HitboxFog.Vertex> polygon : pieces) {
            for (int index = 1; index + 1 < polygon.size(); index += 2) {
                vertex(vertices, polygon.getFirst(), color);
                vertex(vertices, polygon.get(index), color);
                vertex(vertices, polygon.get(index + 1), color);
                vertex(vertices, polygon.get(Math.min(index + 2, polygon.size() - 1)), color);
            }
        }
    }

    private static void vertex(VertexConsumer vertices, HitboxFog.Vertex vertex, int color) {
        double scale = clamping ? depthScale(vertex.x(), vertex.y(), vertex.z()) : 1;
        vertices.vertex((float) (vertex.x() * scale), (float) (vertex.y() * scale), (float) (vertex.z() * scale))
            .color(HitboxFog.color(vertex, color));
    }
}
