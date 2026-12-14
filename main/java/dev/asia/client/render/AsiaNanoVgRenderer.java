package dev.asia.client.render;

import com.github.noamm9.nvgrenderer.nvg.NVG;
import com.mojang.blaze3d.opengl.GlConst;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.asia.client.AsiaClient;
import dev.asia.client.coolite.CooldownHud;
import dev.asia.client.hud.AsiaHud;
import dev.asia.client.hud.VanillaHudTextRenderer;
import dev.asia.client.module.ClientModule;
import dev.asia.client.notification.AsiaNotificationManager;
import dev.asia.client.sprint.SprintHud;
import dev.asia.client.ui.AsiaClickGuiScreen;
import dev.asia.client.ui.HitColorScreen;
import dev.asia.client.ui.HitboxScreen;
import dev.asia.client.ui.PvpClickGuiScreen;
import dev.asia.client.ui.WaypointScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GlBackend;
import net.minecraft.client.texture.GlTexture;
import net.minecraft.client.util.Window;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryStack;

import java.nio.IntBuffer;

public final class AsiaNanoVgRenderer {
    private static final HudInformationCache HUD_INFORMATION_CACHE = new HudInformationCache();

    private AsiaNanoVgRenderer() {
    }

    public static void closeHudCache() {
        HUD_INFORMATION_CACHE.close();
    }

    public static void renderFrame(MinecraftClient client) {
        VanillaHudTextRenderer.clear();
        PvpGlassRenderer.trackCamera(client.world == null ? null : client.getCameraEntity());
        Window window = client.getWindow();
        Framebuffer framebuffer = client.getFramebuffer();
        if (window.getFramebufferWidth() <= 0
            || window.getFramebufferHeight() <= 0
            || window.getScaledWidth() <= 0
            || window.getScaledHeight() <= 0
            || framebuffer.textureWidth <= 0
            || framebuffer.textureHeight <= 0) {
            return;
        }

        AsiaClickGuiScreen clickGui = client.currentScreen instanceof AsiaClickGuiScreen screen ? screen : null;
        PvpClickGuiScreen pvpGui = client.currentScreen instanceof PvpClickGuiScreen screen ? screen : null;
        HitColorScreen hitColor = client.currentScreen instanceof HitColorScreen screen ? screen : null;
        HitboxScreen hitbox = client.currentScreen instanceof HitboxScreen screen ? screen : null;
        WaypointScreen waypoints = client.currentScreen instanceof WaypointScreen screen ? screen : null;
        boolean renderHud = client.world != null
            && client.player != null
            && AsiaClient.get().config().hudEnabled;
        ClientModule hud = AsiaClient.get().modules().get("hud");
        if (!renderHud || hud == null || !hud.enabled() || !hud.setting(AsiaHud.CACHING_SETTING, false)) {
            closeHudCache();
        }
        boolean editingHud = (clickGui != null || pvpGui != null) && AsiaHud.isEditorMode();
        boolean renderNotifications = AsiaNotificationManager.shouldRender(editingHud);
        if (clickGui == null && pvpGui == null && hitColor == null && hitbox == null && waypoints == null && !renderHud && !renderNotifications) {
            return;
        }

        if (!(framebuffer.getColorAttachment() instanceof GlTexture colorTexture)
            || !(RenderSystem.getDevice() instanceof GlBackend backend)) {
            return;
        }

        if (renderNotifications) AsiaNotificationManager.prepareTextures();
        GlState state = GlState.capture();
        try {
            int framebufferId = colorTexture.getOrCreateFramebuffer(
                backend.getBufferManager(), framebuffer.getDepthAttachment()
            );
            if (framebufferId <= 0) return;

            float devicePixelRatio = framebuffer.textureWidth / (float) window.getScaledWidth();
            NVG nvg = NVG.INSTANCE;
            long context = nvg.getVg();
            String sprintText = SprintHud.text(client, false);
            boolean cacheInformation = renderHud && AsiaHud.canCacheInformation(client, hud, sprintText)
                && HUD_INFORMATION_CACHE.update(nvg, client, hud, framebuffer.textureWidth, framebuffer.textureHeight,
                    sprintText, () -> bindNanoVgFramebuffer(framebuffer, framebufferId));
            if (!cacheInformation) {
                HUD_INFORMATION_CACHE.invalidate();
                AsiaHud.prepareInformationFont();
            }
            bindNanoVgFramebuffer(framebuffer, framebufferId);
            boolean drawPvpGlass = pvpGui != null && pvpGui.shouldRenderGlass();
            if (drawPvpGlass) pvpGui.beginRenderFrame();
            NanoVG.nvgBeginFrame(context, window.getScaledWidth(), window.getScaledHeight(), devicePixelRatio);
            try {
                NanoVG.nvgTextAlign(context, NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_BASELINE);
                if (hitColor != null) {
                    hitColor.renderNanoVg(nvg, (int) client.mouse.getScaledX(window), (int) client.mouse.getScaledY(window));
                } else if (hitbox != null) {
                    hitbox.renderNanoVg(nvg, (int) client.mouse.getScaledX(window), (int) client.mouse.getScaledY(window));
                } else if (waypoints != null) {
                    waypoints.renderNanoVg(nvg, (int) client.mouse.getScaledX(window), (int) client.mouse.getScaledY(window));
                } else if (pvpGui != null) {
                    AsiaHud.render(nvg, AsiaClient.get().modules());
                    CooldownHud.renderText(nvg);
                    if (!drawPvpGlass) {
                        state = flushHudText(client, framebuffer, framebufferId, context, devicePixelRatio, state);
                        pvpGui.renderNanoVg(nvg, (int) client.mouse.getScaledX(window), (int) client.mouse.getScaledY(window), false);
                    }
                } else if (clickGui != null) {
                    AsiaHud.render(nvg, AsiaClient.get().modules());
                    CooldownHud.renderText(nvg);
                    state = flushHudText(client, framebuffer, framebufferId, context, devicePixelRatio, state);
                    int mouseX = (int) client.mouse.getScaledX(window);
                    int mouseY = (int) client.mouse.getScaledY(window);
                    clickGui.renderNanoVg(nvg, mouseX, mouseY);
                } else if (renderHud) {
                    AsiaHud.render(nvg, AsiaClient.get().modules(), cacheInformation ? HUD_INFORMATION_CACHE::draw : null);
                    CooldownHud.renderText(nvg);
                }
            } finally {
                NanoVG.nvgEndFrame(context);
            }
            if (VanillaHudTextRenderer.hasText()) {
                state.restore();
                VanillaHudTextRenderer.render(client);
                state = GlState.capture();
            }
            if (drawPvpGlass) {
                // Sample after both HUD renderers have flushed, before the PvP window draws over them.
                bindNanoVgFramebuffer(framebuffer, framebufferId);
                double mouseX = client.mouse.getScaledX(window);
                double mouseY = client.mouse.getScaledY(window);
                boolean glassRendered = PvpGlassRenderer.capture(framebufferId, framebuffer.textureWidth,
                    framebuffer.textureHeight, window.getScaledWidth(), window.getScaledHeight());
                if (glassRendered) {
                    PvpGlassRenderer.lightAt((float) mouseX, (float) mouseY);
                    pvpGui.renderGlassBackdrop();
                }
                NanoVG.nvgBeginFrame(context, window.getScaledWidth(), window.getScaledHeight(), devicePixelRatio);
                try {
                    NanoVG.nvgTextAlign(context, NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_BASELINE);
                    pvpGui.renderNanoVg(nvg, (int) mouseX, (int) mouseY, glassRendered);
                } finally {
                    NanoVG.nvgEndFrame(context);
                }
            }
            if (renderNotifications) {
                AsiaNotificationManager.render(
                    window.getScaledWidth(), window.getScaledHeight(), clickGui != null || pvpGui != null, editingHud
                );
            }
        } finally {
            state.restore();
        }
    }

    private static void bindNanoVgFramebuffer(Framebuffer framebuffer, int framebufferId) {
        GlStateManager._glBindFramebuffer(GlConst.GL_FRAMEBUFFER, framebufferId);
        GlStateManager._viewport(0, 0, framebuffer.textureWidth, framebuffer.textureHeight);
        GlStateManager._disableScissorTest();
        GlStateManager._disableDepthTest();
        GlStateManager._disableCull();
        GlStateManager._enableBlend();
        GlStateManager._blendFuncSeparate(770, 771, 1, 0);
        GL33C.glBindSampler(0, 0);
    }

    private static GlState flushHudText(MinecraftClient client, Framebuffer framebuffer, int framebufferId,
                                        long context, float devicePixelRatio, GlState previousState) {
        if (!VanillaHudTextRenderer.hasText()) return previousState;
        NanoVG.nvgEndFrame(context);
        GlState nextState;
        try {
            previousState.restore();
            VanillaHudTextRenderer.render(client);
            nextState = GlState.capture();
        } finally {
            bindNanoVgFramebuffer(framebuffer, framebufferId);
            NanoVG.nvgBeginFrame(context, client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight(), devicePixelRatio);
            NanoVG.nvgTextAlign(context, NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_BASELINE);
        }
        return nextState;
    }

    private record GlState(
        int readFramebuffer,
        int drawFramebuffer,
        int viewportX,
        int viewportY,
        int viewportWidth,
        int viewportHeight,
        int scissorX,
        int scissorY,
        int scissorWidth,
        int scissorHeight,
        int activeTexture,
        int textureUnit0Binding,
        int sampler,
        int program,
        int vertexArray,
        int arrayBuffer,
        int blendSrcRgb,
        int blendDstRgb,
        int blendSrcAlpha,
        int blendDstAlpha,
        boolean scissorEnabled,
        boolean depthEnabled,
        boolean cullEnabled,
        boolean blendEnabled
    ) {
        private static GlState capture() {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer viewport = stack.mallocInt(4);
                IntBuffer scissor = stack.mallocInt(4);
                GL11C.glGetIntegerv(GL11C.GL_VIEWPORT, viewport);
                GL11C.glGetIntegerv(GL11C.GL_SCISSOR_BOX, scissor);
                int activeTexture = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
                GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
                int textureUnit0Binding = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
                GL13C.glActiveTexture(activeTexture);
                return new GlState(
                    GL11C.glGetInteger(GL30C.GL_READ_FRAMEBUFFER_BINDING),
                    GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING),
                    viewport.get(0), viewport.get(1), viewport.get(2), viewport.get(3),
                    scissor.get(0), scissor.get(1), scissor.get(2), scissor.get(3),
                    activeTexture,
                    textureUnit0Binding,
                    GL33C.glGetIntegeri(GL33C.GL_SAMPLER_BINDING, 0),
                    GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM),
                    GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING),
                    GL11C.glGetInteger(GL15C.GL_ARRAY_BUFFER_BINDING),
                    GL11C.glGetInteger(GL14C.GL_BLEND_SRC_RGB),
                    GL11C.glGetInteger(GL14C.GL_BLEND_DST_RGB),
                    GL11C.glGetInteger(GL14C.GL_BLEND_SRC_ALPHA),
                    GL11C.glGetInteger(GL14C.GL_BLEND_DST_ALPHA),
                    GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST),
                    GL11C.glIsEnabled(GL11C.GL_DEPTH_TEST),
                    GL11C.glIsEnabled(GL11C.GL_CULL_FACE),
                    GL11C.glIsEnabled(GL11C.GL_BLEND)
                );
            }
        }

        private void restore() {
            GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, readFramebuffer);
            GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
            GlStateManager._viewport(viewportX, viewportY, viewportWidth, viewportHeight);
            GlStateManager._scissorBox(scissorX, scissorY, scissorWidth, scissorHeight);
            if (scissorEnabled) GlStateManager._enableScissorTest();
            else GlStateManager._disableScissorTest();
            if (scissorEnabled) GL11C.glEnable(GL11C.GL_SCISSOR_TEST);
            else GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
            if (depthEnabled) GlStateManager._enableDepthTest();
            else GlStateManager._disableDepthTest();
            if (depthEnabled) GL11C.glEnable(GL11C.GL_DEPTH_TEST);
            else GL11C.glDisable(GL11C.GL_DEPTH_TEST);
            if (cullEnabled) GlStateManager._enableCull();
            else GlStateManager._disableCull();
            if (cullEnabled) GL11C.glEnable(GL11C.GL_CULL_FACE);
            else GL11C.glDisable(GL11C.GL_CULL_FACE);
            if (blendEnabled) GlStateManager._enableBlend();
            else GlStateManager._disableBlend();
            if (blendEnabled) GL11C.glEnable(GL11C.GL_BLEND);
            else GL11C.glDisable(GL11C.GL_BLEND);
            GlStateManager._blendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
            GL14C.glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
            GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
            GlStateManager._activeTexture(GL13C.GL_TEXTURE0);
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, 0);
            GlStateManager._bindTexture(0);
            GlStateManager._bindTexture(textureUnit0Binding);
            GL13C.glActiveTexture(activeTexture);
            GlStateManager._activeTexture(activeTexture);
            GL33C.glBindSampler(0, sampler);
            GL20C.glUseProgram(program);
            GL30C.glBindVertexArray(vertexArray);
            GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, arrayBuffer);
        }
    }
}
