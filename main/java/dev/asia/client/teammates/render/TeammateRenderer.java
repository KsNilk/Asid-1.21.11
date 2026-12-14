package dev.asia.client.teammates.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.asia.client.nickname.Nickname;
import dev.asia.client.teammates.Teammates;
import dev.asia.client.teammates.model.InterpolatedLocation;
import dev.asia.client.teammates.model.Teammate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.awt.Color;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class TeammateRenderer {
    private static final MinecraftClient CLIENT = MinecraftClient.getInstance();
    private static final float ARROW_HALF_SIZE = 0.15F;
    private static final Map<UUID, LabelCache> LABELS = new HashMap<>();
    private static final List<Marker> MARKERS = new ArrayList<>();
    private static BufferAllocator allocator;
    private static VertexConsumerProvider.Immediate buffers;
    private static GpuBuffer noFogBuffer;
    private static volatile boolean reloadPending;

    private record Marker(Teammate teammate, InterpolatedLocation location, double distance, double cameraDistanceSquared) {
    }

    private static final RenderPipeline POSITION_COLOR_TRIANGLE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
            .withLocation(Identifier.of("asia", "pipeline/teammate_marker"))
            .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.TRIANGLES)
            .withBlend(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ONE, DestFactor.ZERO))
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false)
            .build()
    );

    private static final RenderLayer ARROW_RENDER_LAYER = RenderLayer.of("asia_teammate_marker",
        RenderSetup.builder(POSITION_COLOR_TRIANGLE).expectedBufferSize(256).translucent().build());

    private TeammateRenderer() {
    }

    public static void initialize() {
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return Identifier.of("asia", "teammate_labels");
            }

            @Override
            public void reload(ResourceManager manager) {
                reloadPending = true;
            }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> close());
    }

    public static void clearCache() {
        LABELS.clear();
    }

    public static void render(MatrixStack matrices, Camera camera, Map<UUID, Teammate> teammates, double tickDelta) {
        if (CLIENT.player == null || CLIENT.world == null || CLIENT.textRenderer == null
            || !Teammates.enabled() || teammates.isEmpty()) return;
        if (reloadPending) {
            LABELS.clear();
            reloadPending = false;
        }
        LABELS.keySet().retainAll(teammates.keySet());
        MARKERS.clear();
        Vec3d cameraPos = camera.getCameraPos();
        double playerX = CLIENT.player.getX();
        double playerY = CLIENT.player.getY();
        double playerZ = CLIENT.player.getZ();
        double hideDistance = Teammates.hideDistance();
        double hideDistanceSquared = hideDistance * hideDistance;
        String currentWorld = CLIENT.world.getRegistryKey().getValue().getPath();
        long currentTime = System.currentTimeMillis();
        for (Teammate teammate : teammates.values()) {
            if (teammate.getPlayerId().equals(CLIENT.player.getUuid()) || !currentWorld.equals(teammate.getWorldName())) continue;
            InterpolatedLocation location = getLocation(teammate, currentTime, tickDelta);
            double distanceSquared = squaredDistance(location, playerX, playerY, playerZ);
            if (distanceSquared <= hideDistanceSquared) continue;
            MARKERS.add(new Marker(teammate, location, Math.sqrt(distanceSquared),
                squaredDistance(location, cameraPos.x, cameraPos.y, cameraPos.z)));
        }
        if (MARKERS.isEmpty()) return;
        MARKERS.sort(Comparator.comparingDouble(Marker::cameraDistanceSquared).reversed());

        ensureBuffers();
        float markerScale = Teammates.markerScale();
        double height = 2.0D + Teammates.heightOffset();
        boolean showDistance = Teammates.showDistance();
        boolean nicknameEnabled = Nickname.enabled();
        GpuBufferSlice originalFog = RenderSystem.getShaderFog();
        RenderSystem.setShaderFog(noFogBuffer.slice());
        try {
            for (Marker marker : MARKERS) {
                renderMarker(matrices, camera, cameraPos, marker, markerScale, height, showDistance, nicknameEnabled);
            }
        } finally {
            try {
                buffers.draw();
            } finally {
                RenderSystem.setShaderFog(originalFog);
                MARKERS.clear();
            }
        }
    }

    private static void ensureBuffers() {
        if (buffers == null) {
            allocator = new BufferAllocator(4096);
            buffers = VertexConsumerProvider.immediate(allocator);
        }
        if (noFogBuffer == null) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer data = stack.calloc(FogRenderer.FOG_UBO_SIZE);
                Std140Builder.intoBuffer(data).putVec4(0, 0, 0, 0)
                    .putFloat(Float.MAX_VALUE).putFloat(Float.MAX_VALUE)
                    .putFloat(Float.MAX_VALUE).putFloat(Float.MAX_VALUE)
                    .putFloat(Float.MAX_VALUE).putFloat(Float.MAX_VALUE);
                data.rewind();
                noFogBuffer = RenderSystem.getDevice().createBuffer(() -> "Asia teammate fog", GpuBuffer.USAGE_UNIFORM, data);
            }
        }
    }

    private static void renderMarker(MatrixStack matrices, Camera camera, Vec3d cameraPos, Marker marker,
                                     float markerScale, double height, boolean showDistance, boolean nicknameEnabled) {
        Teammate teammate = marker.teammate();
        InterpolatedLocation location = marker.location();
        LabelCache label = LABELS.computeIfAbsent(teammate.getPlayerId(), id -> new LabelCache());
        label.updateName(teammate, nicknameEnabled);
        matrices.push();
        try {
            matrices.translate(location.x() - cameraPos.x, location.y() + height - cameraPos.y, location.z() - cameraPos.z);
            matrices.multiply(camera.getRotation());
            float scale = markerScale * (float) Math.max(1.0D, marker.distance() / 10.0D);
            matrices.scale(scale, scale, scale);
            if (label.displayName != null) drawText(matrices, label.displayName, label.nameWidth, -30, false);
            drawArrow(matrices, teammate.getMarkerColor());
            if (showDistance) {
                Text distanceText = teammate.getDistanceText(marker.distance());
                if (distanceText != label.distanceText) {
                    label.distanceText = distanceText;
                    label.distanceWidth = CLIENT.textRenderer.getWidth(distanceText);
                }
                drawText(matrices, distanceText, label.distanceWidth, -20, true);
            }
        } finally {
            matrices.pop();
        }
    }

    private static void drawArrow(MatrixStack matrices, Color color) {
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        VertexConsumer vertices = buffers.getBuffer(ARROW_RENDER_LAYER);
        float red = color.getRed() / 255.0F;
        float green = color.getGreen() / 255.0F;
        float blue = color.getBlue() / 255.0F;
        float alpha = color.getAlpha() / 255.0F;
        vertices.vertex(matrix, -ARROW_HALF_SIZE, ARROW_HALF_SIZE, 0).color(red, green, blue, alpha);
        vertices.vertex(matrix, 0, -ARROW_HALF_SIZE, 0).color(red, green, blue, alpha);
        vertices.vertex(matrix, ARROW_HALF_SIZE, ARROW_HALF_SIZE, 0).color(red, green, blue, alpha);
    }

    private static void drawText(MatrixStack matrices, Text text, int width, int y, boolean shadow) {
        matrices.push();
        try {
            matrices.scale(0.015F, -0.015F, 0.015F);
            CLIENT.textRenderer.draw(text, -width * 0.5F, y, 0xFFFFFFFF, shadow,
                matrices.peek().getPositionMatrix(), buffers, TextRenderer.TextLayerType.SEE_THROUGH, 0, 15728880);
        } finally {
            matrices.pop();
        }
    }

    private static double squaredDistance(InterpolatedLocation location, double x, double y, double z) {
        double dx = location.x() - x;
        double dy = location.y() - y;
        double dz = location.z() - z;
        return dx * dx + dy * dy + dz * dz;
    }

    private static InterpolatedLocation getLocation(Teammate teammate, long currentTime, double tickDelta) {
        if (CLIENT.world.getEntity(teammate.getPlayerId()) instanceof PlayerEntity player) {
            return InterpolatedLocation.fromPlayer(player, tickDelta);
        }
        return InterpolatedLocation.fromTeammate(teammate, currentTime);
    }

    private static void close() {
        LABELS.clear();
        MARKERS.clear();
        if (allocator != null) {
            allocator.close();
            allocator = null;
            buffers = null;
        }
        if (noFogBuffer != null) {
            noFogBuffer.close();
            noFogBuffer = null;
        }
    }

    private static final class LabelCache {
        private Text sourceName;
        private Text displayName;
        private int nicknameVersion;
        private int nameWidth;
        private Text distanceText;
        private int distanceWidth;

        private void updateName(Teammate teammate, boolean nicknameEnabled) {
            Text source = teammate.getDisplayName();
            int version = nicknameEnabled ? Nickname.version() : 0;
            if (version == nicknameVersion && (source == sourceName || source != null && source.equals(sourceName))) {
                sourceName = source;
                return;
            }
            sourceName = source;
            displayName = source;
            if (source != null && nicknameEnabled) {
                var network = CLIENT.getNetworkHandler();
                var entry = network == null ? null : network.getPlayerListEntry(teammate.getPlayerId());
                String username = entry == null ? source.getString() : entry.getProfile().name();
                displayName = Nickname.player(source, teammate.getPlayerId(), username);
            }
            nicknameVersion = nicknameEnabled ? Nickname.version() : 0;
            nameWidth = displayName == null ? 0 : CLIENT.textRenderer.getWidth(displayName);
        }
    }
}
