package dev.asia.client.waypoint;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class WaypointRenderer {
    private static final RenderStateDataKey<List<Label>> LABELS = RenderStateDataKey.create(() -> "asia_waypoints");
    private static BufferAllocator allocator;
    private static VertexConsumerProvider.Immediate buffers;

    private record Label(String name, long distance, double x, double y, double z, float scale) {
    }

    private WaypointRenderer() {
    }

    public static void initialize() {
        WorldRenderEvents.END_EXTRACTION.register(WaypointRenderer::extract);
        WorldRenderEvents.END_MAIN.register(WaypointRenderer::render);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            if (allocator != null) {
                allocator.close();
                allocator = null;
                buffers = null;
            }
        });
    }

    private static void extract(WorldExtractionContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientModule module = AsiaClient.get() == null ? null : AsiaClient.get().modules().get("waypoint");
        if (module == null || !module.enabled() || client.player == null || client.world == null
            || client.options.hudHidden || !context.camera().isReady()) {
            context.worldState().setData(LABELS, List.of());
            return;
        }

        Vec3d camera = context.camera().getCameraPos();
        float moduleScale = MathHelper.clamp((float) module.number("Scale", 0.5D), 0.1F, 3.0F);
        double maximumDistance = Math.max(1.0D, client.options.getViewDistance().getValue() * 12.8D);
        List<Label> labels = new ArrayList<>();
        for (Waypoint waypoint : WaypointManager.visible(client)) {
            double x = waypoint.x() - camera.x;
            double y = waypoint.y() - camera.y;
            double z = waypoint.z() - camera.z;
            double cameraDistance = Math.hypot(Math.hypot(x, y), z);
            double distance = Math.hypot(Math.hypot(waypoint.x() - client.player.getX(),
                waypoint.y() - client.player.getY()), waypoint.z() - client.player.getZ());
            if (!Double.isFinite(cameraDistance) || !Double.isFinite(distance)) continue;
            double scaledDistance = distance;
            if (cameraDistance > maximumDistance) {
                double ratio = maximumDistance / cameraDistance;
                x *= ratio;
                y *= ratio;
                z *= ratio;
                scaledDistance *= ratio;
            }

            double distanceFactor = Math.max(2.0D, scaledDistance / 3.0D);
            double height = 2.0D + distanceFactor / 6.0D + 0.325F;
            float scale = (float) (0.016666668D * distanceFactor * moduleScale);
            labels.add(new Label(waypoint.name(), Math.round(distance), x, y + height, z, scale));
        }
        labels.sort(Comparator.comparingLong(Label::distance).reversed());
        context.worldState().setData(LABELS, List.copyOf(labels));
    }

    private static void render(WorldRenderContext context) {
        List<Label> labels = context.worldState().getData(LABELS);
        if (labels == null || labels.isEmpty()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.textRenderer == null) return;
        if (buffers == null) {
            allocator = new BufferAllocator(4096);
            buffers = VertexConsumerProvider.immediate(allocator);
        }

        MatrixStack matrices = new MatrixStack();
        TextRenderer textRenderer = client.textRenderer;
        for (Label label : labels) {
            matrices.push();
            matrices.translate(label.x(), label.y(), label.z());
            matrices.multiply(context.worldState().cameraRenderState.orientation);
            matrices.scale(label.scale(), -label.scale(), label.scale());
            Text text = Text.literal(label.name() + " [")
                .append(Text.literal(Long.toString(label.distance())).formatted(Formatting.GRAY))
                .append(Text.literal("]"));
            textRenderer.draw(text, -textRenderer.getWidth(text) * 0.5F + 0.5F, -0.5F, 0xFFFFFFFF, true,
                matrices.peek().getPositionMatrix(), buffers, TextRenderer.TextLayerType.SEE_THROUGH,
                0x32000000, 15728880);
            buffers.draw();
            matrices.pop();
        }
    }
}
