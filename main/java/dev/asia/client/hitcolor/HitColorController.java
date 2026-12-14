package dev.asia.client.hitcolor;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.util.math.MathHelper;

import java.util.Arrays;

public final class HitColorController {
    public static final String ARMOR_TINT = "Armor Tint";

    private static OverlayTexture appliedOverlay;
    private static int[] appliedColors;
    private static boolean appliedFade;

    private HitColorController() {
    }

    public static ClientModule module() {
        return AsiaClient.get() == null ? null : AsiaClient.get().modules().get("hit_color");
    }

    public static boolean enabled() {
        ClientModule module = module();
        return module != null && module.enabled();
    }

    public static ClientSetting setting(String name) {
        ClientModule module = module();
        if (module == null) return null;
        for (ClientSetting setting : module.settings()) {
            if (setting.name().equals(name)) return setting;
            if (setting.type() == ClientSetting.Type.GROUP) {
                for (ClientSetting child : setting.children()) {
                    if (child.name().equals(name)) return child;
                }
            }
        }
        return null;
    }

    public static boolean option(String name) {
        ClientSetting setting = setting(name);
        return setting != null && setting.enabled();
    }

    public static int color(DamageVariant variant) {
        String name = option("Separate-Colors") ? variant.setting() : "Color";
        ClientSetting color = setting(name);
        return color == null ? 0x4DFF0000 : color.color();
    }

    public static void updateOverlay() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.gameRenderer == null) return;
        OverlayTexture overlay = client.gameRenderer.getOverlayTexture();
        if (!enabled()) {
            if (appliedColors != null) {
                ((OverlayModifier) overlay).asid$restoreDamageColors();
                appliedColors = null;
            }
            appliedOverlay = overlay;
            return;
        }

        int[] colors = new int[16];
        Arrays.fill(colors, color(DamageVariant.OTHER));
        for (DamageVariant variant : DamageVariant.values()) colors[variant.column()] = color(variant);
        boolean fade = option("Fade");
        if (overlay != appliedOverlay || !Arrays.equals(appliedColors, colors) || fade != appliedFade) {
            ((OverlayModifier) overlay).asid$setDamageColors(colors, fade);
            appliedOverlay = overlay;
            appliedColors = colors;
            appliedFade = fade;
        }
    }

    public static int overlay(int original, boolean hurt, HitColorRenderState state) {
        boolean separate = option("Separate-Colors");
        boolean fade = option("Fade");
        if (!enabled() || !hurt || (!fade && !separate)) return original;
        int u = separate ? state.asid$getDamageVariant().column() : original & 0xFFFF;
        int v = OverlayTexture.getV(true);
        if (fade) {
            ClientSetting duration = setting("Fade-Duration");
            float ticks = duration == null ? 10.0F : (float) duration.number();
            float progress = state.asid$getDeathTime() > 0
                ? (option("Fade-Death") ? state.asid$getDeathTime() / ticks : 0.0F)
                : 1.0F - state.asid$getHurtTime() / ticks;
            v = MathHelper.clamp(Math.round(progress * 7.0F), 0, 7);
        }
        return OverlayTexture.packUv(u, v);
    }
}
