package dev.asia.client.render;

import com.mojang.blaze3d.opengl.GlStateManager;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.nanovg.NanoVGGL3;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

final class HudCacheTexture implements AutoCloseable {
    private long context;
    private int width;
    private int height;
    private int framebuffer;
    private int texture;
    private int stencil;
    private int image;
    private List<Region> sourceRegions;
    private List<Region> drawRegions = List.of();
    private int scaledWidth;
    private int scaledHeight;

    record Region(float x, float y, float width, float height) {
        private float right() {
            return x + width;
        }

        private float bottom() {
            return y + height;
        }

        private boolean overlaps(Region other) {
            return x < other.right() && other.x < right() && y < other.bottom() && other.y < bottom();
        }

        private Region union(Region other) {
            float left = Math.min(x, other.x);
            float top = Math.min(y, other.y);
            return new Region(left, top, Math.max(right(), other.right()) - left,
                Math.max(bottom(), other.bottom()) - top);
        }
    }

    boolean prepare(long context, int pixelWidth, int pixelHeight) {
        if (this.context == context && width == pixelWidth && height == pixelHeight) return image != 0;
        close();
        if (context == 0 || pixelWidth <= 0 || pixelHeight <= 0) return false;
        this.context = context;
        width = pixelWidth;
        height = pixelHeight;
        int maxSize = Math.min(GL11C.glGetInteger(GL11C.GL_MAX_TEXTURE_SIZE),
            GL11C.glGetInteger(GL30C.GL_MAX_RENDERBUFFER_SIZE));
        if (width > maxSize || height > maxSize) return false;

        // Allocation restores raw bindings, so it does not alter Minecraft's framebuffer cache.
        int lastFramebuffer = GL11C.glGetInteger(GL30C.GL_DRAW_FRAMEBUFFER_BINDING);
        int lastRenderbuffer = GL11C.glGetInteger(GL30C.GL_RENDERBUFFER_BINDING);
        int lastTexture = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
        int unpackBuffer = GL11C.glGetInteger(GL21C.GL_PIXEL_UNPACK_BUFFER_BINDING);
        try {
            texture = GL11C.glGenTextures();
            if (texture == 0) return false;
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture);
            GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, 0);
            GL11C.glTexImage2D(GL11C.GL_TEXTURE_2D, 0, GL11C.GL_RGBA8, width, height, 0,
                GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_LINEAR);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_LINEAR);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_WRAP_S, GL12C.GL_CLAMP_TO_EDGE);
            GL11C.glTexParameteri(GL11C.GL_TEXTURE_2D, GL11C.GL_TEXTURE_WRAP_T, GL12C.GL_CLAMP_TO_EDGE);

            stencil = GL30C.glGenRenderbuffers();
            if (stencil == 0) return false;
            framebuffer = GL30C.glGenFramebuffers();
            if (framebuffer == 0) return false;
            GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, framebuffer);
            GL30C.glFramebufferTexture2D(GL30C.GL_DRAW_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0,
                GL11C.GL_TEXTURE_2D, texture, 0);
            GL30C.glBindRenderbuffer(GL30C.GL_RENDERBUFFER, stencil);
            GL30C.glRenderbufferStorage(GL30C.GL_RENDERBUFFER, GL30C.GL_STENCIL_INDEX8, width, height);
            GL30C.glFramebufferRenderbuffer(GL30C.GL_DRAW_FRAMEBUFFER, GL30C.GL_STENCIL_ATTACHMENT,
                GL30C.GL_RENDERBUFFER, stencil);
            boolean complete = framebufferComplete();
            if (!complete) {
                GL30C.glRenderbufferStorage(GL30C.GL_RENDERBUFFER, GL30C.GL_DEPTH24_STENCIL8, width, height);
                GL30C.glFramebufferRenderbuffer(GL30C.GL_DRAW_FRAMEBUFFER, GL30C.GL_DEPTH_STENCIL_ATTACHMENT,
                    GL30C.GL_RENDERBUFFER, stencil);
                complete = framebufferComplete();
            }
            if (complete) {
                image = NanoVGGL3.nvglCreateImageFromHandle(context, texture, width, height,
                    NanoVG.NVG_IMAGE_FLIPY | NanoVG.NVG_IMAGE_PREMULTIPLIED | NanoVGGL3.NVG_IMAGE_NODELETE);
            }
        } finally {
            GL30C.glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, lastFramebuffer);
            GL30C.glBindRenderbuffer(GL30C.GL_RENDERBUFFER, lastRenderbuffer);
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, lastTexture);
            GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, unpackBuffer);
            if (image == 0) releaseGlObjects();
        }
        return image != 0;
    }

    private static boolean framebufferComplete() {
        return GL30C.glCheckFramebufferStatus(GL30C.GL_DRAW_FRAMEBUFFER) == GL30C.GL_FRAMEBUFFER_COMPLETE;
    }

    void bindAndClear() {
        GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, framebuffer);
        GlStateManager._viewport(0, 0, width, height);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer mask = stack.malloc(4);
            GL30C.glGetBooleani_v(GL11C.GL_COLOR_WRITEMASK, 0, mask);
            int stencilFront = GL11C.glGetInteger(GL11C.GL_STENCIL_WRITEMASK);
            int stencilBack = GL11C.glGetInteger(GL20C.GL_STENCIL_BACK_WRITEMASK);
            boolean scissored = GL11C.glIsEnabled(GL11C.GL_SCISSOR_TEST);
            try {
                if (scissored) GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
                GL30C.glColorMaski(0, true, true, true, true);
                GL11C.glStencilMask(0xFF);
                GL30C.glClearBufferfv(GL11C.GL_COLOR, 0, stack.floats(0F, 0F, 0F, 0F));
                GL30C.glClearBufferiv(GL11C.GL_STENCIL, 0, stack.ints(0));
            } finally {
                GL20C.glStencilMaskSeparate(GL11C.GL_FRONT, stencilFront);
                GL20C.glStencilMaskSeparate(GL11C.GL_BACK, stencilBack);
                GL30C.glColorMaski(0, mask.get(0) != 0, mask.get(1) != 0, mask.get(2) != 0, mask.get(3) != 0);
                if (scissored) GL11C.glEnable(GL11C.GL_SCISSOR_TEST);
            }
        }
    }

    void draw(long context, int scaledWidth, int scaledHeight, List<Region> regions) {
        if (image == 0 || this.context != context || scaledWidth <= 0 || scaledHeight <= 0 || regions.isEmpty()) return;
        if (regions != sourceRegions || this.scaledWidth != scaledWidth || this.scaledHeight != scaledHeight) {
            sourceRegions = regions;
            this.scaledWidth = scaledWidth;
            this.scaledHeight = scaledHeight;
            drawRegions = mergeRegions(scaledWidth, scaledHeight, regions);
        }
        NanoVG.nvgSave(context);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            NVGPaint paint = NanoVG.nvgImagePattern(context, 0, 0, scaledWidth, scaledHeight, 0, image, 1,
                NVGPaint.malloc(stack));
            NanoVG.nvgShapeAntiAlias(context, false);
            NanoVG.nvgFillPaint(context, paint);
            for (Region region : drawRegions) {
                NanoVG.nvgBeginPath(context);
                NanoVG.nvgRect(context, region.x, region.y, region.width, region.height);
                NanoVG.nvgFill(context);
            }
        } finally {
            NanoVG.nvgRestore(context);
        }
    }

    private List<Region> mergeRegions(int scaledWidth, int scaledHeight, List<Region> regions) {
        List<Region> merged = new ArrayList<>(regions.size());
        double scaleX = width / (double) scaledWidth;
        double scaleY = height / (double) scaledHeight;
        for (Region input : regions) {
            float left = (float) (Math.clamp(Math.floor(input.x * scaleX), 0, width) / scaleX);
            float top = (float) (Math.clamp(Math.floor(input.y * scaleY), 0, height) / scaleY);
            float right = (float) (Math.clamp(Math.ceil(input.right() * scaleX), 0, width) / scaleX);
            float bottom = (float) (Math.clamp(Math.ceil(input.bottom() * scaleY), 0, height) / scaleY);
            if (!(right > left && bottom > top)) continue;
            Region region = new Region(left, top, right - left, bottom - top);
            for (int index = 0; index < merged.size();) {
                Region other = merged.get(index);
                if (region.overlaps(other)) {
                    region = region.union(other);
                    merged.remove(index);
                    index = 0;
                } else {
                    index++;
                }
            }
            merged.add(region);
        }
        return merged;
    }

    @Override
    public void close() {
        if (image != 0) NanoVG.nvgDeleteImage(context, image);
        releaseGlObjects();
        image = 0;
        context = 0;
        width = 0;
        height = 0;
        sourceRegions = null;
        drawRegions = List.of();
    }

    private void releaseGlObjects() {
        if (framebuffer != 0) GL30C.glDeleteFramebuffers(framebuffer);
        if (stencil != 0) GL30C.glDeleteRenderbuffers(stencil);
        if (texture != 0) GL11C.glDeleteTextures(texture);
        framebuffer = 0;
        stencil = 0;
        texture = 0;
    }
}
