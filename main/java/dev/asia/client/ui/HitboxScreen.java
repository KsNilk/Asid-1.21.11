package dev.asia.client.ui;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.github.noamm9.nvgrenderer.nvg.Font;
import com.github.noamm9.nvgrenderer.nvg.NVG;
import com.github.noamm9.nvgrenderer.nvg.enums.Gradient;
import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;
import dev.asia.client.render.AsiaTextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.nanovg.NanoVG;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class HitboxScreen extends Screen {
    private static final int PANEL_WIDTH = 394;
    private static final int PANEL_HEIGHT = 340;
    private static final int CONTENT_X = 118;
    private static final int CONTENT_WIDTH = 262;
    private static final Font FONT = new Font("assets/asia/font/lato_bold.ttf");
    private static final Color TEXT = new Color(223, 223, 223);
    private static final Color MUTED = new Color(144, 144, 144);
    private static final String[] PAGES = {"Style", "Outline", "Sides", "Eyes", "Ray"};
    private static final String[] ELEMENTS = {"", "Outline...", "Sides...", "Eye-Height...", "View-Ray..."};
    private static final String OVERRIDE_GENERAL = "Override-General";

    private final Screen parent;
    private final ClientModule module;
    private final List<ClientSetting> categories;
    private int category = -1;
    private int page;
    private ClientSetting selectedColor;
    private ClientSetting draggedNumber;
    private Control dragged;
    private float hue;
    private float saturation;
    private float brightness;

    private enum Control {
        SATURATION_BRIGHTNESS,
        HUE,
        OPACITY,
        NUMBER
    }

    private record Row(ClientSetting setting, int y, int height) {
    }

    public HitboxScreen(Screen parent) {
        super(Text.literal("Hitbox"));
        this.parent = parent;
        module = AsiaClient.get().modules().get("hitbox");
        categories = module == null ? List.of() : module.settings().stream()
            .filter(setting -> setting.type() == ClientSetting.Type.GROUP).toList();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    public void renderNanoVg(NVG nvg, int mouseX, int mouseY) {
        if (module == null) return;
        nvg.rect(0, 0, width, height, new Color(1, 1, 1, 150), 0.0F);
        float scale = scale();
        nvg.push();
        try {
            NanoVG.nvgTranslate(nvg.getVg(), left(), top());
            NanoVG.nvgScale(nvg.getVg(), scale, scale);
            float x = (mouseX - left()) / scale;
            float y = (mouseY - top()) / scale;
            nvg.rect(-1, -1, PANEL_WIDTH + 2, PANEL_HEIGHT + 2, accent(), 0.0F);
            nvg.rect(0, 0, PANEL_WIDTH, PANEL_HEIGHT, new Color(26, 26, 26), 0.0F);
            nvg.rect(3, 26, PANEL_WIDTH - 6, PANEL_HEIGHT - 29, new Color(35, 35, 35), 0.0F);
            nvg.image("assets/asia/textures/client/categories/visual.png", 9, 8, 10, 10, 0.0F);
            text("Hitbox", 26, 4, 18, TEXT, 11.0F);
            text("back", PANEL_WIDTH - 31, 4, 18,
                inside(x, y, PANEL_WIDTH - 40, 0, 40, 25) ? Color.WHITE : MUTED, 9.0F);
            renderCategories(nvg, x, y);
            text(category < 0 ? "Global" : label(categories.get(category).name()), CONTENT_X, 33, 18, TEXT, 10.0F);
            if (inheritsGeneral()) text("Using General", 310, 33, 18, MUTED, 8.0F);
            if (category >= 0) renderPages(nvg, x, y);
            else text("Settings for every category", CONTENT_X, 56, 18, MUTED, 8.5F);

            String description = inheritsGeneral()
                ? "To customize this category, turn off Use general settings under Style."
                : "Changes are saved automatically";
            for (Row row : rows()) {
                renderRow(nvg, row, x, y);
                if (inside(x, y, CONTENT_X, row.y(), CONTENT_WIDTH, row.height())) {
                    description = OVERRIDE_GENERAL.equals(row.setting().name())
                        ? "Use the same settings as General. Turn off to customize this category."
                        : row.setting().description();
                }
            }
            if (selectedColor != null && page > 0 && !inheritsGeneral()) {
                nvg.rect(CONTENT_X, 215, CONTENT_WIDTH, 1, new Color(67, 67, 67), 0.0F);
                renderColorPicker(nvg);
            }
            text(fit(description, PANEL_WIDTH - 28, 8.0F), 14, 321, 14, MUTED, 8.0F);
        } finally {
            nvg.pop();
        }
    }

    private void renderCategories(NVG nvg, float mouseX, float mouseY) {
        for (int index = -1; index < categories.size(); index++) {
            int y = 35 + (index + 1) * 18;
            boolean selected = category == index;
            Color fill = selected ? new Color(54, 45, 57)
                : inside(mouseX, mouseY, 10, y, 98, 17) ? new Color(49, 49, 49) : new Color(40, 40, 40);
            nvg.rect(10, y, 98, 17, fill, 0.0F);
            if (selected) nvg.rect(10, y, 2, 17, accent(), 0.0F);
            text(index < 0 ? "Global" : label(categories.get(index).name()), 16, y, 17,
                selected ? TEXT : MUTED, 8.5F);
        }
    }

    private void renderPages(NVG nvg, float mouseX, float mouseY) {
        for (int index = 0; index < PAGES.length; index++) {
            int x = CONTENT_X + index * 53;
            Color fill = page == index ? new Color(54, 45, 57)
                : inside(mouseX, mouseY, x, 57, 50, 18) ? new Color(49, 49, 49) : new Color(40, 40, 40);
            nvg.rect(x, 57, 50, 18, fill, 0.0F);
            if (page == index) nvg.rect(x, 73, 50, 2, accent(), 0.0F);
            text(PAGES[index], x + 4, 57, 18, page == index ? TEXT : MUTED, 8.0F);
        }
    }

    private void renderRow(NVG nvg, Row row, float mouseX, float mouseY) {
        ClientSetting setting = row.setting();
        boolean editable = editable(setting);
        boolean hovered = inside(mouseX, mouseY, CONTENT_X, row.y(), CONTENT_WIDTH, row.height());
        Color fill = setting == selectedColor ? new Color(54, 45, 57)
            : hovered && editable ? new Color(49, 49, 49) : new Color(40, 40, 40);
        nvg.rect(CONTENT_X, row.y(), CONTENT_WIDTH, row.height(), fill, 0.0F);
        Color foreground = editable ? TEXT : MUTED;
        text(label(setting.name()), CONTENT_X + 4, row.y(), 20, foreground, 9.0F);
        switch (setting.type()) {
            case BOOLEAN -> {
                boolean enabled = OVERRIDE_GENERAL.equals(setting.name()) ? !setting.enabled() : setting.enabled();
                nvg.rect(CONTENT_X + CONTENT_WIDTH - 20, row.y() + 6, 11, 8, new Color(26, 26, 26), 0.0F);
                if (enabled) nvg.rect(CONTENT_X + CONTENT_WIDTH - 18, row.y() + 8, 7, 4,
                    editable ? accent() : MUTED, 0.0F);
            }
            case ENUM -> {
                String value = setting.option() + " >";
                text(value, CONTENT_X + CONTENT_WIDTH - 7 - textWidth(value, 8.5F), row.y(), 20, foreground, 8.5F);
            }
            case NUMBER -> {
                String value = numberLabel(setting);
                text(value, CONTENT_X + CONTENT_WIDTH - 7 - textWidth(value, 8.5F), row.y(), 20, foreground, 8.5F);
                float progress = (float) ((setting.number() - setting.min()) / (setting.max() - setting.min()));
                int trackWidth = CONTENT_WIDTH - 12;
                nvg.rect(CONTENT_X + 6, row.y() + 23, trackWidth, 3, new Color(63, 63, 63), 0.0F);
                if (progress > 0) nvg.rect(CONTENT_X + 6, row.y() + 23, trackWidth * progress, 3,
                    editable ? accent() : MUTED, 0.0F);
                nvg.rect(CONTENT_X + 5 + trackWidth * progress, row.y() + 20, 2, 9, foreground, 0.0F);
            }
            case COLOR -> {
                if (setting == selectedColor) nvg.rect(CONTENT_X, row.y(), 2, row.height(), accent(), 0.0F);
                checker(nvg, CONTENT_X + CONTENT_WIDTH - 31, row.y() + 5, 22, 10);
                nvg.rect(CONTENT_X + CONTENT_WIDTH - 31, row.y() + 5, 22, 10,
                    new Color(setting.color(), true), 0.0F);
            }
            default -> {
            }
        }
    }

    private List<Row> rows() {
        List<ClientSetting> settings;
        if (category < 0) {
            settings = module.settings().stream().filter(setting -> setting.type() != ClientSetting.Type.GROUP).toList();
        } else if (page == 0) {
            settings = categories.get(category).children().stream()
                .filter(setting -> setting.type() != ClientSetting.Type.GROUP).toList();
        } else {
            settings = element().children();
        }
        List<Row> rows = new ArrayList<>();
        int y = 82;
        for (ClientSetting setting : settings) {
            int height = setting.type() == ClientSetting.Type.NUMBER ? 31 : 22;
            rows.add(new Row(setting, y, height));
            y += height + 3;
        }
        return rows;
    }

    private ClientSetting element() {
        return categories.get(category).children().stream()
            .filter(setting -> setting.name().equals(ELEMENTS[page])).findFirst().orElseThrow();
    }

    private boolean inheritsGeneral() {
        if (category < 0) return false;
        return categories.get(category).children().stream()
            .filter(setting -> setting.name().equals(OVERRIDE_GENERAL))
            .anyMatch(setting -> !setting.enabled());
    }

    private boolean editable(ClientSetting setting) {
        return !inheritsGeneral() || setting.name().equals(OVERRIDE_GENERAL) || setting.name().equals("Show-Grounded");
    }

    private void renderColorPicker(NVG nvg) {
        Color color = new Color(selectedColor.color(), true);
        text(label(selectedColor.name()), 122, 219, 16, TEXT, 9.0F);
        text("Opacity " + Math.round(color.getAlpha() / 255.0F * 100) + "%", 276, 219, 16, MUTED, 8.0F);
        nvg.gradientRect(122, 239, 128, 66, Color.WHITE,
            new Color(Color.HSBtoRGB(hue, 1.0F, 1.0F)), Gradient.LEFT_RIGHT, 0.0F);
        nvg.gradientRect(122, 239, 128, 66, new Color(0, 0, 0, 0), Color.BLACK, Gradient.TOP_BOTTOM, 0.0F);
        for (int index = 0; index < 6; index++) {
            nvg.gradientRect(258, 239 + index * 11, 10, 11,
                new Color(Color.HSBtoRGB(index / 6.0F, 1.0F, 1.0F)),
                new Color(Color.HSBtoRGB((index + 1) / 6.0F, 1.0F, 1.0F)), Gradient.TOP_BOTTOM, 0.0F);
        }
        nvg.hollowRect(120 + saturation * 128, 237 + (1 - brightness) * 66, 4, 4, 1, Color.WHITE, 0.0F);
        nvg.rect(256, 238.5F + hue * 66, 14, 1, Color.WHITE, 0.0F);
        checker(nvg, 276, 239, 100, 10);
        nvg.gradientRect(276, 239, 100, 10,
            new Color(color.getRed(), color.getGreen(), color.getBlue(), 0),
            new Color(color.getRed(), color.getGreen(), color.getBlue(), 255), Gradient.LEFT_RIGHT, 0.0F);
        nvg.rect(275.5F + color.getAlpha() / 255.0F * 100, 237, 1, 14, Color.WHITE, 0.0F);
        checker(nvg, 276, 259, 100, 46);
        nvg.rect(276, 259, 100, 46, color, 0.0F);
        text(String.format(Locale.ROOT, "#%08X", selectedColor.color()), 282, 273, 18, Color.WHITE, 8.5F);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (module == null || click.button() > 1) return super.mouseClicked(click, doubled);
        float x = (float) (click.x() - left()) / scale();
        float y = (float) (click.y() - top()) / scale();
        if (click.button() == 0) {
            if (inside(x, y, PANEL_WIDTH - 40, 0, 40, 25)) {
                close();
                return true;
            }
            for (int index = -1; index < categories.size(); index++) {
                if (inside(x, y, 10, 35 + (index + 1) * 18, 98, 17)) {
                    selectCategory(index);
                    return true;
                }
            }
            if (category >= 0) {
                for (int index = 0; index < PAGES.length; index++) {
                    if (inside(x, y, CONTENT_X + index * 53, 57, 50, 18)) {
                        page = index;
                        selectColor(page == 0 ? null : element().children().stream()
                            .filter(setting -> setting.name().equals("Color")).findFirst().orElseThrow());
                        return true;
                    }
                }
            }
        }
        for (Row row : rows()) {
            ClientSetting setting = row.setting();
            if (!inside(x, y, CONTENT_X, row.y(), CONTENT_WIDTH, row.height())) continue;
            if (!editable(setting)) return true;
            if (setting.type() == ClientSetting.Type.ENUM) {
                int index = setting.options().indexOf(setting.option());
                setting.setOption(setting.options().get(Math.floorMod(index + (click.button() == 0 ? 1 : -1),
                    setting.options().size())));
                save();
            } else if (click.button() == 0) {
                switch (setting.type()) {
                    case BOOLEAN -> {
                        setting.toggle();
                        save();
                    }
                    case COLOR -> selectColor(setting);
                    case NUMBER -> {
                        draggedNumber = setting;
                        dragged = Control.NUMBER;
                        updateDragged(x, y);
                    }
                    default -> {
                    }
                }
            }
            return true;
        }
        if (click.button() == 0 && selectedColor != null && !inheritsGeneral()) {
            if (inside(x, y, 122, 239, 128, 66)) dragged = Control.SATURATION_BRIGHTNESS;
            else if (inside(x, y, 256, 237, 14, 70)) dragged = Control.HUE;
            else if (inside(x, y, 276, 237, 100, 14)) dragged = Control.OPACITY;
            if (dragged != null) {
                updateDragged(x, y);
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (module == null || dragged != null || verticalAmount == 0) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        float x = (float) (mouseX - left()) / scale();
        float y = (float) (mouseY - top()) / scale();
        for (Row row : rows()) {
            ClientSetting setting = row.setting();
            if (setting.type() == ClientSetting.Type.NUMBER && editable(setting)
                && inside(x, y, CONTENT_X, row.y(), CONTENT_WIDTH, row.height())) {
                setting.setNumber(setting.number() + Math.signum(verticalAmount) * setting.step());
                save();
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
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
        draggedNumber = null;
        save();
        return true;
    }

    private void updateDragged(float x, float y) {
        if (dragged == Control.NUMBER) {
            draggedNumber.setNumber(draggedNumber.min() + MathHelper.clamp((x - CONTENT_X - 6) / (CONTENT_WIDTH - 12), 0, 1)
                * (draggedNumber.max() - draggedNumber.min()));
            return;
        }
        int alpha = selectedColor.color() >>> 24;
        switch (dragged) {
            case SATURATION_BRIGHTNESS -> {
                saturation = MathHelper.clamp((x - 122) / 128, 0, 1);
                brightness = 1 - MathHelper.clamp((y - 239) / 66, 0, 1);
            }
            case HUE -> hue = MathHelper.clamp((y - 239) / 66, 0, 1);
            case OPACITY -> alpha = Math.round(MathHelper.clamp((x - 276) / 100, 0, 1) * 255);
            default -> {
            }
        }
        selectedColor.setColor(alpha << 24 | Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF);
    }

    private void selectCategory(int index) {
        category = index;
        page = 0;
        selectColor(null);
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

    private static String label(String name) {
        return switch (name) {
            case OVERRIDE_GENERAL -> "Use general settings";
            case "Toggled" -> "F3+B visibility";
            case "Retain-Toggle" -> "Remember F3+B state";
            case "I-Frame-Color" -> "I-frame color";
            default -> name.replace("...", "").replace('-', ' ');
        };
    }

    private static String numberLabel(ClientSetting setting) {
        double value = setting.number();
        String number = value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
        return setting.name().equals("Thickness") ? number + "x" : number;
    }

    private static String fit(String value, float maxWidth, float size) {
        if (textWidth(value, size) <= maxWidth) return value;
        int end = value.length();
        while (end > 0 && textWidth(value.substring(0, end) + "...", size) > maxWidth) end--;
        return value.substring(0, end) + "...";
    }

    private static float textWidth(String value, float size) {
        return AsiaTextRenderer.width(value, size, FONT);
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
        return gui == null || gui.setting("Category-Colors", true)
            ? new Color(ModuleCategory.VISUALS.color(), true) : new Color(0x6F247F);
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
