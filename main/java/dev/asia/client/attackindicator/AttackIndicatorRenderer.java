package dev.asia.client.attackindicator;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.asia.client.attackindicator.AttackIndicatorSettings.Style;
import dev.asia.client.attackindicator.AttackIndicatorState.Sample;
import dev.asia.client.hud.AsiaHud;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;

public final class AttackIndicatorRenderer {
    private static final Identifier CROSSHAIR_READY = Identifier.ofVanilla("hud/crosshair_attack_indicator_full");
    private static final Identifier CROSSHAIR_TRACK = Identifier.ofVanilla("hud/crosshair_attack_indicator_background");
    private static final Identifier CROSSHAIR_FILL = Identifier.ofVanilla("hud/crosshair_attack_indicator_progress");
    private static final Identifier HOTBAR_TRACK = Identifier.ofVanilla("hud/hotbar_attack_indicator_background");
    private static final Identifier HOTBAR_FILL = Identifier.ofVanilla("hud/hotbar_attack_indicator_progress");
    private static final int TRACK_COLOR = 0xA5000000;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 4;

    private AttackIndicatorRenderer() {
    }

    public static void renderHud(DrawContext context, float tickProgress, boolean hotbar) {
        if (!AttackIndicatorSettings.isEnabled() || AsiaHud.isEditorMode()) return;
        AttackIndicatorSettings settings = AttackIndicatorSettings.get();
        if (hotbar != (settings.style == Style.VANILLA_HOTBAR)) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.player.isSpectator()
            || client.currentScreen != null && !(client.currentScreen instanceof ChatScreen)) return;

        Sample sample = AttackIndicatorState.current(client, tickProgress);
        if (sample == null || !settings.alwaysShow && !sample.active() && !sample.targetReady() && !sample.showReadyMark()) {
            return;
        }
        renderAtHudAnchor(context, settings, client, sample, false);
    }

    public static void renderEditor(DrawContext context) {
        if (!AttackIndicatorSettings.isEnabled()) return;
        AttackIndicatorSettings settings = AttackIndicatorSettings.get();
        if (!settings.showInHudEditor) return;

        MinecraftClient client = MinecraftClient.getInstance();
        ItemStack icon = client.player == null ? ItemStack.EMPTY : client.player.getMainHandStack();
        if (icon.isEmpty()) icon = Items.IRON_SWORD.getDefaultStack();
        renderAtHudAnchor(context, settings, client, new Sample(0.65F, false, icon, true, true, false), true);
    }

    public static void renderPreview(DrawContext context, AttackIndicatorSettings settings, int centerX, int centerY,
                                     float progress, boolean targetReady, ItemStack icon) {
        render(context, settings, centerX, centerY, new Sample(progress, targetReady, icon, true, true, targetReady), true);
    }

    public static boolean isPositionLocked(AttackIndicatorSettings settings) {
        return settings.style.isVanilla() && settings.lockToVanillaPosition;
    }

    public static int hudAnchorX(AttackIndicatorSettings settings, int screenWidth, PlayerEntity player) {
        int centerX = screenWidth / 2;
        if (settings.style == Style.VANILLA_HOTBAR) {
            centerX += player != null && player.getMainArm() == Arm.LEFT ? -104 : 106;
        }
        return centerX + (isPositionLocked(settings) ? 0 : settings.offsetX);
    }

    public static int hudAnchorY(AttackIndicatorSettings settings, int screenHeight) {
        int centerY = switch (settings.style) {
            case VANILLA_CROSSHAIR -> screenHeight / 2 + 11;
            case VANILLA_HOTBAR -> screenHeight - 11;
            default -> screenHeight / 2 + 22;
        };
        return centerY + (isPositionLocked(settings) ? 0 : settings.offsetY);
    }

    private static void renderAtHudAnchor(DrawContext context, AttackIndicatorSettings settings, MinecraftClient client,
                                          Sample sample, boolean preview) {
        PlayerEntity player = client.getCameraEntity() instanceof PlayerEntity cameraPlayer ? cameraPlayer : client.player;
        int centerX = hudAnchorX(settings, context.getScaledWindowWidth(), player);
        int centerY = hudAnchorY(settings, context.getScaledWindowHeight());
        render(context, settings, centerX, centerY, sample, preview);
    }

    private static void render(DrawContext context, AttackIndicatorSettings settings, int centerX, int centerY,
                               Sample sample, boolean preview) {
        float progress = Math.clamp(sample.progress(), 0.0F, 1.0F);
        float scale = isPositionLocked(settings) ? 1.0F : settings.scale;
        boolean blend = !preview && settings.vanillaBlending;
        context.getMatrices().pushMatrix();
        try {
            context.getMatrices().translate(centerX, centerY);
            context.getMatrices().scale(scale, scale);
            switch (settings.style) {
                case VANILLA_CROSSHAIR -> renderCrosshair(context, settings, sample, progress, blend);
                case VANILLA_HOTBAR -> renderHotbar(context, settings, progress, blend);
                case PROGRESS, CHECK, DOT -> renderCustom(context, settings, sample, progress);
            }
        } finally {
            context.getMatrices().popMatrix();
        }
    }

    private static void renderCrosshair(DrawContext context, AttackIndicatorSettings settings, Sample sample,
                                        float progress, boolean blend) {
        boolean ready = sample.targetReady() || !sample.vanillaAttack() && sample.showReadyMark();
        int height = ready ? 16 : 4;
        drawPanel(context, settings, -8, -2, 8, -2 + height);
        RenderPipeline pipeline = blend ? RenderPipelines.CROSSHAIR : RenderPipelines.GUI_TEXTURED;
        int tint = blend ? 0xFFFFFFFF : progressColor(settings, progress);
        if (ready) {
            context.drawGuiTexture(pipeline, CROSSHAIR_READY, -8, -2, 16, 16, tint);
            return;
        }

        context.drawGuiTexture(pipeline, CROSSHAIR_TRACK, -8, -2, 16, 4, tint);
        int width = Math.min(16, (int) (progress * 17));
        if (width > 0) {
            context.drawGuiTexture(pipeline, CROSSHAIR_FILL, 16, 4, 0, 0, -8, -2, width, 4, tint);
        }
    }

    private static void renderHotbar(DrawContext context, AttackIndicatorSettings settings, float progress, boolean blend) {
        drawPanel(context, settings, -9, -9, 9, 9);
        RenderPipeline pipeline = blend ? RenderPipelines.CROSSHAIR : RenderPipelines.GUI_TEXTURED;
        int tint = blend ? 0xFFFFFFFF : progressColor(settings, progress);
        context.drawGuiTexture(pipeline, HOTBAR_TRACK, -9, -9, 18, 18, tint);
        int height = Math.min(18, (int) (progress * 19));
        if (height > 0) {
            context.drawGuiTexture(pipeline, HOTBAR_FILL, 18, 18, 0, 18 - height, -9, 9 - height, 18, height, tint);
        }
    }

    private static void renderCustom(DrawContext context, AttackIndicatorSettings settings, Sample sample, float progress) {
        boolean progressBar = settings.style == Style.PROGRESS;
        int shapeWidth = progressBar ? (settings.horizontal ? 18 : 4) : 9;
        int shapeHeight = progressBar ? (settings.horizontal ? 4 : 18) : 9;
        boolean drawIcon = settings.showIcon && !sample.icon().isEmpty();
        boolean readyMark = sample.targetReady() || sample.showReadyMark();
        int groupWidth = shapeWidth + (drawIcon ? ICON_SIZE + ICON_GAP : 0);
        int groupHeight = drawIcon ? Math.max(shapeHeight, ICON_SIZE) : shapeHeight;
        int left = -groupWidth / 2;
        int top = -shapeHeight / 2;
        int right = left + groupWidth + (readyMark ? 6 : 0);
        drawPanel(context, settings, left, -groupHeight / 2, right, (groupHeight + 1) / 2);

        if (drawIcon) {
            context.drawItem(sample.icon(), left, -ICON_SIZE / 2);
            left += ICON_SIZE + ICON_GAP;
        }

        if (progressBar) {
            drawProgressBar(context, left, top, shapeWidth, shapeHeight, settings.horizontal, progress,
                progressColor(settings, progress));
        } else {
            boolean ready = progress >= 1.0F;
            int color = settings.dynamicColor ? (ready ? settings.highColor : settings.lowColor) : settings.color;
            if (settings.style == Style.CHECK) {
                drawCheckMark(context, left + shapeWidth / 2, 0, ready, color);
            } else {
                drawDot(context, left + shapeWidth / 2, 0, color);
            }
        }

        if (readyMark) {
            int markX = left + shapeWidth + 3;
            context.fill(markX - 1, 0, markX + 2, 1, -1);
            context.fill(markX, -1, markX + 1, 2, -1);
        }
    }

    private static void drawProgressBar(DrawContext context, int x, int y, int width, int height, boolean horizontal,
                                        float progress, int color) {
        int right = x + width;
        int bottom = y + height;
        context.fill(x, y, right, bottom, TRACK_COLOR);
        if (progress <= 0) return;
        if (horizontal) {
            int filled = Math.round((width - 2) * progress);
            if (filled > 0) context.fill(x + 1, y + 1, x + 1 + filled, bottom - 1, color);
        } else {
            int filled = Math.round((height - 2) * progress);
            if (filled > 0) context.fill(x + 1, bottom - 1 - filled, right - 1, bottom - 1, color);
        }
    }

    private static void drawCheckMark(DrawContext context, int x, int y, boolean ready, int color) {
        if (ready) {
            for (int offset = 0; offset < 3; offset++) {
                context.fill(x - 4 + offset, y + offset, x - 3 + offset, y + offset + 2, color);
            }
            for (int offset = 0; offset < 6; offset++) {
                context.fill(x - 1 + offset, y + 2 - offset, x + offset, y + 4 - offset, color);
            }
        } else {
            for (int offset = -3; offset <= 3; offset++) {
                context.fill(x + offset, y + offset, x + offset + 1, y + offset + 1, color);
                if (offset != 0) context.fill(x + offset, y - offset, x + offset + 1, y - offset + 1, color);
            }
        }
    }

    private static void drawDot(DrawContext context, int x, int y, int color) {
        context.fill(x - 1, y - 2, x + 2, y - 1, color);
        context.fill(x - 2, y - 1, x + 3, y + 2, color);
        context.fill(x - 1, y + 2, x + 2, y + 3, color);
    }

    private static void drawPanel(DrawContext context, AttackIndicatorSettings settings, int left, int top,
                                  int right, int bottom) {
        int padding = 2;
        left -= padding;
        top -= padding;
        right += padding;
        bottom += padding;
        if (settings.background) context.fill(left, top, right, bottom, settings.backgroundColor);
        if (settings.border) {
            int thickness = settings.borderThickness;
            int color = settings.borderColor;
            context.fill(left, top, right, top + thickness, color);
            context.fill(left, bottom - thickness, right, bottom, color);
            context.fill(left, top + thickness, left + thickness, bottom - thickness, color);
            context.fill(right - thickness, top + thickness, right, bottom - thickness, color);
        }
    }

    private static int progressColor(AttackIndicatorSettings settings, float progress) {
        return settings.dynamicColor ? ColorHelper.lerp(progress, settings.lowColor, settings.highColor) : settings.color;
    }
}
