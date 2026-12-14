package dev.asia.client.render;

import com.github.noamm9.nvgrenderer.nvg.NVG;
import dev.asia.client.AsiaClient;
import dev.asia.client.config.ClientConfig;
import dev.asia.client.hud.AsiaHud;
import dev.asia.client.hud.PotionIcons;
import dev.asia.client.hud.VanillaHudTextRenderer;
import dev.asia.client.module.ClientModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import org.lwjgl.nanovg.NanoVG;

import java.util.List;

final class HudInformationCache implements AutoCloseable {
    private static final long REFRESH_NANOS = 50_000_000L;

    private final HudCacheTexture texture = new HudCacheTexture();
    private FrameKey key;
    private long refreshedAt;
    private boolean usesTexture;
    private List<HudCacheTexture.Region> regions = List.of();
    private Runnable drawBackgrounds;
    private Runnable queueVanillaText;

    boolean update(NVG nvg, MinecraftClient client, ClientModule hud, int pixelWidth, int pixelHeight,
                   String sprintText, Runnable prepareNanoVg) {
        long context = nvg.getVg();
        int width = client.getWindow().getScaledWidth();
        int height = client.getWindow().getScaledHeight();
        FrameKey current = new FrameKey(client.world, client.player, AsiaClient.get().config(), context,
            width, height, pixelWidth, pixelHeight, AsiaHud.usesVanillaInformationFont(hud), AsiaHud.usesClarityPotions(hud),
            hud.number("HUD-Scale", 2.0D), hud.setting("Text-Shadow", true), sprintText, PotionIcons.resourceGeneration());
        long now = System.nanoTime();
        if (current.equals(key) && now - refreshedAt < REFRESH_NANOS) return true;

        boolean drawPixels = AsiaHud.hasInformationForegroundPixels(client, hud);
        if (drawPixels && !texture.prepare(context, pixelWidth, pixelHeight)) {
            invalidate();
            return false;
        }
        if (!drawPixels) texture.close();
        AsiaHud.prepareInformationFont();
        if (drawPixels) {
            prepareNanoVg.run();
            texture.bindAndClear();
        }

        NanoVG.nvgBeginFrame(context, width, height, pixelWidth / (float) width);
        try {
            NanoVG.nvgTextAlign(context, NanoVG.NVG_ALIGN_LEFT | NanoVG.NVG_ALIGN_BASELINE);
            AsiaHud.CachedInformation layout = AsiaHud.renderInformationCache(nvg, client, hud);
            drawBackgrounds = layout.drawBackgrounds();
            regions = layout.regions().stream()
                .map(region -> new HudCacheTexture.Region(region.x(), region.y(), region.width(), region.height()))
                .toList();
            queueVanillaText = VanillaHudTextRenderer.takeQueuedText();
        } catch (RuntimeException | Error failure) {
            NanoVG.nvgCancelFrame(context);
            VanillaHudTextRenderer.clear();
            invalidate();
            throw failure;
        }
        if (drawPixels) NanoVG.nvgEndFrame(context);
        else NanoVG.nvgCancelFrame(context);
        usesTexture = drawPixels;
        key = current;
        refreshedAt = now;
        return true;
    }

    void draw() {
        drawBackgrounds.run();
        if (usesTexture) texture.draw(key.context(), key.width(), key.height(), regions);
        // Keep Minecraft-font text in its usual final pass.
        queueVanillaText.run();
    }

    void invalidate() {
        key = null;
        drawBackgrounds = null;
        queueVanillaText = null;
        regions = List.of();
    }

    @Override
    public void close() {
        invalidate();
        texture.close();
    }

    private record FrameKey(ClientWorld world, ClientPlayerEntity player, ClientConfig config, long context,
                            int width, int height, int pixelWidth, int pixelHeight, boolean vanillaFont, boolean clarityPotions,
                            double scale, boolean shadow, String sprintText, long resourceGeneration) {
    }
}
