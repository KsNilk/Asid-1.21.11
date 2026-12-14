package dev.asia.client.hud;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.RawProjectionMatrix;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import org.joml.Matrix4f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public final class VanillaHudTextRenderer {
    private static final List<Line> LINES = new ArrayList<>();
    private static BufferAllocator allocator;
    private static VertexConsumerProvider.Immediate buffers;
    private static RawProjectionMatrix projection;

    private record Line(String text, float x, float y, float scale, int color, boolean shadow,
                        float clipX, float clipY, float clipWidth, float clipHeight) {
    }

    private VanillaHudTextRenderer() {
    }

    public static void clear() {
        LINES.clear();
    }

    public static boolean hasText() {
        return !LINES.isEmpty();
    }

    public static Runnable takeQueuedText() {
        List<Line> queued = List.copyOf(LINES);
        LINES.clear();
        return () -> LINES.addAll(queued);
    }

    static float width(String text, float size) {
        return MinecraftClient.getInstance().textRenderer.getWidth(text) * scale(size);
    }

    static float lineHeight(float size) {
        return MinecraftClient.getInstance().textRenderer.fontHeight * scale(size);
    }

    static void draw(String text, float x, float top, Color color, float size, NvgText.Align align, boolean shadow) {
        draw(text, x, top, color, size, align, shadow, 0, 0, -1, -1);
    }

    static void draw(String text, float x, float top, Color color, float size, NvgText.Align align, boolean shadow,
                     float clipX, float clipY, float clipWidth, float clipHeight) {
        if (text.isEmpty() || color.getAlpha() == 0) return;
        float left = switch (align) {
            case LEFT -> x;
            case CENTER -> x - width(text, size) * .5F;
            case RIGHT -> x - width(text, size);
        };
        LINES.add(new Line(text, left, top, scale(size), color.getRGB(), shadow,
            clipX, clipY, clipWidth, clipHeight));
    }

    public static void render(MinecraftClient client) {
        if (LINES.isEmpty()) return;
        if (buffers == null) {
            allocator = new BufferAllocator(16384);
            buffers = VertexConsumerProvider.immediate(allocator);
            projection = new RawProjectionMatrix("Asia HUD font");
        }
        var window = client.getWindow();
        var savedProjection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType savedType = RenderSystem.getProjectionType();
        var savedColorTarget = RenderSystem.outputColorTextureOverride;
        var savedDepthTarget = RenderSystem.outputDepthTextureOverride;
        var savedScissor = RenderSystem.getScissorStateForRenderTypeDraws();
        boolean scissorEnabled = savedScissor.isEnabled();
        int scissorX = savedScissor.getX();
        int scissorY = savedScissor.getY();
        int scissorWidth = savedScissor.getWidth();
        int scissorHeight = savedScissor.getHeight();
        var matrices = RenderSystem.getModelViewStack();
        matrices.pushMatrix().identity();
        try {
            RenderSystem.outputColorTextureOverride = client.getFramebuffer().getColorAttachmentView();
            RenderSystem.outputDepthTextureOverride = client.getFramebuffer().getDepthAttachmentView();
            RenderSystem.setProjectionMatrix(projection.set(new Matrix4f().setOrtho(
                0, window.getScaledWidth(), window.getScaledHeight(), 0, -1000, 1000)), ProjectionType.ORTHOGRAPHIC);
            float pixelScale = window.getFramebufferWidth() / (float) window.getScaledWidth();
            for (Line line : LINES) {
                if (line.clipWidth() >= 0) {
                    int left = Math.round(line.clipX() * pixelScale);
                    int bottom = Math.round((window.getScaledHeight() - line.clipY() - line.clipHeight()) * pixelScale);
                    RenderSystem.enableScissorForRenderTypeDraws(left, bottom,
                        Math.round(line.clipWidth() * pixelScale), Math.round(line.clipHeight() * pixelScale));
                } else {
                    RenderSystem.disableScissorForRenderTypeDraws();
                }
                Matrix4f transform = new Matrix4f().translation(line.x(), line.y(), 0).scale(line.scale());
                client.textRenderer.draw(line.text(), 0, 0, line.color(), line.shadow(), transform,
                    buffers, TextRenderer.TextLayerType.SEE_THROUGH, 0, 15728880);
                buffers.draw();
            }
        } finally {
            if (scissorEnabled) RenderSystem.enableScissorForRenderTypeDraws(scissorX, scissorY, scissorWidth, scissorHeight);
            else RenderSystem.disableScissorForRenderTypeDraws();
            matrices.popMatrix();
            RenderSystem.outputColorTextureOverride = savedColorTarget;
            RenderSystem.outputDepthTextureOverride = savedDepthTarget;
            if (savedProjection != null) RenderSystem.setProjectionMatrix(savedProjection, savedType);
            LINES.clear();
        }
    }

    private static float scale(float size) {
        return size / 9.0F;
    }
}
