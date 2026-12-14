package dev.asia.client.ui;

import dev.asia.client.AsiaClient;
import dev.asia.client.crosshair.CrosshairRenderer;
import dev.asia.client.crosshair.CrosshairSettings;
import dev.asia.client.crosshair.CrosshairSettings.Profile;
import dev.asia.client.crosshair.CrosshairSettings.Shape;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ModuleCategory;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.awt.Color;
import java.util.List;
import java.util.Locale;
import java.util.function.ObjIntConsumer;
import java.util.function.ToIntFunction;

public final class CrosshairScreen extends Screen {
    private static final int PANEL_WIDTH = 440;
    private static final int PANEL_HEIGHT = 306;
    private static final int BORDER = 0xFF464952;
    private static final int HOVER = 0xFF353945;
    private static final int FIELD = 0xFF14161C;
    private static final int CELL = 11;
    private static final int GRID_SIZE = CrosshairSettings.GRID_SIZE;
    private static final Rect PREVIEW = new Rect(14, 91, 152, 111);
    private static final Rect GRID = new Rect(182, 113, GRID_SIZE * CELL, GRID_SIZE * CELL);
    private static final Rect COLOR_AREA = new Rect(184, 134, 188, 90);
    private static final Rect HUE_AREA = new Rect(382, 134, 20, 90);
    private static final Rect OPACITY_AREA = new Rect(184, 241, 218, 12);
    private static final Rect SHAPE_BUTTON = new Rect(180, 91, 246, 25);
    private static final Rect PREVIOUS_SHAPE = new Rect(180, 91, 26, 25);
    private static final Rect NEXT_SHAPE = new Rect(400, 91, 26, 25);
    private static final Rect PROFILE_SWITCH = new Rect(180, 123, 119, 22);
    private static final Rect OUTLINE_SWITCH = new Rect(307, 123, 119, 22);
    private static final Rect DOT_SWITCH = new Rect(180, 151, 119, 22);
    private static final Rect RESET_PIXELS = new Rect(356, 113, 70, 22);
    private static final Rect CLEAR_PIXELS = new Rect(356, 141, 70, 22);
    private static final Rect CLOSE_BUTTON = new Rect(346, 9, 80, 20);
    private static final ProfileTab[] PROFILES = ProfileTab.values();
    private static final Page[] PAGES = Page.values();
    private static final PreviewState[] PREVIEWS = PreviewState.values();
    private static final ColorTarget[] COLORS = ColorTarget.values();
    private static final Shape[] SHAPES = Shape.values();

    private final Screen parent;
    private final CrosshairSettings settings;
    private final boolean chinese;
    private final int accent;
    private ProfileTab selectedProfile = ProfileTab.NORMAL;
    private Page page = Page.STYLE;
    private PreviewState previewState = PreviewState.IDLE;
    private ColorTarget colorTarget = ColorTarget.FILL;
    private float hue;
    private float saturation;
    private float brightness;
    private Slider draggedSlider;
    private ColorDrag colorDrag;
    private int strokeButton = -1;
    private int lastPaintedCell = -1;
    private boolean dirty;

    public CrosshairScreen(Screen parent) {
        super(Text.literal(parent instanceof PvpClickGuiScreen && ClientGui.isChinese()
            ? "自定义准心" : "Custom Crosshair"));
        this.parent = parent;
        this.settings = CrosshairSettings.get();
        this.chinese = parent instanceof PvpClickGuiScreen && ClientGui.isChinese();
        ClientModule gui = AsiaClient.get().modules().get("clickgui");
        this.accent = gui == null || gui.setting("Category-Colors", true)
            ? ModuleCategory.COMBAT.color() : 0xFFA63BC7;
        readSelectedColor();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        context.fill(0, 0, width, height, 0xAA000000);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        float scale = scale();
        int left = left();
        int top = top();
        double panelMouseX = (mouseX - left) / scale;
        double panelMouseY = (mouseY - top) / scale;
        context.getMatrices().pushMatrix();
        try {
            context.getMatrices().translate(left, top);
            context.getMatrices().scale(scale, scale);
            fill(context, new Rect(-1, -1, PANEL_WIDTH + 2, PANEL_HEIGHT + 2), BORDER);
            fill(context, new Rect(0, 0, PANEL_WIDTH, PANEL_HEIGHT), Theme.PANEL);
            fill(context, new Rect(0, 0, PANEL_WIDTH, 38), Theme.BASE);
            fill(context, new Rect(0, 0, PANEL_WIDTH, 2), accent);
            text(context, label("自定义准心", "Custom Crosshair"), 14, 16, Theme.TEXT);
            button(context, CLOSE_BUTTON, label("完成", "Done"), false, panelMouseX, panelMouseY);
            for (int index = 0; index < PROFILES.length; index++) {
                ProfileTab tab = PROFILES[index];
                button(context, profileTab(index), label(tab.chinese, tab.english), tab == selectedProfile,
                    panelMouseX, panelMouseY);
            }
            for (int index = 0; index < PAGES.length; index++) {
                Page tab = PAGES[index];
                button(context, pageTab(index), label(tab.chinese, tab.english), tab == page,
                    panelMouseX, panelMouseY);
            }
            renderPreview(context, panelMouseX, panelMouseY);
            renderGlobalOptions(context, panelMouseX, panelMouseY);
            Profile profile = profile();
            switch (page) {
                case STYLE -> renderStyle(context, profile, panelMouseX, panelMouseY);
                case COLORS -> renderColors(context, panelMouseX, panelMouseY);
                case EFFECTS -> renderEffects(context, profile, panelMouseX, panelMouseY);
                case PIXELS -> renderPixels(context, profile, panelMouseX, panelMouseY);
            }
            for (Slider slider : sliders()) {
                renderSlider(context, profile, slider, panelMouseX, panelMouseY);
            }
        } finally {
            context.getMatrices().popMatrix();
        }
    }

    private void renderPreview(DrawContext context, double mouseX, double mouseY) {
        text(context, label("预览", "Preview"), 14, 72, Theme.TEXT);
        fill(context, PREVIEW, BORDER);
        fill(context, PREVIEW.inset(1), FIELD);
        int splitX = PREVIEW.x() + PREVIEW.width() / 2;
        int splitY = PREVIEW.y() + PREVIEW.height() / 2;
        fill(context, new Rect(splitX, PREVIEW.y() + 4, 1, PREVIEW.height() - 8), 0xFF22252D);
        fill(context, new Rect(PREVIEW.x() + 4, splitY, PREVIEW.width() - 8, 1), 0xFF22252D);
        context.enableScissor(PREVIEW.x() + 1, PREVIEW.y() + 1, PREVIEW.right() - 1, PREVIEW.bottom() - 1);
        try {
            Profile profile = profile();
            float phase = (float) ((System.nanoTime() % 1_400_000_000L) / 1_400_000_000.0);
            float pulse = (float) (0.5 - 0.5 * Math.cos(phase * Math.TAU));
            float spread = switch (previewState) {
                case BOW -> profile.dynamicBow ? pulse * profile.bowSpread : 0;
                case ATTACK -> profile.dynamicAttack ? pulse * profile.attackSpread : 0;
                default -> 0;
            };
            CrosshairRenderer.renderPreview(context, splitX, splitY, profile, spread, previewState == PreviewState.LOW_HEALTH);
        } finally {
            context.disableScissor();
        }
        for (int index = 0; index < PREVIEWS.length; index++) {
            PreviewState state = PREVIEWS[index];
            button(context, previewButton(index), label(state.chinese, state.english), previewState == state, mouseX, mouseY);
        }
    }

    private void renderGlobalOptions(DrawContext context, double mouseX, double mouseY) {
        text(context, label("显示规则", "Visibility"), 14, 235, Theme.TEXT);
        toggle(context, globalRow(0), label("第三人称", "Third person"), settings.showInThirdPerson, mouseX, mouseY);
        toggle(context, globalRow(1), label("旁观模式", "Spectator"), settings.showInSpectator, mouseX, mouseY);
        toggle(context, globalRow(2), label("鞘翅烟花提示", "Elytra firework"), settings.showFireworkIndicator, mouseX, mouseY);
    }

    private void renderStyle(DrawContext context, Profile profile, double mouseX, double mouseY) {
        fill(context, SHAPE_BUTTON, Theme.SURFACE);
        String shape = label("形状", "Shape") + "  " + shapeLabel(profile.shape);
        text(context, shape, SHAPE_BUTTON.x() + (SHAPE_BUTTON.width() - textRenderer.getWidth(shape)) / 2,
            SHAPE_BUTTON.y() + (SHAPE_BUTTON.height() - textRenderer.fontHeight) / 2, Theme.TEXT);
        button(context, PREVIOUS_SHAPE, "<", false, mouseX, mouseY);
        button(context, NEXT_SHAPE, ">", false, mouseX, mouseY);
        toggle(context, PROFILE_SWITCH, label("启用此样式", "Use profile"), profile.enabled, mouseX, mouseY);
        toggle(context, OUTLINE_SWITCH, label("描边", "Outline"), profile.outline, mouseX, mouseY);
        toggle(context, DOT_SWITCH, label("中心点", "Center dot"), profile.centerDot, mouseX, mouseY);
    }

    private void renderColors(DrawContext context, double mouseX, double mouseY) {
        for (int index = 0; index < COLORS.length; index++) {
            ColorTarget target = COLORS[index];
            Rect tab = colorTab(index);
            button(context, tab, label(target.chinese, target.english), colorTarget == target, mouseX, mouseY);
            fill(context, new Rect(tab.x() + 3, tab.bottom() - 7, 6, 5), target.get(profile()));
        }
        for (int x = 0; x < COLOR_AREA.width(); x += 3) {
            int right = Math.min(x + 3, COLOR_AREA.width());
            int color = Color.HSBtoRGB(hue, x / (float) (COLOR_AREA.width() - 1), 1);
            context.fillGradient(COLOR_AREA.x() + x, COLOR_AREA.y(), COLOR_AREA.x() + right, COLOR_AREA.bottom(), color, FIELD);
        }
        for (int y = 0; y < HUE_AREA.height(); y++) {
            int color = Color.HSBtoRGB(y / (float) (HUE_AREA.height() - 1), 1, 1);
            fill(context, new Rect(HUE_AREA.x(), HUE_AREA.y() + y, HUE_AREA.width(), 1), color);
        }
        int markerX = COLOR_AREA.x() + Math.round(saturation * (COLOR_AREA.width() - 1));
        int markerY = COLOR_AREA.y() + Math.round((1 - brightness) * (COLOR_AREA.height() - 1));
        outline(context, new Rect(markerX - 3, markerY - 3, 7, 7), Theme.TEXT);
        int hueY = HUE_AREA.y() + Math.round(hue * (HUE_AREA.height() - 1));
        outline(context, new Rect(HUE_AREA.x() - 1, hueY - 1, HUE_AREA.width() + 2, 3), Theme.TEXT);
        int color = colorTarget.get(profile());
        text(context, label("不透明度", "Opacity"), OPACITY_AREA.x(), 229, Theme.MUTED);
        String value = String.format(Locale.ROOT, "#%08X", color);
        text(context, value, OPACITY_AREA.right() - textRenderer.getWidth(value), 229, Theme.TEXT);
        for (int x = 0; x < OPACITY_AREA.width(); x += 4) {
            for (int y = 0; y < OPACITY_AREA.height(); y += 4) {
                int background = ((x / 4 + y / 4) & 1) == 0 ? 0xFF6B707C : 0xFF383C49;
                Rect cell = new Rect(OPACITY_AREA.x() + x, OPACITY_AREA.y() + y,
                    Math.min(4, OPACITY_AREA.width() - x), 4);
                fill(context, cell, background);
            }
        }
        context.getMatrices().pushMatrix();
        try {
            context.getMatrices().translate(OPACITY_AREA.x(), OPACITY_AREA.bottom());
            context.getMatrices().rotate((float) (-Math.PI / 2));
            context.fillGradient(0, 0, OPACITY_AREA.height(), OPACITY_AREA.width(), color & 0xFFFFFF,
                0xFF000000 | color);
        } finally {
            context.getMatrices().popMatrix();
        }
        int alphaX = OPACITY_AREA.x() + (color >>> 24) * (OPACITY_AREA.width() - 1) / 255;
        outline(context, new Rect(alphaX - 1, OPACITY_AREA.y() - 2, 3, OPACITY_AREA.height() + 4), Theme.TEXT);
    }

    private void renderEffects(DrawContext context, Profile profile, double mouseX, double mouseY) {
        toggle(context, effectRow(0), label("拉弓时变形", "Dynamic bow"), profile.dynamicBow, mouseX, mouseY);
        toggle(context, effectRow(1), label("攻击时扩张", "Dynamic attack"), profile.dynamicAttack, mouseX, mouseY);
        toggle(context, effectRow(2), label("低血量变色", "Low-health color"), profile.healthColorShift, mouseX, mouseY);
    }

    private void renderPixels(DrawContext context, Profile profile, double mouseX, double mouseY) {
        text(context, label("左键绘制，右键擦除", "Left draws, right erases"), GRID.x(), 96, Theme.MUTED);
        fill(context, GRID, FIELD);
        int hoveredCell = gridCell(mouseX, mouseY);
        for (int index = 0; index < GRID_SIZE * GRID_SIZE; index++) {
            int column = index % GRID_SIZE;
            int row = index / GRID_SIZE;
            Rect cell = new Rect(GRID.x() + column * CELL, GRID.y() + row * CELL, CELL, CELL);
            int background = column == GRID_SIZE / 2 || row == GRID_SIZE / 2 ? HOVER : Theme.SURFACE;
            fill(context, cell.inset(1), profile.pixels.charAt(index) == '1' ? Theme.TEXT : background);
            if (index == hoveredCell) outline(context, cell, accent);
        }
        button(context, RESET_PIXELS, label("默认图案", "Default"), false, mouseX, mouseY);
        button(context, CLEAR_PIXELS, label("清空", "Clear"), false, mouseX, mouseY);
    }

    private void renderSlider(DrawContext context, Profile profile, Slider slider, double mouseX, double mouseY) {
        Rect bounds = slider.bounds();
        fill(context, bounds, bounds.contains(mouseX, mouseY) ? HOVER : Theme.SURFACE);
        String value = slider.get().applyAsInt(profile) + slider.unit();
        text(context, label(slider.chinese(), slider.english()), bounds.x() + 5, bounds.y() + 4, Theme.TEXT);
        text(context, value, bounds.right() - textRenderer.getWidth(value) - 5, bounds.y() + 4, Theme.MUTED);
        Rect track = slider.track();
        float fraction = Math.clamp((slider.get().applyAsInt(profile) - slider.min()) /
            (float) (slider.max() - slider.min()), 0, 1);
        fill(context, track, BORDER);
        int progress = Math.round(fraction * track.width());
        if (progress > 0) fill(context, new Rect(track.x(), track.y(), progress, track.height()), accent);
        fill(context, new Rect(track.x() + progress - 1, track.y() - 2, 3, track.height() + 4), Theme.TEXT);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double x = (click.x() - left()) / scale();
        double y = (click.y() - top()) / scale();
        int button = click.button();
        if (page == Page.PIXELS && (button == 0 || button == 1) && GRID.contains(x, y)) {
            strokeButton = button;
            lastPaintedCell = -1;
            paintAt(x, y);
            return true;
        }
        if (page == Page.STYLE && button == 0 && (PREVIOUS_SHAPE.contains(x, y) || NEXT_SHAPE.contains(x, y))) {
            Profile profile = profile();
            int direction = PREVIOUS_SHAPE.contains(x, y) ? -1 : 1;
            profile.shape = SHAPES[Math.floorMod(profile.shape.ordinal() + direction, SHAPES.length)];
            dirty = true;
            return true;
        }
        if (button != 0) return super.mouseClicked(click, doubled);
        if (CLOSE_BUTTON.contains(x, y)) {
            close();
            return true;
        }
        for (int index = 0; index < PROFILES.length; index++) {
            if (profileTab(index).contains(x, y)) {
                selectedProfile = PROFILES[index];
                readSelectedColor();
                return true;
            }
        }
        for (int index = 0; index < PAGES.length; index++) {
            if (pageTab(index).contains(x, y)) {
                page = PAGES[index];
                return true;
            }
        }
        for (int index = 0; index < PREVIEWS.length; index++) {
            if (previewButton(index).contains(x, y)) {
                previewState = PREVIEWS[index];
                return true;
            }
        }
        if (globalRow(0).contains(x, y)) settings.showInThirdPerson = !settings.showInThirdPerson;
        else if (globalRow(1).contains(x, y)) settings.showInSpectator = !settings.showInSpectator;
        else if (globalRow(2).contains(x, y)) settings.showFireworkIndicator = !settings.showFireworkIndicator;
        else return clickPage(x, y) || super.mouseClicked(click, doubled);
        dirty = true;
        return true;
    }

    private boolean clickPage(double x, double y) {
        Profile profile = profile();
        for (Slider slider : sliders()) {
            if (slider.bounds().contains(x, y)) {
                draggedSlider = slider;
                updateSlider(x);
                return true;
            }
        }
        switch (page) {
            case STYLE -> {
                if (PROFILE_SWITCH.contains(x, y)) profile.enabled = !profile.enabled;
                else if (OUTLINE_SWITCH.contains(x, y)) profile.outline = !profile.outline;
                else if (DOT_SWITCH.contains(x, y)) profile.centerDot = !profile.centerDot;
                else return false;
            }
            case COLORS -> {
                for (int index = 0; index < COLORS.length; index++) {
                    if (colorTab(index).contains(x, y)) {
                        colorTarget = COLORS[index];
                        readSelectedColor();
                        return true;
                    }
                }
                if (COLOR_AREA.contains(x, y)) colorDrag = ColorDrag.COLOR;
                else if (HUE_AREA.contains(x, y)) colorDrag = ColorDrag.HUE;
                else if (OPACITY_AREA.contains(x, y)) colorDrag = ColorDrag.OPACITY;
                else return false;
                updateColor(x, y);
            }
            case EFFECTS -> {
                if (effectRow(0).contains(x, y)) profile.dynamicBow = !profile.dynamicBow;
                else if (effectRow(1).contains(x, y)) profile.dynamicAttack = !profile.dynamicAttack;
                else if (effectRow(2).contains(x, y)) profile.healthColorShift = !profile.healthColorShift;
                else return false;
            }
            case PIXELS -> {
                if (RESET_PIXELS.contains(x, y)) profile.pixels = CrosshairSettings.defaultPixels();
                else if (CLEAR_PIXELS.contains(x, y)) profile.pixels = "0".repeat(GRID_SIZE * GRID_SIZE);
                else return false;
                profile.shape = Shape.CUSTOM;
            }
        }
        dirty = true;
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        double x = (click.x() - left()) / scale();
        double y = (click.y() - top()) / scale();
        if (click.button() == strokeButton) paintAt(x, y);
        else if (click.button() == 0 && draggedSlider != null) updateSlider(x);
        else if (click.button() == 0 && colorDrag != null) updateColor(x, y);
        else return super.mouseDragged(click, offsetX, offsetY);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (click.button() == strokeButton) {
            strokeButton = -1;
            lastPaintedCell = -1;
            return true;
        }
        if (click.button() == 0 && (draggedSlider != null || colorDrag != null)) {
            draggedSlider = null;
            colorDrag = null;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0 && draggedSlider == null) {
            double x = (mouseX - left()) / scale();
            double y = (mouseY - top()) / scale();
            for (Slider slider : sliders()) {
                if (slider.bounds().contains(x, y)) {
                    Profile profile = profile();
                    int value = slider.get().applyAsInt(profile) + (verticalAmount > 0 ? 1 : -1);
                    slider.set().accept(profile, Math.clamp(value, slider.min(), slider.max()));
                    dirty = true;
                    return true;
                }
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private void paintAt(double x, double y) {
        int cell = gridCell(x, y);
        if (cell == -1) {
            lastPaintedCell = -1;
            return;
        }
        if (cell == lastPaintedCell) return;
        Profile profile = profile();
        char[] pixels = profile.pixels.toCharArray();
        char value = strokeButton == 0 ? '1' : '0';
        int start = lastPaintedCell < 0 ? cell : lastPaintedCell;
        int startX = start % GRID_SIZE;
        int startY = start / GRID_SIZE;
        int deltaX = cell % GRID_SIZE - startX;
        int deltaY = cell / GRID_SIZE - startY;
        int steps = Math.max(Math.abs(deltaX), Math.abs(deltaY));
        pixels[start] = value;
        for (int step = 1; step <= steps; step++) {
            int column = startX + Math.round(deltaX * step / (float) steps);
            int row = startY + Math.round(deltaY * step / (float) steps);
            pixels[row * GRID_SIZE + column] = value;
        }
        profile.pixels = new String(pixels);
        profile.shape = Shape.CUSTOM;
        lastPaintedCell = cell;
        dirty = true;
    }

    private int gridCell(double x, double y) {
        if (!GRID.contains(x, y)) return -1;
        return (int) ((y - GRID.y()) / CELL) * GRID_SIZE + (int) ((x - GRID.x()) / CELL);
    }

    private void updateSlider(double x) {
        Rect track = draggedSlider.track();
        double fraction = Math.clamp((x - track.x()) / track.width(), 0, 1);
        int value = draggedSlider.min() + (int) Math.round(fraction * (draggedSlider.max() - draggedSlider.min()));
        draggedSlider.set().accept(profile(), value);
        dirty = true;
    }

    private void readSelectedColor() {
        int color = colorTarget.get(profile());
        float[] channels = Color.RGBtoHSB(color >>> 16 & 255, color >>> 8 & 255, color & 255, null);
        hue = channels[0];
        saturation = channels[1];
        brightness = channels[2];
    }

    private void updateColor(double x, double y) {
        Profile profile = profile();
        int color = colorTarget.get(profile);
        int alpha = color >>> 24;
        switch (colorDrag) {
            case COLOR -> {
                saturation = fraction(x, COLOR_AREA.x(), COLOR_AREA.width() - 1);
                brightness = 1 - fraction(y, COLOR_AREA.y(), COLOR_AREA.height() - 1);
            }
            case HUE -> hue = fraction(y, HUE_AREA.y(), HUE_AREA.height() - 1);
            case OPACITY -> {
                alpha = Math.round(fraction(x, OPACITY_AREA.x(), OPACITY_AREA.width() - 1) * 255);
                colorTarget.set(profile, alpha << 24 | color & 0xFFFFFF);
                dirty = true;
                return;
            }
        }
        colorTarget.set(profile, alpha << 24 | Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF);
        dirty = true;
    }

    private static float fraction(double position, int start, int length) {
        return (float) Math.clamp((position - start) / length, 0, 1);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public void removed() {
        if (dirty) {
            CrosshairSettings.save();
            dirty = false;
        }
        super.removed();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private float scale() {
        ClientModule gui = AsiaClient.get().modules().get("clickgui");
        float preferred = parent instanceof PvpClickGuiScreen && gui != null ? (float) gui.number("Scale", 1) : 1;
        return Math.clamp(Math.min(preferred, Math.min((width - 12F) / PANEL_WIDTH, (height - 12F) / PANEL_HEIGHT)), 0.1F, 2F);
    }

    private int left() {
        return Math.round((width - PANEL_WIDTH * scale()) / 2F);
    }

    private int top() {
        return Math.round((height - PANEL_HEIGHT * scale()) / 2F);
    }

    private Profile profile() {
        return switch (selectedProfile) {
            case NORMAL -> settings.normal;
            case FRIENDLY -> settings.friendly;
            case ENEMY -> settings.enemy;
            case ELYTRA -> settings.elytra;
        };
    }

    private List<Slider> sliders() {
        return switch (page) {
            case STYLE -> STYLE_SLIDERS;
            case EFFECTS -> EFFECT_SLIDERS;
            default -> List.of();
        };
    }

    private static final List<Slider> STYLE_SLIDERS = List.of(
        new Slider("宽度", "Width", "", styleSlider(0), 0, 20, p -> p.width, (p, value) -> p.width = value),
        new Slider("高度", "Height", "", styleSlider(1), 0, 20, p -> p.height, (p, value) -> p.height = value),
        new Slider("间距", "Gap", "", styleSlider(2), 0, 12, p -> p.gap, (p, value) -> p.gap = value),
        new Slider("粗细", "Thickness", "", styleSlider(3), 1, 6, p -> p.thickness, (p, value) -> p.thickness = value),
        new Slider("点大小", "Dot size", "", styleSlider(4), 1, 12, p -> p.dotSize, (p, value) -> p.dotSize = value),
        new Slider("缩放", "Scale", "%", styleSlider(5), 50, 200, p -> p.scale, (p, value) -> p.scale = value)
    );
    private static final List<Slider> EFFECT_SLIDERS = List.of(
        new Slider("拉弓幅度", "Bow spread", "", effectSlider(0), 0, 20, p -> p.bowSpread, (p, value) -> p.bowSpread = value),
        new Slider("攻击幅度", "Attack spread", "", effectSlider(1), 0, 20, p -> p.attackSpread, (p, value) -> p.attackSpread = value),
        new Slider("生命值阈值", "Health threshold", " HP", effectSlider(2), 1, 20, p -> p.healthThreshold, (p, value) -> p.healthThreshold = value)
    );

    private record Slider(String chinese, String english, String unit, Rect bounds, int min, int max,
                          ToIntFunction<Profile> get, ObjIntConsumer<Profile> set) {
        Rect track() {
            return new Rect(bounds.x() + 6, bounds.bottom() - 8, bounds.width() - 12, 3);
        }
    }

    private static Rect profileTab(int index) {
        return new Rect(14 + index * 104, 44, 100, 22);
    }

    private static Rect pageTab(int index) {
        return new Rect(180 + index * 62, 71, 60, 17);
    }

    private static Rect previewButton(int index) {
        return new Rect(14 + index * 39, 208, 36, 17);
    }

    private static Rect globalRow(int index) {
        return new Rect(14, 246 + index * 18, 152, 16);
    }

    private static Rect effectRow(int index) {
        return new Rect(180, 91 + index * 66, 246, 22);
    }

    private static Rect effectSlider(int index) {
        return new Rect(180, effectRow(index).bottom() + 5, 246, 31);
    }

    private static Rect styleSlider(int index) {
        return new Rect(180 + index % 2 * 127, 181 + index / 2 * 38, 119, 32);
    }

    private static Rect colorTab(int index) {
        return new Rect(180 + index * 83, 96, 80, 24);
    }

    private void button(DrawContext context, Rect bounds, String name, boolean active, double mouseX, double mouseY) {
        fill(context, bounds, active || bounds.contains(mouseX, mouseY) ? HOVER : Theme.SURFACE);
        if (active) fill(context, new Rect(bounds.x(), bounds.bottom() - 2, bounds.width(), 2), accent);
        text(context, name, bounds.x() + (bounds.width() - textRenderer.getWidth(name)) / 2,
            bounds.y() + (bounds.height() - textRenderer.fontHeight) / 2, active ? Theme.TEXT : 0xFFE0E1E8);
    }

    private void toggle(DrawContext context, Rect bounds, String name, boolean enabled, double mouseX, double mouseY) {
        fill(context, bounds, bounds.contains(mouseX, mouseY) ? HOVER : Theme.SURFACE);
        text(context, name, bounds.x() + 5, bounds.y() + (bounds.height() - textRenderer.fontHeight) / 2, Theme.TEXT);
        Rect track = new Rect(bounds.right() - 26, bounds.y() + (bounds.height() - 8) / 2, 19, 8);
        fill(context, track, enabled ? accent : BORDER);
        fill(context, new Rect(track.x() + (enabled ? 12 : 2), track.y() + 2, 5, 4), Theme.TEXT);
    }

    private void text(DrawContext context, String value, int x, int y, int color) {
        context.drawText(textRenderer, value, x, y, color, false);
    }

    private static void outline(DrawContext context, Rect rect, int color) {
        fill(context, new Rect(rect.x(), rect.y(), rect.width(), 1), color);
        fill(context, new Rect(rect.x(), rect.bottom() - 1, rect.width(), 1), color);
        fill(context, new Rect(rect.x(), rect.y(), 1, rect.height()), color);
        fill(context, new Rect(rect.right() - 1, rect.y(), 1, rect.height()), color);
    }

    private static void fill(DrawContext context, Rect rect, int color) {
        context.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), color);
    }

    private String label(String zh, String en) {
        return chinese ? zh : en;
    }

    private String shapeLabel(Shape shape) {
        return switch (shape) {
            case CROSS -> label("十字", "Cross");
            case CIRCLE -> label("圆形", "Circle");
            case ARROW -> label("箭头", "Arrow");
            case TRIANGLE -> label("三角形", "Triangle");
            case SQUARE -> label("方框", "Square");
            case DOT -> label("圆点", "Dot");
            case CIRCLE_DOT -> label("圆环加点", "Circle & dot");
            case X -> "X";
            case CUSTOM -> label("自定义像素", "Custom pixels");
        };
    }

    private record Rect(int x, int y, int width, int height) {
        int right() {
            return x + width;
        }

        int bottom() {
            return y + height;
        }

        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < right() && mouseY >= y && mouseY < bottom();
        }

        Rect inset(int size) {
            return new Rect(x + size, y + size, width - size * 2, height - size * 2);
        }
    }

    private enum ProfileTab {
        NORMAL("普通", "Normal"), FRIENDLY("友方", "Friendly"), ENEMY("敌方", "Enemy"), ELYTRA("鞘翅", "Elytra");

        private final String chinese;
        private final String english;

        ProfileTab(String chinese, String english) {
            this.chinese = chinese;
            this.english = english;
        }
    }

    private enum Page {
        STYLE("样式", "Style"), COLORS("颜色", "Colors"), EFFECTS("动态效果", "Effects"), PIXELS("像素", "Pixels");

        private final String chinese;
        private final String english;

        Page(String chinese, String english) {
            this.chinese = chinese;
            this.english = english;
        }
    }

    private enum PreviewState {
        IDLE("静止", "Idle"), BOW("拉弓", "Bow"), ATTACK("攻击", "Attack"), LOW_HEALTH("低血", "Low HP");

        private final String chinese;
        private final String english;

        PreviewState(String chinese, String english) {
            this.chinese = chinese;
            this.english = english;
        }
    }

    private enum ColorTarget {
        FILL("准心颜色", "Crosshair", p -> p.color, (p, color) -> p.color = color),
        OUTLINE("描边颜色", "Outline", p -> p.outlineColor, (p, color) -> p.outlineColor = color),
        HEALTH("低血量颜色", "Low health", p -> p.healthColor, (p, color) -> p.healthColor = color);

        private final String chinese;
        private final String english;
        private final ToIntFunction<Profile> read;
        private final ObjIntConsumer<Profile> write;

        ColorTarget(String chinese, String english, ToIntFunction<Profile> read, ObjIntConsumer<Profile> write) {
            this.chinese = chinese;
            this.english = english;
            this.read = read;
            this.write = write;
        }

        int get(Profile profile) {
            return read.applyAsInt(profile);
        }

        void set(Profile profile, int color) {
            write.accept(profile, color);
        }
    }

    private enum ColorDrag {
        COLOR, HUE, OPACITY
    }
}
