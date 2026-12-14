package dev.asia.client.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.Map;
import java.util.WeakHashMap;

public final class VanillaButtonStyler {
    private static final int IDLE_FILL = 0x88121212;
    private static final int HOVER_FILL = 0x99141414;
    private static final int DISABLED_FILL = 0x55000000;
    private static final int IDLE_OUTLINE = 0xFF333333;
    private static final int DISABLED_OUTLINE = 0xFF191919;
    private static final int ACCENT = 0xFFA63BC7;
    private static final int IDLE_TEXT = 0xFFE0E0E0;
    private static final int DISABLED_TEXT = 0xFFA0A0A0;
    private static final Map<PressableWidget, Float> OUTLINE_OPACITY = new WeakHashMap<>();

    private VanillaButtonStyler() {
    }

    public static void renderBackground(PressableWidget button, DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        int x = button.getX();
        int y = button.getY();
        int width = button.getWidth();
        int height = button.getHeight();
        boolean hovered = button.active && button.isHovered();
        int fill = withWidgetAlpha(!button.active ? DISABLED_FILL : hovered ? HOVER_FILL : IDLE_FILL, button.getAlpha());
        int outline = !button.active ? withOpacity(DISABLED_OUTLINE, 0.5F)
            : hovered ? withOpacity(ACCENT, updateOutlineOpacity(button, true, client.world != null))
            : withOpacity(IDLE_OUTLINE, updateOutlineOpacity(button, false, client.world != null));
        outline = withWidgetAlpha(outline, button.getAlpha());

        context.fill(x, y, x + width, y + height, fill);
        context.fill(x, y, x + width, y + 1, outline);
        context.fill(x, y + height - 1, x + width, y + height, outline);
        context.fill(x, y, x + 1, y + height, outline);
        context.fill(x + width - 1, y, x + width, y + height, outline);
    }

    public static void render(ButtonWidget button, DrawContext context) {
        renderBackground(button, context);
        MinecraftClient client = MinecraftClient.getInstance();
        int x = button.getX();
        int y = button.getY();
        int width = button.getWidth();
        int height = button.getHeight();
        boolean hovered = button.active && button.isHovered();

        Text message = button.getMessage();
        int textWidth = client.textRenderer.getWidth(message);
        int textX = x + (width - textWidth) / 2;
        int textY = y + (height - client.textRenderer.fontHeight) / 2 + 1;
        int textColor = !button.active ? DISABLED_TEXT : hovered ? ACCENT : IDLE_TEXT;
        context.drawText(client.textRenderer, message, textX, textY, textColor, false);
    }

    private static float updateOutlineOpacity(PressableWidget button, boolean hovered, boolean inWorld) {
        float current = OUTLINE_OPACITY.getOrDefault(button, 0.5F);
        float target = hovered ? 1.0F : 0.5F;
        float step = inWorld ? 0.01F : 0.1F;
        current = target > current ? Math.min(target, current + step) : Math.max(target, current - step);
        OUTLINE_OPACITY.put(button, current);
        return current;
    }

    private static int withOpacity(int color, float opacity) {
        int alpha = Math.round(((color >>> 24) & 0xFF) * opacity);
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private static int withWidgetAlpha(int color, float widgetAlpha) {
        int alpha = Math.round(((color >>> 24) & 0xFF) * widgetAlpha);
        return (color & 0x00FFFFFF) | (alpha << 24);
    }
}
