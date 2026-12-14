/*
 * Copyright (c) 2019-2026 Wurst-Imperium and contributors.
 *
 * Adapted from WI Zoom for Asid and Minecraft 1.21.11.
 * Licensed under the GNU General Public License, version 3 or later.
 * See LICENSE-WI-Zoom.txt.
 */
package dev.asia.client.zoom;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

public final class ZoomController {
    private static final boolean EXTERNAL_ZOOM = FabricLoader.getInstance().isModLoaded("wi_zoom");
    private static final long TAP_MILLIS = 200L;
    private static int activeKey = GLFW.GLFW_KEY_UNKNOWN;
    private static boolean keyDown;
    private static boolean canLatch;
    private static long pressedAt;
    private static boolean active;
    private static boolean zooming;
    private static float scrollMultiplier = 1.0F;
    private static float previousFovScale = 1.0F;
    private static float fovScale = 1.0F;

    private ZoomController() {
    }

    public static void initialize() {
        if (EXTERNAL_ZOOM) return;
        ClientTickEvents.START_CLIENT_TICK.register(ZoomController::tick);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> reset(client));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset(client));
    }

    public static void onKey(MinecraftClient client, int key, int action) {
        if (action != GLFW.GLFW_PRESS && action != GLFW.GLFW_RELEASE) return;
        ClientModule module = enabledModule();
        if (module == null || key == GLFW.GLFW_KEY_UNKNOWN || !canZoom(client) || module.keybind() != key) return;

        if (action == GLFW.GLFW_PRESS && !keyDown) {
            activeKey = key;
            keyDown = true;
            canLatch = !active;
            pressedAt = Util.getMeasuringTimeMs();
            active = true;
        } else if (action == GLFW.GLFW_RELEASE && keyDown) {
            keyDown = false;
            active = module.setting("Toggle Zoom", false) && canLatch && Util.getMeasuringTimeMs() - pressedAt <= TAP_MILLIS;
        }
    }

    public static float changeFov(MinecraftClient client, float fov, float partialTick) {
        ClientModule module = enabledModule();
        if (!updateAvailability(client, module)) return fov;

        if (active != zooming) {
            if (active) {
                zooming = true;
                updateChunks(client);
            } else {
                endZoom(client);
            }
        }

        if (!module.setting("Smooth Zoom In/Out", true)) return zooming ? fov / zoomLevel(module) : fov;
        if (!zooming && fovScale == 1.0F) return fov;
        if (!zooming) updateChunks(client);
        return fov * MathHelper.lerp(partialTick, previousFovScale, fovScale);
    }

    public static double changeSensitivity(MinecraftClient client, double sensitivity) {
        ClientModule module = enabledModule();
        return updateAvailability(client, module) && active
            ? sensitivity * (float) module.number("Zoomed Sensitivity", 1.0D)
            : sensitivity;
    }

    public static boolean onScroll(double amount) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientModule module = enabledModule();
        if (amount == 0.0D || !updateAvailability(client, module) || !zooming || !module.setting("Scroll to Zoom", false)) return false;

        float direction = amount < 0.0D ? -1.0F : 1.0F;
        float speed = (float) module.number("Scroll Zoom Speed", 1.0D);
        scrollMultiplier = (float) MathHelper.clamp(scrollMultiplier + direction * speed * 0.5D,
            1.4D / module.number("Zoom Level", 4.0D), 10.0D);
        updateChunks(client);
        return true;
    }

    private static void tick(MinecraftClient client) {
        ClientModule module = enabledModule();
        if (!updateAvailability(client, module)) return;
        if (!module.setting("Smooth Zoom In/Out", true)) {
            previousFovScale = fovScale = 1.0F;
            return;
        }
        previousFovScale = fovScale;
        float target = zooming ? 1.0F / zoomLevel(module) : 1.0F;
        fovScale += (target - fovScale) * 0.75F;
        if (!zooming && fovScale == 1.0F && previousFovScale != 1.0F) updateChunks(client);
    }

    private static float zoomLevel(ClientModule module) {
        float level = (float) module.number("Zoom Level", 4.0D);
        return module.setting("Scroll to Zoom", false) ? level * scrollMultiplier : level;
    }

    private static boolean updateAvailability(MinecraftClient client, ClientModule module) {
        boolean available = module != null && canZoom(client);
        if (!available || active && activeKey != module.keybind()) reset(client);
        return available;
    }

    private static void reset(MinecraftClient client) {
        active = false;
        keyDown = false;
        if (zooming) endZoom(client);
        previousFovScale = fovScale = 1.0F;
    }

    private static void endZoom(MinecraftClient client) {
        zooming = false;
        scrollMultiplier = 1.0F;
        if (client.world != null) updateChunks(client);
    }

    private static void updateChunks(MinecraftClient client) {
        client.worldRenderer.getChunkRenderingDataPreparer().scheduleTerrainUpdate();
    }

    private static boolean canZoom(MinecraftClient client) {
        return client.world != null && client.player != null && client.isWindowFocused()
            && client.currentScreen == null && client.getOverlay() == null;
    }

    private static ClientModule enabledModule() {
        if (EXTERNAL_ZOOM) return null;
        AsiaClient client = AsiaClient.get();
        ClientModule module = client == null ? null : client.modules().get("zoom");
        return module != null && module.enabled() ? module : null;
    }
}
