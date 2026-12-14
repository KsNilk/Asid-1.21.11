package dev.asia.client.hud;

import com.github.noamm9.nvgrenderer.nvg.NVG;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

public final class PotionIcons {
    private static final Map<Identifier, Integer> IMAGES = new HashMap<>();
    private static volatile boolean reloadPending;
    private static volatile long resourceGeneration;

    private PotionIcons() {
    }

    public static void initialize() {
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return Identifier.of("asia", "potion_icons");
            }

            @Override
            public void reload(ResourceManager manager) {
                reloadPending = true;
                resourceGeneration++;
            }
        });
    }

    public static long resourceGeneration() {
        return resourceGeneration;
    }

    public static void draw(NVG nvg, StatusEffectInstance effect, float x, float y, float size) {
        if (reloadPending) {
            IMAGES.values().stream().filter(image -> image > 0).forEach(image -> NanoVG.nvgDeleteImage(nvg.getVg(), image));
            IMAGES.clear();
            reloadPending = false;
        }
        Identifier effectId = effect.getEffectType().getKey().orElseThrow().getValue();
        Identifier texture = effectId.withPath(path -> "textures/mob_effect/" + path + ".png");
        int image = IMAGES.computeIfAbsent(texture, id -> load(nvg.getVg(), id));
        if (image > 0) nvg.image(image, 1, 1, 0, 0, 1, 1, x, y, size, size, 0, null);
    }

    private static int load(long context, Identifier texture) {
        var resource = MinecraftClient.getInstance().getResourceManager().getResource(texture);
        if (resource.isEmpty()) return 0;
        try (var input = resource.get().getInputStream()) {
            byte[] bytes = input.readAllBytes();
            ByteBuffer encoded = MemoryUtil.memAlloc(bytes.length);
            try {
                encoded.put(bytes).flip();
                return NanoVG.nvgCreateImageMem(context, NanoVG.NVG_IMAGE_NEAREST, encoded);
            } finally {
                MemoryUtil.memFree(encoded);
            }
        } catch (IOException ignored) {
            return 0;
        }
    }
}
