package dev.asia.client.ui;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.github.noamm9.nvgrenderer.nvg.Font;
import com.github.noamm9.nvgrenderer.nvg.NVG;
import com.github.noamm9.nvgrenderer.nvg.enums.Gradient;
import dev.asia.client.AsiaClient;
import dev.asia.client.hitcolor.HitColorController;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.render.AsiaTextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.nanovg.NanoVG;

import java.awt.Color;
import java.util.Locale;

public final class HitColorScreen extends Screen {
    private static final int PANEL_WIDTH = 394;
    private static final int PANEL_HEIGHT = 340;
    private static final Font FONT = new Font("assets/asia/font/lato_bold.ttf");
    private static final Color TEXT = new Color(223, 223, 223);
    private static final Color MUTED = new Color(144, 144, 144);
    private static final String[] DAMAGE_TYPES = {"Melee", "Mace", "Ranged", "Explosion", "Magic", "Critical"};

    private final Screen parent;
    private ClientSetting selectedColor;
    private float hue;
    private float saturation;
    private float brightness;
    private Control dragged;

    private enum Control {
        SATURATION_BRIGHTNESS,
        HUE,
        OPACITY,
        DURATION
    }

    public HitColorScreen(Screen parent) {
        super(Text.literal("Hit Color"));
        this.parent = parent;
        selectColor(HitColorController.setting("Color"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    public void renderNanoVg(NVG nvg, int mouseX, int mouseY) {
        ClientModule module = HitColorController.module();
        if (module == null || selectedColor == null) return;
        nvg.rect(0, 0, width, height, new Color(1, 1, 1, 150), 0.0F);
        float scale = scale();
        nvg.push();
        try {
            NanoVG.nvgTranslate(nvg.getVg(), left(), top());
            NanoVG.nvgScale(nvg.getVg(), scale, scale);
            float x = (mouseX - left()) / scale;
            float y = (mouseY - top()) / scale;
            Color accent = accent();

            nvg.rect(-1, -1, PANEL_WIDTH + 2, PANEL_HEIGHT + 2, accent, 0.0F);
            nvg.rect(0, 0, PANEL_WIDTH, PANEL_HEIGHT, new Color(26, 26, 26), 0.0F);
            nvg.rect(3, 26, PANEL_WIDTH - 6, PANEL_HEIGHT - 29, new Color(35, 35, 35), 0.0F);
            nvg.image("assets/asia/textures/client/categories/combat.png", 9, 8, 10, 10, 0.0F);
            text("Hit Color", 26, 4, 18, TEXT, 11.0F);
            text("back", PANEL_WIDTH - 31, 4, 18,
                inside(x, y, PANEL_WIDTH - 40, 0, 40, 25) ? Color.WHITE : MUTED, 9.0F);

            text("General", 14, 33, 18, MUTED, 9.0F);
            colorRow(nvg, HitColorController.setting("Color"), "Default tint", 14, 56, x, y);
            toggle(nvg, "Fade", HitColorController.option("Fade"), 14, 81, x, y);
            text("Fade duration", 18, 109, 18, TEXT, 9.0F);
            ClientSetting duration = HitColorController.setting("Fade-Duration");
            text((int) duration.number() + " ticks", 137, 109, 18, MUTED, 8.5F);
            nvg.rect(18, 132, 166, 3, new Color(63, 63, 63), 0.0F);
            float durationProgress = (float) ((duration.number() - duration.min()) / (duration.max() - duration.min()));
            if (durationProgress > 0) nvg.rect(18, 132, 166 * durationProgress, 3, accent, 0.0F);
            nvg.rect(17 + 166 * durationProgress, 129, 2, 9, TEXT, 0.0F);
            toggle(nvg, "Fade death", HitColorController.option("Fade-Death"), 14, 152, x, y);
            toggle(nvg, "Armor Tint", HitColorController.option(HitColorController.ARMOR_TINT), 14, 177, x, y);

            toggle(nvg, "Separate colors", HitColorController.option("Separate-Colors"), 204, 34, x, y);
            for (int index = 0; index < DAMAGE_TYPES.length; index++) {
                String type = DAMAGE_TYPES[index];
                colorRow(nvg, HitColorController.setting(type), type, 204, 59 + index * 22, x, y);
            }
            text("Damage types depend on server data.", 208, 193, 15, MUTED, 7.3F);
            nvg.rect(10, 215, PANEL_WIDTH - 20, 1, new Color(67, 67, 67), 0.0F);
            renderColorPicker(nvg);
            text("Changes are saved automatically", 14, 321, 14, MUTED, 8.0F);
        } finally {
            nvg.pop();
        }
    }

    private void toggle(NVG nvg, String label, boolean enabled, int x, int y, float mouseX, float mouseY) {
        Color fill = inside(mouseX, mouseY, x, y, 176, 20) ? new Color(49, 49, 49) : new Color(40, 40, 40);
        nvg.rect(x, y, 176, 20, fill, 0.0F);
        text(label, x + 4, y, 20, TEXT, 9.0F);
        nvg.rect(x + 157, y + 6, 11, 8, new Color(26, 26, 26), 0.0F);
        if (enabled) nvg.rect(x + 159, y + 8, 7, 4, accent(), 0.0F);
    }

    private void colorRow(NVG nvg, ClientSetting setting, String label, int x, int y, float mouseX, float mouseY) {
        if (setting == null) return;
        Color fill = selectedColor == setting ? new Color(54, 45, 57)
            : inside(mouseX, mouseY, x, y, 176, 20) ? new Color(49, 49, 49) : new Color(40, 40, 40);
        nvg.rect(x, y, 176, 20, fill, 0.0F);
        if (selectedColor == setting) nvg.rect(x, y, 2, 20, accent(), 0.0F);
        text(label, x + 4, y, 20, TEXT, 9.0F);
        checker(nvg, x + 149, y + 5, 20, 10);
        nvg.rect(x + 149, y + 5, 20, 10, new Color(setting.color(), true), 0.0F);
    }

    private void renderColorPicker(NVG nvg) {
        text(selectedColor.name() + " color", 14, 219, 16, TEXT, 9.0F);
        Color color = new Color(selectedColor.color(), true);
        nvg.gradientRect(14, 239, 168, 66, Color.WHITE,
            new Color(Color.HSBtoRGB(hue, 1.0F, 1.0F)), Gradient.LEFT_RIGHT, 0.0F);
        nvg.gradientRect(14, 239, 168, 66, new Color(0, 0, 0, 0), Color.BLACK, Gradient.TOP_BOTTOM, 0.0F);
        for (int index = 0; index < 6; index++) {
            nvg.gradientRect(190, 239 + index * 11, 10, 11,
                new Color(Color.HSBtoRGB(index / 6.0F, 1.0F, 1.0F)),
                new Color(Color.HSBtoRGB((index + 1) / 6.0F, 1.0F, 1.0F)), Gradient.TOP_BOTTOM, 0.0F);
        }
        float markerX = 14 + saturation * 168;
        float markerY = 239 + (1 - brightness) * 66;
        nvg.hollowRect(markerX - 2, markerY - 2, 4, 4, 1, Color.WHITE, 0.0F);
        nvg.rect(188, 238.5F + hue * 66, 14, 1, Color.WHITE, 0.0F);

        text("Opacity " + Math.round(color.getAlpha() / 255.0F * 100) + "%", 210, 219, 16, MUTED, 8.5F);
        checker(nvg, 210, 239, 170, 10);
        nvg.gradientRect(210, 239, 170, 10,
            new Color(color.getRed(), color.getGreen(), color.getBlue(), 0),
            new Color(color.getRed(), color.getGreen(), color.getBlue(), 255), Gradient.LEFT_RIGHT, 0.0F);
        nvg.rect(209.5F + color.getAlpha() / 255.0F * 170, 237, 1, 14, Color.WHITE, 0.0F);
        checker(nvg, 210, 259, 170, 46);
        nvg.rect(210, 259, 170, 46, color, 0.0F);
        text(String.format(Locale.ROOT, "#%08X", selectedColor.color()), 216, 269, 18, Color.WHITE, 10.0F);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        float x = (float) (click.x() - left()) / scale();
        float y = (float) (click.y() - top()) / scale();
        if (inside(x, y, PANEL_WIDTH - 40, 0, 40, 25)) {
            close();
            return true;
        }
        if (toggleAt("Fade", x, y, 14, 81) || toggleAt("Fade-Death", x, y, 14, 152)
            || toggleAt(HitColorController.ARMOR_TINT, x, y, 14, 177)
            || toggleAt("Separate-Colors", x, y, 204, 34)) return true;
        if (inside(x, y, 14, 56, 176, 20)) {
            selectColor(HitColorController.setting("Color"));
            return true;
        }
        for (int index = 0; index < DAMAGE_TYPES.length; index++) {
            if (inside(x, y, 204, 59 + index * 22, 176, 20)) {
                selectColor(HitColorController.setting(DAMAGE_TYPES[index]));
                return true;
            }
        }
        if (inside(x, y, 14, 239, 168, 66)) dragged = Control.SATURATION_BRIGHTNESS;
        else if (inside(x, y, 188, 237, 14, 70)) dragged = Control.HUE;
        else if (inside(x, y, 210, 237, 170, 14)) dragged = Control.OPACITY;
        else if (inside(x, y, 14, 124, 176, 20)) dragged = Control.DURATION;
        if (dragged != null) {
            updateDragged(x, y);
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    private boolean toggleAt(String setting, float x, float y, int left, int top) {
        if (!inside(x, y, left, top, 176, 20)) return false;
        HitColorController.setting(setting).toggle();
        save();
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (dragged == null) return super.mouseDragged(click, offsetX, offsetY);
        updateDragged((float) (click.x() - left()) / scale(), (float) (click.y() - top()) / scale());
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragged == null) return super.mouseReleased(click);
        dragged = null;
        save();
        return true;
    }

    private void updateDragged(float x, float y) {
        int alpha = selectedColor.color() >>> 24;
        switch (dragged) {
            case SATURATION_BRIGHTNESS -> {
                saturation = MathHelper.clamp((x - 14) / 168, 0, 1);
                brightness = 1 - MathHelper.clamp((y - 239) / 66, 0, 1);
            }
            case HUE -> hue = MathHelper.clamp((y - 239) / 66, 0, 1);
            case OPACITY -> alpha = Math.round(MathHelper.clamp((x - 210) / 170, 0, 1) * 255);
            case DURATION -> {
                ClientSetting duration = HitColorController.setting("Fade-Duration");
                duration.setNumber(duration.min() + MathHelper.clamp((x - 18) / 166, 0, 1)
                    * (duration.max() - duration.min()));
                return;
            }
        }
        selectedColor.setColor(alpha << 24 | Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF);
    }

    private void selectColor(ClientSetting setting) {
        selectedColor = setting;
        if (setting == null) return;
        Color color = new Color(setting.color(), true);
        float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
        hue = hsb[0];
        saturation = hsb[1];
        brightness = hsb[2];
    }

    private float scale() {
        ClientModule gui = AsiaClient.get().modules().get("clickgui");
        float preferred = parent instanceof PvpClickGuiScreen && gui != null ? (float) gui.number("Scale", 1.0D) : 1.0F;
        return Math.max(0.1F, Math.min(preferred, Math.min((width - 16.0F) / PANEL_WIDTH,
            (height - 16.0F) / PANEL_HEIGHT)));
    }

    private float left() {
        return (width - PANEL_WIDTH * scale()) * 0.5F;
    }

    private float top() {
        return (height - PANEL_HEIGHT * scale()) * 0.5F;
    }

    private static void checker(NVG nvg, float x, float y, int width, int height) {
        for (int row = 0; row < height; row += 4) {
            for (int column = 0; column < width; column += 4) {
                Color color = ((row + column) / 4) % 2 == 0 ? new Color(74, 74, 74) : new Color(48, 48, 48);
                nvg.rect(x + column, y + row, Math.min(4, width - column), Math.min(4, height - row), color, 0.0F);
            }
        }
    }

    private static void text(String value, float x, float y, float height, Color color, float size) {
        AsiaTextRenderer.drawRow(value, x, y, height, color, size, FONT, NvgText.Align.LEFT, false);
    }

    private static boolean inside(float x, float y, float left, float top, float width, float height) {
        return x >= left && y >= top && x < left + width && y < top + height;
    }

    private static Color accent() {
        ClientModule gui = AsiaClient.get().modules().get("clickgui");
        return gui == null || gui.setting("Category-Colors", true) ? new Color(0xE74C3C) : new Color(0x6F247F);
    }

    private static void save() {
        AsiaClient.get().saveConfig();
    }

    @Override
    public void close() {
        save();
        client.setScreen(parent);
    }

    @Override
    public void removed() {
        save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
