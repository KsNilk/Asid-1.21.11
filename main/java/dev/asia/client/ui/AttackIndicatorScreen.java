package dev.asia.client.ui;

import dev.asia.client.AsiaClient;
import dev.asia.client.attackindicator.AttackIndicatorRenderer;
import dev.asia.client.attackindicator.AttackIndicatorSettings;
import dev.asia.client.attackindicator.AttackIndicatorSettings.Channel;
import dev.asia.client.attackindicator.AttackIndicatorSettings.Sound;
import dev.asia.client.attackindicator.AttackIndicatorSettings.Style;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ModuleCategory;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import static dev.asia.client.attackindicator.AttackIndicatorSettings.MAX_OFFSET;

public final class AttackIndicatorScreen extends Screen {
    private static final int PANEL_WIDTH = 440;
    private static final int PANEL_HEIGHT = 316;
    private static final int CONTENT_X = 174;
    private static final int CONTENT_WIDTH = 252;
    private static final int FIELD = 0xFF14161C;
    private static final int HOVER = 0xFF353945;
    private static final int BORDER = 0xFF464952;
    private static final Rect PREVIEW = new Rect(14, 87, 146, 143);
    private static final Rect DONE = new Rect(348, 9, 78, 20);
    private static final Style[] STYLES = Style.values();
    private static final Sound[] SOUNDS = Sound.values();
    private static final Page[] PAGES = Page.values();
    private static final ColorTarget[] COLORS = ColorTarget.values();
    private static final List<Channel> WEAPON_CHANNELS = List.of(Channel.SWORDS, Channel.AXES, Channel.TRIDENT,
        Channel.SPEAR, Channel.PICKAXES, Channel.SHOVELS, Channel.NON_WEAPONS);
    private static final List<Channel> OTHER_CHANNELS = List.of(Channel.ENDER_PEARL, Channel.CHORUS_FRUIT,
        Channel.BOW, Channel.SHIELD, Channel.WIND_CHARGE, Channel.CONSUMABLE, Channel.STORAGE, Channel.SLEEP,
        Channel.BLOCK_BREAKING);
    private static final List<Toggle> STYLE_TOGGLES = List.of(
        new Toggle("横向进度条", "Horizontal bar", settings -> settings.horizontal,
            (settings, value) -> settings.horizontal = value),
        new Toggle("显示物品图标", "Item icon", settings -> settings.showIcon,
            (settings, value) -> settings.showIcon = value),
        new Toggle("始终显示", "Always show", settings -> settings.alwaysShow,
            (settings, value) -> settings.alwaysShow = value),
        new Toggle("在 HUD 编辑器显示", "HUD editor", settings -> settings.showInHudEditor,
            (settings, value) -> settings.showInHudEditor = value),
        new Toggle("锁定原版位置", "Lock position", settings -> settings.lockToVanillaPosition,
            (settings, value) -> settings.lockToVanillaPosition = value),
        new Toggle("原版反色混合", "Vanilla blend", settings -> settings.vanillaBlending,
            (settings, value) -> settings.vanillaBlending = value)
    );
    private static final List<Toggle> COLOR_TOGGLES = List.of(
        new Toggle("随进度变色", "Dynamic color", settings -> settings.dynamicColor,
            (settings, value) -> settings.dynamicColor = value),
        new Toggle("背景", "Background", settings -> settings.background,
            (settings, value) -> settings.background = value),
        new Toggle("描边", "Border", settings -> settings.border, (settings, value) -> settings.border = value)
    );
    private static final List<Slider> POSITION_SLIDERS = List.of(
        new Slider("横向偏移", "X offset", -MAX_OFFSET, MAX_OFFSET, "", settings -> settings.offsetX,
            (settings, value) -> settings.offsetX = value),
        new Slider("纵向偏移", "Y offset", -MAX_OFFSET, MAX_OFFSET, "", settings -> settings.offsetY,
            (settings, value) -> settings.offsetY = value),
        new Slider("缩放", "Scale", 50, 300, "%", settings -> Math.round(settings.scale * 100),
            (settings, value) -> settings.scale = value / 100F)
    );
    private static final Slider BORDER_SLIDER = new Slider("描边粗细", "Border width", 1, 3, "",
        settings -> settings.borderThickness, (settings, value) -> settings.borderThickness = value);

    private final Screen parent;
    private final AttackIndicatorSettings settings;
    private final boolean chinese;
    private final int accent;
    private final ItemStack previewItem = new ItemStack(Items.DIAMOND_SWORD);
    private Page page = Page.STYLE;
    private ColorTarget colorTarget = ColorTarget.INDICATOR;
    private boolean previewReady;
    private boolean dirty;
    private Slider draggedSlider;
    private int draggedColorChannel = -1;
    private Rect dragTrack;

    public AttackIndicatorScreen(Screen parent) {
        super(Text.literal(parent instanceof PvpClickGuiScreen && ClientGui.isChinese()
            ? "攻击冷却指示器" : "Attack Indicator"));
        this.parent = parent;
        settings = AttackIndicatorSettings.get();
        chinese = parent instanceof PvpClickGuiScreen && ClientGui.isChinese();
        ClientModule gui = AsiaClient.get().modules().get("clickgui");
        accent = gui == null || gui.setting("Category-Colors", true) ? ModuleCategory.COMBAT.color() : 0xFFA63BC7;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        context.fill(0, 0, width, height, 0xAA000000);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        float scale = scale();
        double x = (mouseX - left()) / scale;
        double y = (mouseY - top()) / scale;
        context.getMatrices().pushMatrix();
        try {
            context.getMatrices().translate(left(), top());
            context.getMatrices().scale(scale, scale);
            fill(context, new Rect(-1, -1, PANEL_WIDTH + 2, PANEL_HEIGHT + 2), BORDER);
            fill(context, new Rect(0, 0, PANEL_WIDTH, PANEL_HEIGHT), Theme.PANEL);
            fill(context, new Rect(0, 0, PANEL_WIDTH, 38), Theme.BASE);
            fill(context, new Rect(0, 0, PANEL_WIDTH, 2), accent);
            text(context, label("攻击冷却指示器", "Attack Indicator"), 14, 15, Theme.TEXT);
            button(context, DONE, label("完成", "Done"), false, x, y);
            for (int index = 0; index < PAGES.length; index++) {
                Page tab = PAGES[index];
                button(context, pageTab(index), label(tab.chinese, tab.english), tab == page, x, y);
            }
            renderPreview(context, x, y);
            switch (page) {
                case STYLE -> renderStyle(context, x, y);
                case COLORS -> renderColors(context, x, y);
                case CHANNELS -> renderChannels(context, x, y);
                case SOUNDS -> renderSounds(context, x, y);
            }
        } finally {
            context.getMatrices().popMatrix();
        }
    }

    private void renderPreview(DrawContext context, double mouseX, double mouseY) {
        text(context, label("预览", "Preview"), PREVIEW.x(), PREVIEW.y() - 15, Theme.TEXT);
        fill(context, PREVIEW, BORDER);
        fill(context, new Rect(PREVIEW.x() + 1, PREVIEW.y() + 1, PREVIEW.width() - 2, PREVIEW.height() - 2), FIELD);
        int centerX = PREVIEW.x() + PREVIEW.width() / 2;
        int centerY = PREVIEW.y() + PREVIEW.height() / 2;
        int offsetX = usesLockedPosition() ? 0 : Math.round(settings.offsetX / 5F);
        int offsetY = usesLockedPosition() ? 0 : Math.round(settings.offsetY / 5F);
        fill(context, new Rect(centerX - 4, centerY, 9, 1), Theme.MUTED);
        fill(context, new Rect(centerX, centerY - 4, 1, 9), Theme.MUTED);
        int hotbarY = PREVIEW.bottom() - 31;
        for (int slot = 0; slot < 9; slot++) {
            fill(context, new Rect(centerX - 40 + slot * 9, hotbarY, 8, 8), slot == 4 ? BORDER : Theme.SURFACE);
        }
        int anchorX = settings.style == Style.VANILLA_HOTBAR ? centerX + 49 : centerX;
        int anchorY = switch (settings.style) {
            case VANILLA_CROSSHAIR -> centerY + 11;
            case VANILLA_HOTBAR -> hotbarY + 4;
            default -> centerY + 22;
        };
        float indicatorScale = usesLockedPosition() ? 1F : settings.scale;
        int sideMargin = Math.round((vanillaStyle() ? 10 : 19) * indicatorScale);
        int topMargin = Math.round(10 * indicatorScale);
        int bottomMargin = Math.round((settings.style == Style.VANILLA_CROSSHAIR && previewReady ? 15 : 10) * indicatorScale);
        anchorX = Math.clamp(anchorX + offsetX, PREVIEW.x() + sideMargin, PREVIEW.right() - sideMargin);
        anchorY = Math.clamp(anchorY + offsetY, PREVIEW.y() + topMargin, PREVIEW.bottom() - bottomMargin);
        float progress = previewReady ? 1F : 0.15F + (System.nanoTime() % 1_600_000_000L) / 2_000_000_000F;
        context.enableScissor(PREVIEW.x() + 1, PREVIEW.y() + 1, PREVIEW.right() - 1, PREVIEW.bottom() - 1);
        try {
            AttackIndicatorRenderer.renderPreview(context, settings, anchorX, anchorY, progress, previewReady, previewItem);
        } finally {
            context.disableScissor();
        }
        button(context, previewButton(false), label("冷却中", "Charging"), !previewReady, mouseX, mouseY);
        button(context, previewButton(true), label("已就绪", "Ready"), previewReady, mouseX, mouseY);
    }

    private void renderStyle(DrawContext context, double mouseX, double mouseY) {
        button(context, contentRow(87, 25), styleName(), true, mouseX, mouseY);
        button(context, new Rect(CONTENT_X, 87, 26, 25), "<", false, mouseX, mouseY);
        button(context, new Rect(CONTENT_X + CONTENT_WIDTH - 26, 87, 26, 25), ">", false, mouseX, mouseY);
        for (int index = 0; index < STYLE_TOGGLES.size(); index++) {
            drawToggle(context, styleToggle(index), STYLE_TOGGLES.get(index), styleToggleEnabled(index), mouseX, mouseY);
        }
        for (int index = 0; index < POSITION_SLIDERS.size(); index++) {
            Slider slider = POSITION_SLIDERS.get(index);
            drawSlider(context, positionSlider(index), label(slider.chinese, slider.english),
                slider.get.applyAsInt(settings), slider.min, slider.max, slider.unit, !usesLockedPosition(), accent, mouseX, mouseY);
        }
    }

    private void renderColors(DrawContext context, double mouseX, double mouseY) {
        for (int index = 0; index < COLOR_TOGGLES.size(); index++) {
            drawToggle(context, colorToggle(index), COLOR_TOGGLES.get(index), true, mouseX, mouseY);
        }
        for (int index = 0; index < COLORS.length; index++) {
            ColorTarget target = COLORS[index];
            button(context, colorTab(index), label(target.chinese, target.english), colorTarget == target, mouseX, mouseY);
        }
        int color = colorTarget.get.applyAsInt(settings);
        String hex = String.format(Locale.ROOT, "#%08X", color);
        int colorX = CONTENT_X + CONTENT_WIDTH - 18;
        fill(context, new Rect(colorX, 139, 18, 9), BORDER);
        fill(context, new Rect(colorX + 1, 140, 8, 7), 0xFF373A46);
        fill(context, new Rect(colorX + 9, 140, 8, 7), 0xFF999DAE);
        fill(context, new Rect(colorX + 1, 140, 16, 7), color);
        text(context, hex, colorX - 5 - textRenderer.getWidth(hex), 139, Theme.MUTED);
        for (int index = 0; index < 4; index++) {
            String channel = switch (index) {
                case 0 -> label("红", "Red");
                case 1 -> label("绿", "Green");
                case 2 -> label("蓝", "Blue");
                default -> label("不透明度", "Opacity");
            };
            int channelColor = switch (index) {
                case 0 -> 0xFFF56F78;
                case 1 -> 0xFF7ED6A0;
                case 2 -> 0xFF83AFFF;
                default -> 0xFFD8DBE5;
            };
            drawSlider(context, colorSlider(index), channel, color >>> channelShift(index) & 255, 0, 255, "", true,
                channelColor, mouseX, mouseY);
        }
        drawSlider(context, borderSlider(), label(BORDER_SLIDER.chinese, BORDER_SLIDER.english),
            settings.borderThickness, BORDER_SLIDER.min, BORDER_SLIDER.max, "", settings.border, accent, mouseX, mouseY);
    }

    private void renderChannels(DrawContext context, double mouseX, double mouseY) {
        text(context, label("攻击冷却", "Attack cooldowns"), CONTENT_X, 85, Theme.MUTED);
        text(context, label("其他指示器", "Other indicators"), CONTENT_X + 128, 85, Theme.MUTED);
        drawChannels(context, WEAPON_CHANNELS, 0, mouseX, mouseY);
        drawChannels(context, OTHER_CHANNELS, 1, mouseX, mouseY);
    }

    private void drawChannels(DrawContext context, List<Channel> channels, int column, double mouseX, double mouseY) {
        for (int index = 0; index < channels.size(); index++) {
            Channel channel = channels.get(index);
            toggle(context, channelRow(column, index), channelName(channel), settings.channels.contains(channel), true, mouseX, mouseY);
        }
    }

    private void renderSounds(DrawContext context, double mouseX, double mouseY) {
        for (int index = 0; index < 2; index++) {
            boolean attack = index == 0;
            Sound sound = attack ? settings.vanillaSound : settings.customSound;
            text(context, attack ? label("攻击冷却就绪", "Attack cooldown ready") : label("其他冷却就绪", "Other cooldown ready"),
                CONTENT_X, 90 + index * 60, Theme.TEXT);
            button(context, soundChoice(index), "<  " + soundName(sound) + "  >", false, mouseX, mouseY);
            button(context, soundPreview(index), label("试听", "Listen"), false, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double x = (click.x() - left()) / scale();
        double y = (click.y() - top()) / scale();
        if (DONE.contains(x, y)) {
            close();
            return true;
        }
        for (int index = 0; index < PAGES.length; index++) {
            if (pageTab(index).contains(x, y)) {
                page = PAGES[index];
                return true;
            }
        }
        if (previewButton(false).contains(x, y) || previewButton(true).contains(x, y)) {
            previewReady = previewButton(true).contains(x, y);
            return true;
        }
        boolean handled = switch (page) {
            case STYLE -> clickStyle(x, y);
            case COLORS -> clickColors(x, y);
            case CHANNELS -> clickChannels(WEAPON_CHANNELS, 0, x, y) || clickChannels(OTHER_CHANNELS, 1, x, y);
            case SOUNDS -> clickSounds(x, y);
        };
        return handled || super.mouseClicked(click, doubled);
    }

    private boolean clickStyle(double x, double y) {
        if (contentRow(87, 25).contains(x, y)) {
            int direction = x < CONTENT_X + 26 ? -1 : 1;
            settings.style = STYLES[Math.floorMod(settings.style.ordinal() + direction, STYLES.length)];
            dirty = true;
            return true;
        }
        for (int index = 0; index < STYLE_TOGGLES.size(); index++) {
            if (styleToggleEnabled(index) && styleToggle(index).contains(x, y)) {
                flip(STYLE_TOGGLES.get(index));
                return true;
            }
        }
        if (!usesLockedPosition()) {
            for (int index = 0; index < POSITION_SLIDERS.size(); index++) {
                Rect bounds = positionSlider(index);
                if (bounds.contains(x, y)) {
                    startSlider(POSITION_SLIDERS.get(index), bounds, x);
                    return true;
                }
            }
        }
        return false;
    }

    private boolean clickColors(double x, double y) {
        for (int index = 0; index < COLOR_TOGGLES.size(); index++) {
            if (colorToggle(index).contains(x, y)) {
                flip(COLOR_TOGGLES.get(index));
                return true;
            }
        }
        for (int index = 0; index < COLORS.length; index++) {
            if (colorTab(index).contains(x, y)) {
                colorTarget = COLORS[index];
                return true;
            }
        }
        for (int index = 0; index < 4; index++) {
            Rect bounds = colorSlider(index);
            if (bounds.contains(x, y)) {
                draggedColorChannel = index;
                dragTrack = bounds.track();
                updateDrag(x);
                return true;
            }
        }
        if (settings.border && borderSlider().contains(x, y)) {
            startSlider(BORDER_SLIDER, borderSlider(), x);
            return true;
        }
        return false;
    }

    private boolean clickChannels(List<Channel> channels, int column, double x, double y) {
        for (int index = 0; index < channels.size(); index++) {
            if (channelRow(column, index).contains(x, y)) {
                Channel channel = channels.get(index);
                if (!settings.channels.remove(channel)) settings.channels.add(channel);
                dirty = true;
                return true;
            }
        }
        return false;
    }

    private boolean clickSounds(double x, double y) {
        for (int index = 0; index < 2; index++) {
            Sound sound = index == 0 ? settings.vanillaSound : settings.customSound;
            if (soundPreview(index).contains(x, y)) {
                settings.playSound(sound);
                return true;
            }
            Rect choice = soundChoice(index);
            if (choice.contains(x, y)) {
                Sound next = SOUNDS[Math.floorMod(sound.ordinal() + (x < choice.centerX() ? -1 : 1), SOUNDS.length)];
                if (index == 0) settings.vanillaSound = next;
                else settings.customSound = next;
                dirty = true;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (click.button() == 0 && dragTrack != null) {
            updateDrag((click.x() - left()) / scale());
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (click.button() == 0 && dragTrack != null) {
            draggedSlider = null;
            draggedColorChannel = -1;
            dragTrack = null;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0 && dragTrack == null) {
            double x = (mouseX - left()) / scale();
            double y = (mouseY - top()) / scale();
            int step = verticalAmount > 0 ? 1 : -1;
            if (page == Page.STYLE && !usesLockedPosition()) {
                for (int index = 0; index < POSITION_SLIDERS.size(); index++) {
                    if (positionSlider(index).contains(x, y)) {
                        stepSlider(POSITION_SLIDERS.get(index), step);
                        return true;
                    }
                }
            } else if (page == Page.COLORS && settings.border && borderSlider().contains(x, y)) {
                stepSlider(BORDER_SLIDER, step);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public void removed() {
        if (dirty) {
            AttackIndicatorSettings.save();
            dirty = false;
        }
        super.removed();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void startSlider(Slider slider, Rect bounds, double x) {
        draggedSlider = slider;
        dragTrack = bounds.track();
        updateDrag(x);
    }

    private void updateDrag(double x) {
        double fraction = Math.clamp((x - dragTrack.x()) / dragTrack.width(), 0, 1);
        if (draggedSlider != null) {
            Slider slider = draggedSlider;
            slider.set.accept(settings, slider.min + (int) Math.round(fraction * (slider.max - slider.min)));
        } else {
            int shift = channelShift(draggedColorChannel);
            int selected = colorTarget.get.applyAsInt(settings);
            int channel = (int) Math.round(fraction * 255);
            colorTarget.set.accept(settings, (selected & ~(255 << shift)) | channel << shift);
        }
        dirty = true;
    }

    private void stepSlider(Slider slider, int step) {
        slider.set.accept(settings, Math.clamp(slider.get.applyAsInt(settings) + step, slider.min, slider.max));
        dirty = true;
    }

    private void flip(Toggle toggle) {
        toggle.set.accept(settings, !toggle.get.test(settings));
        dirty = true;
    }

    private boolean usesLockedPosition() {
        return vanillaStyle() && settings.lockToVanillaPosition;
    }

    private boolean vanillaStyle() {
        return settings.style.isVanilla();
    }

    private boolean styleToggleEnabled(int index) {
        return switch (index) {
            case 0 -> settings.style == Style.PROGRESS;
            case 1 -> !vanillaStyle();
            case 4, 5 -> vanillaStyle();
            default -> true;
        };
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

    private void button(DrawContext context, Rect bounds, String name, boolean selected, double mouseX, double mouseY) {
        fill(context, bounds, selected || bounds.contains(mouseX, mouseY) ? HOVER : Theme.SURFACE);
        if (selected) fill(context, new Rect(bounds.x(), bounds.bottom() - 2, bounds.width(), 2), accent);
        text(context, name, bounds.centerX() - textRenderer.getWidth(name) / 2, bounds.centerY() - textRenderer.fontHeight / 2, Theme.TEXT);
    }

    private void drawToggle(DrawContext context, Rect bounds, Toggle toggle, boolean available, double mouseX, double mouseY) {
        toggle(context, bounds, label(toggle.chinese, toggle.english), toggle.get.test(settings), available, mouseX, mouseY);
    }

    private void toggle(DrawContext context, Rect bounds, String name, boolean selected, boolean available,
                        double mouseX, double mouseY) {
        fill(context, bounds, available && bounds.contains(mouseX, mouseY) ? HOVER : Theme.SURFACE);
        text(context, textRenderer.trimToWidth(name, bounds.width() - 31), bounds.x() + 5,
            bounds.centerY() - textRenderer.fontHeight / 2, available ? Theme.TEXT : Theme.MUTED);
        int trackX = bounds.right() - 23;
        int trackY = bounds.centerY() - 4;
        fill(context, new Rect(trackX, trackY, 18, 8), selected && available ? accent : BORDER);
        fill(context, new Rect(trackX + (selected ? 11 : 2), trackY + 2, 5, 4), available ? Theme.TEXT : Theme.MUTED);
    }

    private void drawSlider(DrawContext context, Rect bounds, String name, int value, int min, int max, String unit,
                            boolean available, int trackColor, double mouseX, double mouseY) {
        fill(context, bounds, available && bounds.contains(mouseX, mouseY) ? HOVER : Theme.SURFACE);
        text(context, name, bounds.x() + 5, bounds.y() + 3, available ? Theme.TEXT : Theme.MUTED);
        String displayValue = value + unit;
        text(context, displayValue, bounds.right() - textRenderer.getWidth(displayValue) - 5, bounds.y() + 3, Theme.MUTED);
        Rect track = bounds.track();
        int progress = Math.round((value - min) * track.width() / (float) (max - min));
        fill(context, track, BORDER);
        if (progress > 0 && available) fill(context, new Rect(track.x(), track.y(), progress, track.height()), trackColor);
        fill(context, new Rect(track.x() + progress - 1, track.y() - 1, 3, track.height() + 2),
            available ? Theme.TEXT : Theme.MUTED);
    }

    private void text(DrawContext context, String value, int x, int y, int color) {
        context.drawText(textRenderer, value, x, y, color, false);
    }

    private static void fill(DrawContext context, Rect bounds, int color) {
        context.fill(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(), color);
    }

    private String label(String zh, String en) {
        return chinese ? zh : en;
    }

    private String styleName() {
        return switch (settings.style) {
            case VANILLA_CROSSHAIR -> label("原版准心指示器", "Vanilla crosshair");
            case VANILLA_HOTBAR -> label("原版快捷栏指示器", "Vanilla hotbar");
            case PROGRESS -> label("进度条", "Progress bar");
            case CHECK -> label("对勾与叉号", "Check and cross");
            case DOT -> label("圆点", "Dot");
        };
    }

    private String channelName(Channel channel) {
        return switch (channel) {
            case SWORDS -> label("剑", "Swords");
            case AXES -> label("斧", "Axes");
            case TRIDENT -> label("三叉戟", "Tridents");
            case SPEAR -> label("长矛", "Spears");
            case PICKAXES -> label("镐", "Pickaxes");
            case SHOVELS -> label("锹", "Shovels");
            case NON_WEAPONS -> label("空手和其他物品", "Empty / other");
            case ENDER_PEARL -> label("末影珍珠", "Ender pearl");
            case CHORUS_FRUIT -> label("紫颂果", "Chorus fruit");
            case BOW -> label("弓和弩", "Bows & crossbows");
            case SHIELD -> label("盾牌", "Shields");
            case WIND_CHARGE -> label("风弹", "Wind charge");
            case CONSUMABLE -> label("消耗品", "Consumables");
            case STORAGE -> label("收纳袋等容器物品", "Storage items");
            case SLEEP -> label("睡眠进度", "Sleep");
            case BLOCK_BREAKING -> label("方块破坏", "Block breaking");
        };
    }

    private String soundName(Sound sound) {
        return switch (sound) {
            case OFF -> label("关闭", "Off");
            case CLICK -> label("点击", "Click");
            case PLING -> label("清脆提示", "Pling");
            case CHIME -> label("铃声", "Chime");
        };
    }

    private static Rect pageTab(int index) {
        return new Rect(14 + index * 104, 44, 100, 23);
    }

    private static Rect previewButton(boolean ready) {
        return new Rect(PREVIEW.x() + (ready ? 75 : 0), PREVIEW.bottom() + 6, 71, 19);
    }

    private static Rect contentRow(int y, int height) {
        return new Rect(CONTENT_X, y, CONTENT_WIDTH, height);
    }

    private static Rect styleToggle(int index) {
        return new Rect(CONTENT_X + index % 2 * 128, 118 + index / 2 * 22, 124, 19);
    }

    private static Rect positionSlider(int index) {
        return contentRow(186 + index * 37, 32);
    }

    private static Rect colorToggle(int index) {
        return new Rect(CONTENT_X + index * 85, 87, 82, 22);
    }

    private static Rect colorTab(int index) {
        return new Rect(CONTENT_X + index * 51, 115, 48, 20);
    }

    private static Rect colorSlider(int index) {
        return contentRow(155 + index * 28, 24);
    }

    private static Rect borderSlider() {
        return contentRow(267, 32);
    }

    private static Rect channelRow(int column, int index) {
        return new Rect(CONTENT_X + column * 128, 101 + index * 22, 124, 19);
    }

    private static Rect soundChoice(int index) {
        return new Rect(CONTENT_X, 105 + index * 60, 181, 24);
    }

    private static Rect soundPreview(int index) {
        return new Rect(CONTENT_X + 186, 105 + index * 60, 66, 24);
    }

    private static int channelShift(int channel) {
        return ((2 - channel) & 3) * 8;
    }

    private record Rect(int x, int y, int width, int height) {
        int right() { return x + width; }
        int bottom() { return y + height; }
        int centerX() { return x + width / 2; }
        int centerY() { return y + height / 2; }
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < right() && mouseY >= y && mouseY < bottom();
        }
        Rect track() { return new Rect(x + 6, bottom() - 8, width - 12, 3); }
    }

    private record Toggle(String chinese, String english, Predicate<AttackIndicatorSettings> get,
                          BiConsumer<AttackIndicatorSettings, Boolean> set) {}

    private record Slider(String chinese, String english, int min, int max, String unit,
                          ToIntFunction<AttackIndicatorSettings> get, ObjIntConsumer<AttackIndicatorSettings> set) {}

    private enum Page {
        STYLE("样式", "Style"), COLORS("颜色", "Colors"), CHANNELS("触发项目", "Indicators"), SOUNDS("声音", "Sounds");

        private final String chinese;
        private final String english;

        Page(String chinese, String english) {
            this.chinese = chinese;
            this.english = english;
        }
    }

    private enum ColorTarget {
        INDICATOR("主色", "Main", settings -> settings.color, (settings, color) -> settings.color = color),
        LOW("低进度", "Low", settings -> settings.lowColor, (settings, color) -> settings.lowColor = color),
        HIGH("高进度", "High", settings -> settings.highColor, (settings, color) -> settings.highColor = color),
        BACKGROUND("背景", "BG", settings -> settings.backgroundColor, (settings, color) -> settings.backgroundColor = color),
        BORDER("描边", "Border", settings -> settings.borderColor, (settings, color) -> settings.borderColor = color);

        private final String chinese;
        private final String english;
        private final ToIntFunction<AttackIndicatorSettings> get;
        private final ObjIntConsumer<AttackIndicatorSettings> set;

        ColorTarget(String chinese, String english, ToIntFunction<AttackIndicatorSettings> get,
                    ObjIntConsumer<AttackIndicatorSettings> set) {
            this.chinese = chinese;
            this.english = english;
            this.get = get;
            this.set = set;
        }
    }
}
