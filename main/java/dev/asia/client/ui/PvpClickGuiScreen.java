package dev.asia.client.ui;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.github.noamm9.nvgrenderer.nvg.NVG;
import com.github.noamm9.nvgrenderer.nvg.enums.Gradient;
import dev.asia.client.AsiaClient;
import dev.asia.client.armorstatus.ArmorStatusHud;
import dev.asia.client.attackindicator.AttackIndicatorRenderer;
import dev.asia.client.attackindicator.AttackIndicatorSettings;
import dev.asia.client.betterchat.BetterChat;
import dev.asia.client.reachdisplay.ReachDisplay;
import dev.asia.client.crosshair.CrosshairSettings;
import dev.asia.client.hud.AsiaHud;
import dev.asia.client.hud.HudPalette;
import dev.asia.client.hud.PlayerListPosition;
import dev.asia.client.itemcounter.ItemCounterHud;
import dev.asia.client.itemscale.ArtifactDropScale;
import dev.asia.client.itemscale.DropItemScale;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;
import dev.asia.client.render.PvpGlassRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.nanovg.NanoVG;

import java.awt.Color;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

import static dev.asia.client.blockhighlight.BlockHighlightSettings.MODULE_ID;
import static dev.asia.client.ui.PvpSidebarNav.fill;

public final class PvpClickGuiScreen extends Screen {
    private static final float DEFAULT_WIDTH = 640;
    private static final float DEFAULT_HEIGHT = 400;
    private static final float MIN_WINDOW_HEIGHT = 328;
    private static final float WINDOW_RADIUS = 14;
    private static final float CARD_GAP = 7;
    private static final float CARD_X = PvpSidebarNav.WIDTH + PvpSidebarNav.CONTENT_PAD;
    private static final float CARD_HEIGHT = 30;
    private static final float CONTENT_TOP = PvpSidebarNav.HEADER_HEIGHT + 1;
    private static final float CARD_TOP = CONTENT_TOP + 6;
    private static final float BACK_ROW_HEIGHT = 26;
    private static final float OPTION_HEIGHT = 23;
    private static final float COLOR_EDITOR_HEIGHT = 210;
    private static final Color BASE = new Color(24, 26, 31);
    private static final Color PANEL = new Color(35, 39, 47);
    private static final Color BORDER = new Color(70, 73, 82);
    private static final Color TEXT = new Color(0xF3F4F7);
    private static final Color MUTED = new Color(0xA7ADBA);
    private static final Color FAINT = new Color(0x767D8B);
    private static final Color ACCENT = Color.WHITE;
    private static final Color SELECTED = new Color(255, 255, 255, 66);
    private static final Color ACTIVE_TEXT = Color.WHITE;
    private static final Color GLASS_FIELD = new Color(0, 0, 0, 82);
    private static final Color[] THEME_SWATCHES = {
        new Color(0x3B4252), new Color(0xF1F3F7), new Color(0x1B2A5C), new Color(0x2A2C34), Color.BLACK
    };
    private static final List<String> MODULE_ORDER = List.of(
        "hit_color", CrosshairSettings.MODULE_ID, AttackIndicatorSettings.MODULE_ID, ReachDisplay.MODULE_ID, "hitbox", "nametags", "zoom",
        "coolite", "teammates", "hud", "clickgui",
        MODULE_ID, "legendwatch", BetterChat.MODULE_ID, "notification", "nickname", "ping",
        ItemCounterHud.MODULE_ID, DropItemScale.MODULE_ID, ArtifactDropScale.MODULE_ID, "waypoint", "music");
    private static final Comparator<ClientModule> MODULE_SORT = Comparator.comparingInt(module -> {
        int index = MODULE_ORDER.indexOf(module.id());
        return index < 0 ? MODULE_ORDER.size() : index;
    });
    private static final ModuleCategory[] CATEGORIES = {
        ModuleCategory.COMBAT, ModuleCategory.MOVEMENT, ModuleCategory.VISUALS,
        ModuleCategory.PLAYER, ModuleCategory.OTHER
    };

    private final Screen parent;
    private final List<HitTarget> targets = new ArrayList<>();
    private final EditField search = new EditField("", value -> scroll = 0);
    private final Map<ModuleCategory, Float> categoryScroll = new EnumMap<>(ModuleCategory.class);
    private final Map<ClientModule, CardMotion> cardMotion = new HashMap<>();
    private final HitboxGuiSettings hitboxSettings = new HitboxGuiSettings(AsiaClient.get().modules().get("hitbox"));
    private final float[] categoryHover = new float[CATEGORIES.length + 1];
    private ModuleCategory category = ModuleCategory.COMBAT;
    private List<Path> profiles = List.of();
    private boolean guide;
    private final Spring pill = Spring.withPeriod(.3F, .8F);
    private float pillOpacity = 1;
    private float pageOpacity = 1;
    private float windowWidth = DEFAULT_WIDTH;
    private float windowHeight = DEFAULT_HEIGHT;
    private float windowOffsetX;
    private float windowOffsetY;
    private boolean movingWindow;
    private boolean resizingWindow;
    private float shadowLift = 1.2F;
    private float frameDelta;
    private float frameScale = 1;
    private float frameLeft;
    private float frameTop;
    private float frameOpacity = 1;
    private float frameBackdrop;
    private float searchFocus;
    private HudPalette hudPalette;
    private Color sidebarAccent = Color.WHITE;
    private boolean useCategoryColors;
    private long lastFrameAt;
    private long closingAt;
    private int theme;
    private ClientModule selectedModule;
    private float scroll;
    private float visibleScroll;
    private float maxScroll;
    private boolean drawingCards;
    private float cardClipBottom = Float.MAX_VALUE;
    private EditField focusedField;
    private EditField settingField;
    private ClientSetting editingSetting;
    private ClientModule bindingModule;
    private Slider draggedSlider;
    private float dragScale;
    private float mouseX;
    private float mouseY;
    private String tooltip;
    private boolean glassRendered;
    private long glassOpenedAt;
    private boolean hudEditEnabled;
    private String draggedHudId;
    private float hudDragOffsetX;
    private float hudDragOffsetY;

    private static final class CardMotion {
        private final List<ClientSetting> groupPath = new ArrayList<>();
        private final int accentIndex;
        private boolean open;
        private ClientSetting selectedColor;
        private ClientSetting openOptions;
        private float offset;
        private float enabled;
        private float hover;
        private float expanded;
        private final Spring knob;

        private CardMotion(boolean enabled, int accentIndex) {
            this.accentIndex = accentIndex;
            this.enabled = enabled ? 1 : 0;
            knob = new Spring(this.enabled, 520, 30);
        }
    }

    private static final class Spring {
        private final float stiffness;
        private final float damping;
        private float value;
        private float velocity;

        private Spring(float value, float stiffness, float damping) {
            this.value = value;
            this.stiffness = stiffness;
            this.damping = damping;
        }

        private static Spring withPeriod(float seconds, float dampingRatio) {
            float frequency = (float) (2 * Math.PI / seconds);
            return new Spring(0, frequency * frequency, 2 * dampingRatio * frequency);
        }

        private float update(float target, float seconds) {
            while (seconds > 0) {
                float step = Math.min(seconds, 1 / 240F);
                velocity += ((target - value) * stiffness - velocity * damping) * step;
                value += velocity * step;
                seconds -= step;
            }
            if (Math.abs(target - value) < .0001F && Math.abs(velocity) < .001F) snap(target);
            return value;
        }

        private void snap(float target) {
            value = target;
            velocity = 0;
        }
    }

    private record HitTarget(float x, float y, float width, float height, int button, Runnable action) {
        boolean contains(float mouseX, float mouseY, int pressedButton) {
            return button == pressedButton && inside(mouseX, mouseY, x, y, width, height);
        }
    }

    private record Slider(float x, float width, double min, double max, DoubleConsumer change) {
        void update(float mouseX) {
            change.accept(min + Math.clamp((mouseX - x) / width, 0, 1) * (max - min));
        }
    }

    public PvpClickGuiScreen(Screen parent) {
        super(Text.literal("ASID PvP GUI"));
        this.parent = parent;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        if (hudEditEnabled) {
            AsiaHud.renderEditorChatPreview(context, chinese());
            ArmorStatusHud.renderEditor(context);
            AttackIndicatorRenderer.renderEditor(context);
            ReachDisplay.renderEditor(context);
            PlayerListPosition.renderPreview(context);
        }
    }

    public boolean isModuleExpanded(String id) {
        if (guide || hudEditEnabled) return false;
        String query = search.value.toLowerCase(Locale.ROOT).trim();
        return cardMotion.entrySet().stream().anyMatch(entry -> entry.getValue().open && entry.getKey().id().equals(id)
            && (!query.isEmpty() || category == entry.getKey().category()) && matchesSearch(entry.getKey(), query));
    }


    public boolean shouldRenderGlass() {
        return !hudEditEnabled;
    }

    public void beginRenderFrame() {
        long now = System.nanoTime();
        if (glassOpenedAt == 0) {
            glassOpenedAt = now;
            loadWindow();
        }
        frameDelta = lastFrameAt == 0 ? 1 / 60F : Math.min(.05F, (now - lastFrameAt) / 1_000_000_000F);
        lastFrameAt = now;
        float base = uiScale();
        float zoom;
        float shift;
        if (closingAt == 0) {
            float opening = Math.clamp((now - glassOpenedAt) / 420_000_000F, 0F, 1F);
            float inverse = opening - 1;
            zoom = .9F + .1F * (1 + inverse * inverse * (2.70158F * inverse + 1.70158F));
            frameOpacity = easeOut(Math.min(1, opening * 1.8F));
            frameBackdrop = easeOut(Math.clamp((now - glassOpenedAt) / 350_000_000F, 0F, 1F));
            shift = 14 * (1 - easeOut(opening));
        } else {
            float closing = Math.clamp((now - closingAt) / 200_000_000F, 0F, 1F);
            float travel = closing * closing * closing;
            zoom = 1 - .07F * travel;
            frameOpacity = 1 - closing * closing;
            float progress = closing <= .5F ? 4 * travel : 1 - (float) Math.pow(2 * (1 - closing), 3) / 2;
            frameBackdrop = 1 - progress;
            shift = 10 * travel;
        }
        frameScale = base * zoom;
        float w = windowWidth * base;
        float h = windowHeight * base;
        float left = Math.clamp((width - w) / 2 + windowOffsetX, 8F, Math.max(8F, width - w - 8F));
        float top = Math.clamp((height - h) / 2 + windowOffsetY, 8F, Math.max(8F, height - h - 8F));
        frameLeft = left + w * (1 - zoom) / 2;
        frameTop = top + h * (1 - zoom) / 2 + shift * base;
        shadowLift = animate(shadowLift, movingWindow ? 1.8F : 1.2F, 12);
        PvpGlassRenderer.selectTheme(theme);
        useCategoryColors = AsiaClient.get().modules().get("clickgui").setting("Category-Colors", true);
        hudPalette = HudPalette.from(AsiaClient.get().modules().get("hud"), System.currentTimeMillis());
        sidebarAccent = paletteAccent(0);
    }

    private Color paletteAccent(int offset) {
        Color color = hudPalette.color(offset);
        return theme == 1 || hudPalette.isStatic() ? themeAccent(color) : color;
    }

    private Color accentFor(ModuleCategory category, int offset) {
        if (!hudPalette.isStatic()) return paletteAccent(offset);
        return useCategoryColors && category != null ? themeAccent(new Color(category.color())) : sidebarAccent;
    }

    private Color themeAccent(Color color) {
        float luminance = (.299F * color.getRed() + .587F * color.getGreen() + .114F * color.getBlue()) / 255;
        return theme == 1 ? mix(color, Color.BLACK, Math.clamp((luminance - .45F) * 1.4F, 0, .6F))
            : mix(color, Color.WHITE, Math.clamp(.50F - luminance, 0, .4F));
    }

    public void renderGlassBackdrop() {
        PvpGlassRenderer.backdrop(frameBackdrop);
        PvpGlassRenderer.panel(frameLeft, frameTop, windowWidth * frameScale, windowHeight * frameScale,
            WINDOW_RADIUS * frameScale, frameScale, frameOpacity, shadowLift);
    }

    public void renderNanoVg(NVG nvg, int screenMouseX, int screenMouseY, boolean glassRendered) {
        this.glassRendered = glassRendered;
        if (hudEditEnabled) {
            renderHudEditor(nvg, screenMouseX, screenMouseY);
            return;
        }
        mouseX = (screenMouseX - frameLeft) / frameScale;
        mouseY = (screenMouseY - frameTop) / frameScale;
        PvpSidebarFont.setPixelScale(client.getWindow().getFramebufferHeight() * frameScale / Math.max(1, height));
        targets.clear();
        tooltip = null;
        if (!glassRendered) {
            fill(nvg, 0, 0, width, height, alpha(new Color(5, 7, 10), .42F * frameBackdrop), 0);
        }
        nvg.push();
        try {
            NanoVG.nvgTranslate(nvg.getVg(), frameLeft, frameTop);
            NanoVG.nvgScale(nvg.getVg(), frameScale, frameScale);
            NanoVG.nvgGlobalAlpha(nvg.getVg(), frameOpacity);
            if (!glassRendered) nvg.gradientRect(0, 0, windowWidth, windowHeight, PANEL, BASE, Gradient.TOP_BOTTOM, WINDOW_RADIUS);
            List<ClientModule> modules = filteredModules();
            renderSidebar(nvg);
            renderHeader(nvg, modules);
            if (guide || category == null && search.value.isBlank()) renderPage(nvg);
            else renderCards(nvg, modules);
            renderGrip(nvg);
            renderTooltip(nvg);
            NanoVG.nvgGlobalAlpha(nvg.getVg(), frameBackdrop * .9F);
            if (!guide) {
                String hint = category == null && search.value.isBlank()
                    ? tr("单击加载配置 · 直接输入可搜索模块", "Click to load  ·  Type to search")
                    : tr("左键切换模块 · 右键展开设置 · 中键绑定快捷键 · 直接输入可搜索",
                        "Left click: toggle   Right click: settings   Middle click: bind   Type to search");
                right(hint, (width - frameLeft) / frameScale - 10, (height - frameTop) / frameScale - 21, 10, ink(FAINT), 8);
            }
        } finally {
            nvg.pop();
        }
    }

    private static float easeOut(float progress) {
        float remaining = 1 - progress;
        return 1 - remaining * remaining * remaining;
    }

    private float animate(float value, float target, float speed) {
        float next = target + (value - target) * (float) Math.exp(-speed * frameDelta);
        return Math.abs(next - target) < .001F ? target : next;
    }


    private void renderSidebar(NVG nvg) {
        boolean searching = !search.value.isBlank();
        PvpSidebarNav.draw(nvg, windowHeight, WINDOW_RADIUS, glassRendered);
        bold("Asid", 37, 10, 15, TEXT, 11);
        label(tr("PvP 客户端", "PvP Client"), 37, 25, 11, FAINT, 8);
        boolean languageHover = hovered(103, 14, 26, 18);
        button(nvg, tr("中", "EN"), 103, 14, 26, 18, null, () -> {
            commitField();
            ClientGui.setLanguage(!chinese());
        });
        if (languageHover) tooltip = tr("切换为英文", "Switch to Chinese");

        int selected = CATEGORIES.length;
        for (int index = 0; index < CATEGORIES.length; index++) {
            if (category == CATEGORIES[index]) selected = index;
        }
        pillOpacity = animate(pillOpacity, searching || guide ? 0 : 1, 14);
        PvpSidebarNav.selection(nvg, pill.update(selected, frameDelta), pillOpacity, accentFor(category, selected * 2));
        for (int index = 0; index < CATEGORIES.length; index++) {
            categoryItem(nvg, CATEGORIES[index], index, searching);
        }
        categoryItem(nvg, null, CATEGORIES.length, searching);

        float gy = windowHeight - 72;
        float left = PvpSidebarNav.ITEM_LEFT;
        float w = PvpSidebarNav.ITEM_WIDTH;
        sidebarMoveHud(nvg, left, gy - 28, w);
        boolean guideHover = hovered(left, gy, w, 22);
        if (guideHover || guide) fill(nvg, left, gy, w, 22, wash(.05F), 8);
        Color guideInk = ink(guideHover || guide ? TEXT : MUTED);
        nvg.hollowRect(20, gy + 6, 10, 10, .9F, guideInk, 5);
        centered("?", 25, gy + 11, guideHover ? TEXT : MUTED, 6.5F);
        label(tr("使用指南", "Guide"), 39, gy, 22, guideHover ? TEXT : MUTED, 9);
        PvpGuiIcons.draw(nvg, "chevron_right", 114, gy + 6, 10, guideInk);
        target(left, gy, w, 22, () -> {
            commitField();
            guide = !guide;
            clearSearch();
            pageOpacity = 0;
        });

        float by = windowHeight - 44;
        label(tr("主题", "Theme"), 14, by - 1, 11, MUTED, 8);
        right(tr("经典界面", "Panels"), 126, by - 1, 11, ink(hovered(84, by - 3, 44, 14) ? TEXT : MUTED), 8);
        target(84, by - 3, 44, 14, () -> {
            ClientSetting style = AsiaClient.get().modules().get("clickgui").settings().stream()
                .filter(setting -> setting.name().equals("Interface")).findFirst().orElseThrow();
            style.setOption("CLASSIC");
            save();
            client.setScreen(ClientGui.create(parent));
        });
        for (int index = 0; index < THEME_SWATCHES.length; index++) {
            float x = 19.5F + index * 19;
            float y = by + 21;
            boolean hovered = hovered(x - 8, y - 8, 16, 16);
            if (hovered) tooltip = themeName(index);
            nvg.circle(x, y, 5.5F, THEME_SWATCHES[index]);
            PvpSidebarNav.cardBorder(nvg, x - 5.5F, y - 5.5F, 11, 11, 5.5F, .7F,
                wash(hovered ? .7F : .38F), wash(hovered ? .5F : .2F), false);
            if (theme == index) PvpSidebarNav.cardBorder(nvg, x - 8, y - 8, 16, 16, 8, 1.1F,
                sidebarAccent, sidebarAccent, false);
            int selectedTheme = index;
            target(x - 8, y - 8, 16, 16, () -> {
                theme = selectedTheme;
                saveWindow();
            });
        }
    }

    private String themeName(int index) {
        return switch (index) {
            case 1 -> tr("浅色磨砂", "Frosted Light");
            case 2 -> tr("午夜", "Midnight");
            case 3 -> tr("实色", "Solid");
            case 4 -> tr("纯黑", "AMOLED");
            default -> tr("液态玻璃", "Glass");
        };
    }

    private void sidebarMoveHud(NVG nvg, float x, float y, float w) {
        boolean hovered = hovered(x, y, w, 22);
        if (hovered) fill(nvg, x, y, w, 22, wash(.05F), 8);
        Color text = hovered ? TEXT : MUTED;
        PvpGuiIcons.draw(nvg, "hud", x + 11, y + 5, 12, ink(text));
        label(moveHudTitle(), x + 31, y, 22, text, 9);
        PvpGuiIcons.draw(nvg, "chevron_right", x + w - 17, y + 6, 10, ink(MUTED));
        target(x, y, w, 22, this::startHudEditing);
    }

    private void categoryItem(NVG nvg, ModuleCategory value, int index, boolean searching) {
        float x = PvpSidebarNav.ITEM_LEFT;
        float y = PvpSidebarNav.itemTop(index);
        float w = PvpSidebarNav.ITEM_WIDTH;
        float h = PvpSidebarNav.ITEM_HEIGHT;
        boolean selected = category == value && !searching && !guide;
        categoryHover[index] = animate(categoryHover[index], hovered(x, y, w, h) ? 1 : 0, 18);
        Color accent = accentFor(value, index * 2);
        PvpSidebarNav.item(nvg, value, index, selected, categoryHover[index], accent, ink(MUTED), ink(TEXT));
        Color name = selected ? TEXT : mix(MUTED, TEXT, categoryHover[index]);
        label(categoryTitle(value), 39, y - .5F, h, name, 9.5F);
        int count = value == null ? profiles.size() : countCategory(value, searching);
        if (searching && value == ModuleCategory.MOVEMENT && showHudMoveCard()) count++;
        if (searching ? value != null && count > 0 : value != ModuleCategory.MOVEMENT || count > 0) {
            right(Integer.toString(count), 121, y - .5F, h, searching ? accent : ink(FAINT), 8);
        }
        target(x, y, w, h, () -> {
            if (category == value && !guide && search.value.isEmpty()) return;
            if (category != null && search.value.isEmpty()) categoryScroll.put(category, scroll);
            commitField();
            guide = false;
            category = value;
            selectedModule = null;
            clearSearch();
            if (value == null) refreshProfiles();
            scroll = value == null ? 0 : categoryScroll.getOrDefault(value, 0F);
            visibleScroll = scroll;
            pageOpacity = 0;
        });
    }

    private String categoryTitle(ModuleCategory value) {
        if (value == null) return tr("配置", "Configs");
        if (chinese()) return PvpGuiText.categoryName(value, true);
        return switch (value) {
            case VISUALS -> "Render";
            case OTHER -> "Misc";
            default -> value.title();
        };
    }

    private int countCategory(ModuleCategory value, boolean searching) {
        String query = search.value.toLowerCase(Locale.ROOT).trim();
        return (int) AsiaClient.get().modules().all().stream()
            .filter(module -> module.category() == value)
            .filter(module -> searching ? matchesSearch(module, query) : module.enabled() && !module.id().equals("music"))
            .count();
    }

    private void clearSearch() {
        search.value = "";
        search.cursor = search.anchor = 0;
    }

    private void renderHeader(NVG nvg, List<ClientModule> modules) {
        boolean searching = !search.value.isBlank();
        int results = modules.size() + (showHudMoveCard() ? 1 : 0);
        int enabled = category == null || guide || searching ? 0 : countCategory(category, false);
        String title = guide ? tr("使用指南", "Guide") : searching ? tr("搜索结果", "Search results") : categoryTitle(category);
        String subtitle = guide ? tr("模块操作与 HUD 布局", "Module controls and HUD editing")
            : searching ? tr(results + " 项结果", results + (results == 1 ? " result" : " results"))
            : category == null ? tr("更改会自动保存", "Current config  ·  Auto-save on")
            : category == ModuleCategory.MOVEMENT && modules.isEmpty() ? tr("调整 HUD 位置", "HUD position editor")
            : tr("共 " + modules.size() + " 个模块，已启用 " + enabled + " 个", enabled + " of " + modules.size() + " enabled");
        float titleX = CARD_X + 2;
        float headerTextWidth = Math.max(PvpSidebarFont.width(title, 13, true), textWidth(subtitle, 8.5F));
        float searchWidth = Math.clamp(windowWidth - PvpSidebarNav.CONTENT_PAD - titleX - headerTextWidth - 14, 120, 210);
        float searchX = windowWidth - PvpSidebarNav.CONTENT_PAD - searchWidth;
        bold(title, titleX, 7, 18, TEXT, 13);
        label(fit(subtitle, searchX - titleX - 12, 8.5F), titleX, 26, 12, FAINT, 8.5F);
        input(nvg, search, searchX, 11, searchWidth, 24, tr("搜索模块…", "Search modules…"), sidebarAccent);
        PvpGuiIcons.draw(nvg, "search", searchX + 7, 17, 12, ink(focusedField == search ? TEXT : FAINT));
        fill(nvg, CARD_X, CONTENT_TOP - 1.5F, windowWidth - CARD_X - PvpSidebarNav.CONTENT_PAD, .5F, wash(.09F), 0);
    }

    private void renderPage(NVG nvg) {
        float contentWidth = windowWidth - CARD_X - PvpSidebarNav.CONTENT_PAD;
        drawingCards = true;
        nvg.pushScissor(PvpSidebarNav.WIDTH, CONTENT_TOP, windowWidth - PvpSidebarNav.WIDTH, contentBottom() - CONTENT_TOP);
        try {
            if (guide) {
                maxScroll = 0;
                PvpSidebarPages.drawGuide(nvg, CARD_X, CARD_TOP, contentWidth, theme == 1);
            } else {
                visibleScroll = animate(visibleScroll, scroll, 18);
                float pageHeight = PvpSidebarPages.drawConfigs(nvg, CARD_X, CARD_TOP - visibleScroll, contentWidth,
                    profiles, this::target, this::refreshProfiles, this::loadProfile, theme == 1, sidebarAccent);
                maxScroll = Math.max(0, pageHeight + CARD_TOP + 6 - contentBottom());
                scroll = Math.clamp(scroll, 0, maxScroll);
            }
        } finally {
            nvg.popScissor();
            drawingCards = false;
        }
    }

    private void refreshProfiles() {
        profiles = PvpSidebarPages.profiles();
    }

    private void loadProfile(Path profile) {
        if (!AsiaClient.get().reloadConfig(profile)) return;
        if (ClientGui.isPvp()) {
            loadWindow();
        } else {
            client.setScreen(ClientGui.create(parent));
        }
    }

    private void renderGrip(NVG nvg) {
        float x = windowWidth - 15;
        float y = windowHeight - 15;
        Color color = wash(hovered(x, y, 15, 15) || resizingWindow ? .62F : .22F);
        nvg.line(x + 11, y + 5, x + 5, y + 11, 1, color);
        nvg.line(x + 11, y + 8.5F, x + 8.5F, y + 11, 1, color);
        target(x, y, 15, 15, () -> resizingWindow = true);
    }


    private void renderCards(NVG nvg, List<ClientModule> modules) {
        boolean showMove = showHudMoveCard();
        float moduleTop = CARD_TOP + (showMove ? CARD_HEIGHT + CARD_GAP : 0);
        float[] nextY = {moduleTop, moduleTop};
        for (int index = 0; index < modules.size(); index++) {
            int column = index % 2;
            ClientModule module = modules.get(index);
            CardMotion motion = motion(module);
            motion.offset = nextY[column] - CARD_TOP;
            motion.expanded = animate(motion.expanded, motion.open ? 1 : 0, 15);
            nextY[column] += CARD_HEIGHT + CARD_GAP + expandedHeight(module, motion) * motion.expanded;
        }
        maxScroll = Math.max(0, Math.max(nextY[0], nextY[1]) - CARD_GAP + 6 - contentBottom());
        scroll = Math.clamp(scroll, 0, maxScroll);
        visibleScroll = animate(Math.clamp(visibleScroll, 0, maxScroll), scroll, 16);
        pageOpacity = animate(pageOpacity, 1, 13);
        float slide = (1 - pageOpacity) * 8;
        nextY[0] = moduleTop - visibleScroll + slide;
        nextY[1] = nextY[0];

        drawingCards = true;
        nvg.pushScissor(PvpSidebarNav.WIDTH, CONTENT_TOP, windowWidth - PvpSidebarNav.WIDTH, contentBottom() - CONTENT_TOP);
        NanoVG.nvgGlobalAlpha(nvg.getVg(), frameOpacity * pageOpacity);
        try {
            if (showMove) renderHudMoveCard(nvg, CARD_TOP - visibleScroll + slide);
            if (modules.isEmpty() && !showMove) {
                centered(search.value.isBlank() ? tr("暂无模块", "No modules") : tr("没有匹配的模块", "No matches"),
                    (PvpSidebarNav.WIDTH + windowWidth) / 2,
                    (CONTENT_TOP + contentBottom()) / 2, FAINT, 10);
            }
            float width = cardWidth();
            for (int index = 0; index < modules.size(); index++) {
                int column = index % 2;
                ClientModule module = modules.get(index);
                CardMotion motion = motion(module);
                float y = nextY[column];
                float height = CARD_HEIGHT + expandedHeight(module, motion) * motion.expanded;
                if (y + height > CONTENT_TOP && y < contentBottom()) {
                    renderCard(nvg, module, motion, CARD_X + column * (width + CARD_GAP), y, width, height);
                } else {
                    motion.enabled = isEnabled(module) ? 1 : 0;
                    motion.knob.snap(motion.enabled);
                    motion.hover = 0;
                }
                nextY[column] += height + CARD_GAP;
            }
        } finally {
            nvg.popScissor();
            NanoVG.nvgGlobalAlpha(nvg.getVg(), frameOpacity);
            drawingCards = false;
        }

        if (maxScroll > .5F) {
            float track = contentBottom() - CONTENT_TOP - 12;
            float thumb = Math.max(18, track * track / (track + maxScroll));
            fill(nvg, windowWidth - 5.5F, CONTENT_TOP + 6 + visibleScroll / maxScroll * (track - thumb), 2, thumb, wash(.314F), 1);
        }
    }

    private boolean showHudMoveCard() {
        if (guide) return false;
        String query = search.value.strip().toLowerCase(Locale.ROOT);
        return query.isEmpty() ? category == ModuleCategory.MOVEMENT
            : "调整 hud 位置 自定义移动 移动 hud 自定义位置 编辑位置 move hud custom movement custom positions".contains(query);
    }

    private String moveHudTitle() {
        return tr("调整 HUD 位置", "Move HUD");
    }

    private String moveHudDescription() {
        return tr("拖动元素即可调整位置", "Drag and save HUD positions");
    }

    private void renderHudMoveCard(NVG nvg, float y) {
        float w = windowWidth - CARD_X - PvpSidebarNav.CONTENT_PAD;
        boolean hot = hovered(CARD_X, y, w, CARD_HEIGHT);
        fill(nvg, CARD_X, y, w, CARD_HEIGHT, wash(hot ? .13F : .08F), 9);
        PvpSidebarNav.cardBorder(nvg, CARD_X, y, w, CARD_HEIGHT, 9, .7F, wash(.20F), wash(.065F), false);
        PvpGuiIcons.draw(nvg, "hud", CARD_X + 11, y + 8, 14, ink(TEXT));
        label(moveHudTitle(), CARD_X + 33, y, CARD_HEIGHT, TEXT, 10.5F);
        right(moveHudDescription(), CARD_X + w - 33, y, CARD_HEIGHT, ink(MUTED), 9);
        PvpGuiIcons.draw(nvg, "chevron_right", CARD_X + w - 22, y + 9, 12, ink(TEXT));
        target(CARD_X, y, w, CARD_HEIGHT, this::startHudEditing);
    }

    private CardMotion motion(ClientModule module) {
        return cardMotion.computeIfAbsent(module, key -> {
            List<ClientModule> categoryModules = AsiaClient.get().modules().byCategory(key.category());
            categoryModules.sort(MODULE_SORT);
            return new CardMotion(isEnabled(key), categoryModules.indexOf(key));
        });
    }

    private static boolean isEnabled(ClientModule module) {
        return module.enabled() && !module.id().equals("music");
    }

    private void renderCard(NVG nvg, ClientModule module, CardMotion motion, float x, float y, float width, float height) {
        Color accent = accentFor(module.category(), motion.accentIndex);
        boolean hovered = hovered(x, y, width, CARD_HEIGHT);
        float target = isEnabled(module) ? 1 : 0;
        motion.enabled = animate(motion.enabled, target, 14);
        motion.hover = animate(motion.hover, hovered ? 1 : 0, 18);
        fill(nvg, x, y, width, height, wash(.055F + .035F * motion.hover), 9);
        PvpSidebarNav.cardBorder(nvg, x, y, width, height, 9, .6F, wash(.13F + .08F * motion.hover), wash(.045F), false);
        if (motion.enabled > .001F) {
            Color trail = hudPalette.isStatic() ? accent : paletteAccent(motion.accentIndex + 3);
            float fill = motion.enabled * (theme == 1 ? .56F : 1);
            nvg.gradientRect(x, y, width, height, alpha(accent, .26F * fill),
                alpha(trail, .09F * fill), Gradient.LEFT_RIGHT, 9);
            PvpSidebarNav.cardBorder(nvg, x, y, width, height, 9, .8F,
                alpha(accent, .60F * motion.enabled), alpha(trail, .22F * motion.enabled), false);
        }
        if (hovered) {
            PvpSidebarNav.cardSpotlight(nvg, x, y, width, height, 9, mouseX, mouseY, 70, wash(.09F));
        }

        boolean music = module.id().equals("music");
        float end = x + width;
        float controlX = end - (music ? 58 : 48);
        boolean binding = bindingModule == module;
        String shortcut = module.keybind() == -1 ? "" : keyName(module.keybind());
        float textRight = controlX - 7;
        if (binding) {
            String prompt = tr("Esc 清除绑定", "Esc to clear");
            right(prompt, textRight, y, CARD_HEIGHT, accent, 7.5F);
            textRight -= textWidth(prompt, 7.5F) + 6;
        } else if (!shortcut.isEmpty()) {
            float keyWidth = textWidth(shortcut, 7.5F) + 9;
            float keyX = textRight - keyWidth;
            fill(nvg, keyX, y + 8.5F, keyWidth, 13, wash(.09F), 4);
            nvg.hollowRect(keyX + .3F, y + 8.8F, keyWidth - .6F, 12.4F, .6F, wash(.16F), 3.7F);
            centered(shortcut, keyX + keyWidth / 2, y + 15, MUTED, 7.5F);
            textRight = keyX - 6;
        }
        Color nameInk = mix(mix(MUTED, TEXT, motion.hover), TEXT, motion.enabled);
        float titleSize = chinese() ? 10.5F : 10;
        String title = fit(PvpGuiText.moduleName(module, chinese()), textRight - x - 12, titleSize);
        label(title, x + 12, y - .25F, CARD_HEIGHT, nameInk, titleSize);
        if (hovered && mouseX < controlX - 7) tooltip = PvpGuiText.moduleDescription(module, chinese());
        if (!search.value.isBlank()) {
            float tagX = x + 19 + textWidth(title, titleSize);
            String tag = categoryTitle(module.category());
            float tagRight = tagX + textWidth(tag, 7.5F);
            if (tagRight < textRight) right(tag, tagRight, y, CARD_HEIGHT, accent, 7.5F);
        }
        long vg = nvg.getVg();
        Runnable activate = () -> {
            commitField();
            module.toggle();
            if (!music) save();
        };
        target(x, y, width, CARD_HEIGHT, activate);
        if (music) {
            button(nvg, tr("打开", "Open"), controlX, y + 5, 50, 20, accent, activate);
        } else {
            drawSwitch(nvg, controlX, y + 9, motion.enabled, motion.knob.update(target, frameDelta), accent);
            float glyphX = end - 12;
            if (hovered(end - 22, y, 22, CARD_HEIGHT)) fill(nvg, end - 20, y + 6, 16, 18, wash(.09F), 6);
            nvg.push();
            NanoVG.nvgTranslate(vg, glyphX, y + 15);
            NanoVG.nvgRotate(vg, (float) (Math.PI / 2 * motion.expanded));
            Color chevron = ink(mix(FAINT, TEXT, Math.max(motion.hover, motion.expanded * .6F)));
            PvpGuiIcons.draw(nvg, "chevron_right", -5, -5, 10, chevron);
            nvg.pop();
            target(end - 22, y, 22, CARD_HEIGHT, () -> toggleCard(module));
        }
        if (!binding && !shortcut.isEmpty()) {
            float keyWidth = textWidth(shortcut, 7.5F) + 9;
            target(controlX - 7 - keyWidth, y + 8.5F, keyWidth, 13, () -> bind(module));
        }
        target(x, y, width, CARD_HEIGHT, GLFW.GLFW_MOUSE_BUTTON_RIGHT, () -> toggleCard(module));
        target(x, y, width, CARD_HEIGHT, GLFW.GLFW_MOUSE_BUTTON_MIDDLE, () -> {
            openModule(module);
            bind(module);
        });

        if (motion.expanded > .002F) {
            fill(nvg, x + 10, y + CARD_HEIGHT - .5F, width - 20, .5F, wash(.11F * motion.expanded), 0);
            nvg.push();
            cardClipBottom = y + height;
            try {
                NanoVG.nvgIntersectScissor(vg, x + 2, y + CARD_HEIGHT, width - 4, height - CARD_HEIGHT);
                renderSettings(nvg, module, motion, x + 9, y + CARD_HEIGHT, width - 18, sidebarAccent);
            } finally {
                cardClipBottom = Float.MAX_VALUE;
                nvg.pop();
            }
        }
    }

    private void bind(ClientModule module) {
        commitField();
        selectedModule = module;
        bindingModule = module;
    }

    private void renderTooltip(NVG nvg) {
        if (tooltip == null || tooltip.isBlank()) return;
        float minX = mouseX < PvpSidebarNav.WIDTH ? PvpSidebarNav.ITEM_LEFT : CARD_X;
        float maxWidth = windowWidth - PvpSidebarNav.CONTENT_PAD - minX;
        String text = fit(tooltip, Math.min(345, maxWidth - 12), 9);
        float w = Math.min(maxWidth, textWidth(text, 9) + 12);
        float x = Math.clamp(mouseX + 8, minX, windowWidth - PvpSidebarNav.CONTENT_PAD - w);
        float y = mouseY + 25 <= contentBottom() ? mouseY + 8 : mouseY - 21;
        fill(nvg, x, y, w, 17, theme == 1 ? new Color(244, 246, 250, 242) : new Color(19, 19, 25, 232), 4);
        label(text, x + 6, y, 17, TEXT, 9);
    }

    private List<ClientModule> filteredModules() {
        String query = search.value.toLowerCase(Locale.ROOT).trim();
        return AsiaClient.get().modules().all().stream()
            .filter(module -> !query.isEmpty() || category == null || module.category() == category)
            .filter(module -> matchesSearch(module, query))
            .sorted(MODULE_SORT).toList();
    }

    private static boolean matchesSearch(ClientModule module, String query) {
        return query.isEmpty() || (module.name() + " " + module.description() + " "
            + PvpGuiText.moduleName(module, true) + " " + PvpGuiText.moduleDescription(module, true))
            .toLowerCase(Locale.ROOT).contains(query);
    }



    private void toggleCard(ClientModule module) {
        CardMotion motion = motion(module);
        if (motion.open) closeSettings(module);
        else openModule(module);
    }

    private void openModule(ClientModule module) {
        commitField();
        selectedModule = module;
        motion(module).open = true;
    }

    private float expandedHeight(ClientModule module, CardMotion motion) {
        if (!motion.open && motion.expanded <= .002F) return 0;
        float height = 7;
        if (motion.selectedColor != null) return height + BACK_ROW_HEIGHT + COLOR_EDITOR_HEIGHT;
        height += motion.groupPath.isEmpty() ? rootControlsHeight(module) : BACK_ROW_HEIGHT;
        for (ClientSetting setting : currentSettings(module, motion)) height += settingHeight(setting, motion);
        return height;
    }

    private void renderSettings(NVG nvg, ClientModule module, CardMotion motion, float x, float y, float width, Color accent) {
        if (!motion.groupPath.isEmpty() || motion.selectedColor != null) {
            ClientSetting active = motion.selectedColor != null ? motion.selectedColor : motion.groupPath.getLast();
            button(nvg, tr("‹ 返回", "‹ Back"), x, y + 3, 48, 19, null, () -> backSettings(module));
            label(fit(settingName(module, active), width - 58, 9.5F),
                x + 55, y, BACK_ROW_HEIGHT, TEXT, 9.5F);
            y += BACK_ROW_HEIGHT;
        }
        if (motion.selectedColor != null) {
            renderColor(nvg, motion.selectedColor, x, y, width, accent);
            return;
        }
        if (motion.groupPath.isEmpty()) {
            renderModuleControls(nvg, module, x, y, width, accent);
            y += rootControlsHeight(module);
        }
        for (ClientSetting setting : currentSettings(module, motion)) {
            float height = settingHeight(setting, motion);
            if (y + height > CONTENT_TOP && y < Math.min(contentBottom(), cardClipBottom)) {
                renderSetting(nvg, module, motion, setting, x, y, width, accent);
            }
            y += height;
        }
    }

    private static float rootControlsHeight(ClientModule module) {
        return switch (module.id()) {
            case "waypoint", "hud", ItemCounterHud.MODULE_ID, DropItemScale.MODULE_ID, ArtifactDropScale.MODULE_ID,
                BetterChat.MODULE_ID, CrosshairSettings.MODULE_ID, AttackIndicatorSettings.MODULE_ID -> 50;
            default -> 25;
        };
    }

    private void renderModuleControls(NVG nvg, ClientModule module, float x, float y, float width, Color accent) {
        String bindingLabel = module.id().equals("zoom") ? tr("缩放键", "Zoom Key") : tr("按键绑定", "Keybind");
        label(bindingLabel, x + 2, y, 25, MUTED, 9.5F);
        String binding = bindingModule == module ? tr("Esc 清除绑定", "Esc to clear") : keyName(module.keybind());
        float bindingWidth = Math.clamp(textWidth(binding, 9) + 16, 48, width * .55F);
        button(nvg, fit(binding, bindingWidth - 12, 9), x + width - bindingWidth, y + 3, bindingWidth, 19,
            bindingModule == module ? accent : null, () -> bind(module));
        if (module.id().equals(CrosshairSettings.MODULE_ID)) {
            button(nvg, tr("调整准心", "Edit crosshair"), x, y + 28, width, 19, null,
                () -> client.setScreen(new CrosshairScreen(this)));
        } else if (module.id().equals(AttackIndicatorSettings.MODULE_ID)) {
            button(nvg, tr("调整指示器", "Edit indicator"), x, y + 28, width, 19, null,
                () -> client.setScreen(new AttackIndicatorScreen(this)));
        } else if (module.id().equals("waypoint")) {
            button(nvg, tr("管理路标", "Manage waypoints"), x, y + 28, width, 19, null,
                () -> client.setScreen(new WaypointScreen(this)));
        } else if (module.id().equals(ArtifactDropScale.MODULE_ID)) {
            button(nvg, tr("选择神器", "Choose artifacts"), x, y + 28, width, 19, null,
                () -> client.setScreen(ArtifactDropScale.picker(this)));
        } else if (module.id().equals(ItemCounterHud.MODULE_ID) || module.id().equals(DropItemScale.MODULE_ID)) {
            button(nvg, tr("选择物品", "Choose items"), x, y + 28, width, 19, null,
                () -> client.setScreen(module.id().equals(DropItemScale.MODULE_ID)
                    ? DropItemScale.picker(this) : ItemCounterHud.picker(this)));
        } else if (module.id().equals("hud")) {
            button(nvg, moveHudTitle(), x, y + 28, width, 19, null, this::startHudEditing);
        } else if (module.id().equals(BetterChat.MODULE_ID)) {
            float buttonWidth = (width - 6) / 2;
            button(nvg, tr("移动聊天栏", "Move chat"), x, y + 28, buttonWidth, 19, null, this::startHudEditing);
            button(nvg, tr("重置聊天设置", "Reset chat settings"), x + buttonWidth + 6, y + 28, buttonWidth, 19, null,
                BetterChat::reset);
        }
    }

    private List<ClientSetting> currentSettings(ClientModule module, CardMotion motion) {
        if (ReachDisplay.MODULE_ID.equals(module.id())) {
            return motion.groupPath.isEmpty() ? ReachDisplay.menuSettings() : ReachDisplay.visibleGroupSettings(motion.groupPath.getLast());
        }
        boolean hitbox = module.id().equals("hitbox");
        if (motion.groupPath.isEmpty()) return hitbox ? hitboxSettings.root() : module.settings();
        ClientSetting group = motion.groupPath.getLast();
        return hitbox ? hitboxSettings.children(group) : group.children();
    }

    private String settingName(ClientModule module, ClientSetting setting) {
        return module.id().equals("hitbox") ? hitboxSettings.name(setting, chinese())
            : PvpGuiText.settingName(module, setting, chinese());
    }

    private static float settingHeight(ClientSetting setting, CardMotion motion) {
        if (setting == motion.openOptions) return 24 + setting.options().size() * OPTION_HEIGHT;
        return setting.type() == ClientSetting.Type.NUMBER ? 34 : 24;
    }

    private void renderSetting(NVG nvg, ClientModule module, CardMotion motion, ClientSetting setting,
                               float x, float y, float width, Color accent) {
        fill(nvg, x, y, width, .5F, wash(.065F), 0);
        String name = settingName(module, setting);
        float end = x + width;
        float controlWidth = 24;
        if (hovered(x, y, width, Math.min(settingHeight(setting, motion), 24))) {
            tooltip = PvpGuiText.settingDescription(setting, chinese());
        }
        switch (setting.type()) {
            case BOOLEAN -> {
                boolean inverted = module.id().equals("hitbox") && HitboxGuiSettings.isInheritanceSwitch(setting);
                float enabled = setting.enabled() != inverted ? 1 : 0;
                drawSwitch(nvg, x + width - 24, y + 6, enabled, enabled, accent);
                target(x, y, width, 24, () -> { selectedModule = module; setting.toggle(); save(); });
            }
            case ACTION -> {
                button(nvg, fit(name, width - 12, 9.5F), x, y + 2, width, 20, null, () -> {
                    setting.runAction();
                    save();
                });
                return;
            }
            case GROUP -> {
                controlWidth = 16;
                PvpGuiIcons.draw(nvg, "chevron_right", x + width - 16, y + 6, 12, ink(MUTED));
                target(x, y, width, 24, () -> {
                    commitField();
                    selectedModule = module;
                    motion.groupPath.add(setting);
                    motion.openOptions = null;
                    scroll = Math.min(scroll, motion.offset);
                });
            }
            case NUMBER -> {
                String value = fit(numberValue(module, setting), width * .46F, 8.5F);
                controlWidth = textWidth(value, 8.5F);
                right(value, end, y, 23, ink(FAINT), 8.5F);
                slider(nvg, x + 4, y + 24, width - 8, setting.number(), setting.min(), setting.max(), accent, setting::setNumber);
            }
            case ENUM -> {
                String value = PvpGuiText.optionName(setting, setting.option(), chinese());
                float suffixWidth = textWidth(" ›", 9);
                float available = Math.max(width * .48F, width - textWidth(name, 9.5F) - 10);
                controlWidth = Math.clamp(textWidth(value, 9) + suffixWidth + 14, 44, available);
                button(nvg, fit(value, controlWidth - suffixWidth - 12, 9) + " ›", end - controlWidth, y + 2, controlWidth, 20,
                    motion.openOptions == setting ? accent : null, () -> {
                        commitField();
                        selectedModule = module;
                        motion.openOptions = motion.openOptions == setting ? null : setting;
                    });
                if (motion.openOptions == setting) {
                    float menuWidth = controlWidth;
                    for (String option : setting.options()) {
                        menuWidth = Math.max(menuWidth, textWidth(PvpGuiText.optionName(setting, option, chinese()), 9) + 14);
                    }
                    menuWidth = Math.min(width, menuWidth);
                    renderOptions(nvg, module, motion, setting, end - menuWidth, y + 24, menuWidth, accent);
                }
            }
            case STRING -> {
                EditField field = editingSetting == setting ? settingField
                    : new EditField(setting.stringValue(), setting::setStringValue);
                controlWidth = Math.clamp(width - textWidth(name, 9.5F) - 10, width * .38F, width * .60F);
                input(nvg, field, end - controlWidth, y + 2, controlWidth, 20, "", accent);
                target(end - controlWidth, y + 2, controlWidth, 20, () -> {
                    commitField();
                    selectedModule = module;
                    editingSetting = setting;
                    settingField = field;
                    focusedField = field;
                });
            }
            case COLOR -> {
                controlWidth = Math.min(70, width * .35F);
                float swatchX = end - controlWidth;
                colorPreview(nvg, swatchX, y + 4, controlWidth, 16, 4, setting.color());
                nvg.hollowRect(swatchX + .5F, y + 4.5F, controlWidth - 1, 15, 1, BORDER, 3.5F);
                target(swatchX, y + 2, controlWidth, 20, () -> {
                    commitField();
                    selectedModule = module;
                    motion.selectedColor = setting;
                    motion.openOptions = null;
                    scroll = Math.min(scroll, motion.offset);
                });
            }
        }
        label(fit(name, width - controlWidth - 10, 9.5F), x + 2, y, 23, MUTED, 9.5F);
    }

    private void renderOptions(NVG nvg, ClientModule module, CardMotion motion, ClientSetting setting,
                               float x, float y, float width, Color accent) {
        for (String option : setting.options()) {
            button(nvg, fit(PvpGuiText.optionName(setting, option, chinese()), width - 12, 9),
                x, y, width, 20, option.equals(setting.option()) ? accent : null, () -> {
                setting.setOption(option);
                motion.openOptions = null;
                save();
                if (module.id().equals("clickgui") && setting.name().equals("Interface")) {
                    client.setScreen(ClientGui.create(parent));
                }
            });
            y += OPTION_HEIGHT;
        }
    }

    private void renderColor(NVG nvg, ClientSetting setting, float x, float y, float width, Color accent) {
        colorPreview(nvg, x, y + 4, width, 30, 5, setting.color());
        String hex = String.format(Locale.ROOT, "#%08X", setting.color());
        label(hex, x, y + 35, 18, MUTED, 9.5F);
        String[] channels = {tr("红色", "Red"), tr("绿色", "Green"), tr("蓝色", "Blue"), tr("不透明度", "Opacity")};
        int[] shifts = {16, 8, 0, 24};
        for (int index = 0; index < shifts.length; index++) {
            int shift = shifts[index];
            int value = setting.color() >>> shift & 255;
            float rowY = y + 52 + index * 37;
            label(channels[index], x, rowY, 18, TEXT, 9.5F);
            right(Integer.toString(value), x + width, rowY, 18, ink(MUTED), 9.5F);
            slider(nvg, x + 4, rowY + 23, width - 8, value, 0, 255, accent, next -> {
                int mask = 255 << shift;
                setting.setColor(setting.color() & ~mask | Math.clamp((int) Math.round(next), 0, 255) << shift);
            });
        }
    }

    private void slider(NVG nvg, float x, float y, float width, double value, double min, double max,
                        Color accent, DoubleConsumer change) {
        float fraction = max == min ? 0 : (float) Math.clamp((value - min) / (max - min), 0, 1);
        fill(nvg, x, y, width, 3, wash(.17F), 1.5F);
        if (fraction > 0) fill(nvg, x, y, width * fraction, 3, accent, 1.5F);
        nvg.circle(x + fraction * width, y + 1.5F, 4, accent);
        target(x - 3, y - 8, width + 6, 20, () -> {
            commitField();
            dragScale = frameScale;
            draggedSlider = new Slider(x, width, min, max, change);
            draggedSlider.update(mouseX);
        });
    }

    private void input(NVG nvg, EditField field, float x, float y, float width, float height, String placeholder, Color accent) {
        boolean searching = field == search;
        boolean focused = focusedField == field;
        Color well = theme == 1 ? new Color(0, 0, 0, 24) : GLASS_FIELD;
        if (searching) {
            searchFocus = animate(searchFocus, focused || !field.value.isEmpty() ? 1 : 0, 16);
            if (searchFocus > .01F && theme != 1) {
                PvpSidebarNav.glow(nvg, x, y, width, height, height / 2, 6, alpha(accent, .28F * searchFocus));
            }
            PvpSidebarNav.searchPill(nvg, x, y, width, height, well, mix(wash(.13F), alpha(accent, .73F), searchFocus));
            nvg.push();
            try {
                NanoVG.nvgIntersectScissor(nvg.getVg(), x + 22, y + 3, width - 27, height - 6);
                inputText(nvg, field, x + 23, y, width - 36, height, placeholder, accent);
            } finally {
                nvg.pop();
            }
            target(x, y, width, height, () -> { commitField(); focusedField = field; });
        } else {
            fill(nvg, x, y, width, height, well, 5);
            PvpSidebarNav.cardBorder(nvg, x, y, width, height, 5, .75F, wash(.063F), wash(.19F), false);
            if (focused) {
                PvpSidebarNav.cardBorder(nvg, x, y, width, height, 5, .9F,
                    alpha(accent, .9F), alpha(accent, .55F), false);
            }
            inputText(nvg, field, x + 7, y, width - 14, height, placeholder, accent);
        }
    }

    private void inputText(NVG nvg, EditField field, float startX, float y, float available, float height, String placeholder, Color accent) {
        float fontSize = 9.5F;
        int start = 0;
        int end = field.value.length();
        if (focusedField == field) {
            while (start < field.cursor && textWidth(field.value.substring(start, field.cursor), fontSize) > available - 3) {
                start = field.value.offsetByCodePoints(start, 1);
            }
        }
        while (end > start && textWidth(field.value.substring(start, end), fontSize) > available) {
            end = field.value.offsetByCodePoints(end, -1);
        }
        String display = field.value.substring(start, end);
        if (focusedField == field && field.cursor != field.anchor) {
            int selectionStart = Math.clamp(Math.min(field.cursor, field.anchor), start, end);
            int selectionEnd = Math.clamp(Math.max(field.cursor, field.anchor), start, end);
            float selectionX = startX + textWidth(field.value.substring(start, selectionStart), fontSize);
            fill(nvg, selectionX, y + 6, textWidth(field.value.substring(selectionStart, selectionEnd), fontSize), height - 12,
                alpha(accent, .28F), 2);
        }
        label(display.isEmpty() ? fit(placeholder, available, fontSize) : display,
            startX, y - .5F, height, display.isEmpty() ? FAINT : TEXT, fontSize);
        if (focusedField == field && System.currentTimeMillis() / 500 % 2 == 0) {
            String before = field.value.substring(start, Math.clamp(field.cursor, start, end));
            float caret = startX + textWidth(before, fontSize);
            nvg.line(caret, y + 7, caret, y + height - 7, 1, ink(TEXT));
        }
    }

    private void button(NVG nvg, String title, float x, float y, float width, float height, Color selectedAccent, Runnable action) {
        boolean hovered = hovered(x, y, width, height);
        Color fill = selectedAccent == null ? wash(hovered ? .11F : .065F) : alpha(selectedAccent, hovered ? .28F : .20F);
        Color border = selectedAccent == null ? wash(.12F) : alpha(selectedAccent, .65F);
        fill(nvg, x, y, width, height, fill, 5);
        nvg.hollowRect(x + .3F, y + .3F, width - .6F, height - .6F, .6F, border, 4.7F);
        centered(title, x + width / 2, y + height / 2, TEXT, 9);
        target(x, y, width, height, action);
    }

    private void drawSwitch(NVG nvg, float x, float y, float enabled, float knob, Color accent) {
        float knobX = x + 6 + 10 * Math.clamp(knob, -.08F, 1.08F);
        if (enabled > .001F) {
            PvpSidebarNav.glow(nvg, x, y, 22, 12, 6, 6, alpha(accent, .40F * enabled));
        }
        fill(nvg, x, y, 22, 12, mix(wash(.25F), accent, enabled), 6);
        PvpSidebarNav.switchShadow(nvg, knobX, y + 6.3F);
        nvg.circle(knobX, y + 6, 4.3F, Color.WHITE);
    }

    private void target(float x, float y, float width, float height, Runnable action) {
        target(x, y, width, height, GLFW.GLFW_MOUSE_BUTTON_LEFT, action);
    }

    private void target(float x, float y, float width, float height, int button, Runnable action) {
        float top = drawingCards ? Math.max(y, CONTENT_TOP) : y;
        float bottom = drawingCards ? Math.min(y + height, Math.min(contentBottom(), cardClipBottom)) : y + height;
        if (bottom > top) targets.add(new HitTarget(x, top, width, bottom - top, button, action));
    }

    private void startHudEditing() {
        commitField();
        bindingModule = null;
        draggedSlider = null;
        hudEditEnabled = true;
        draggedHudId = null;
        targets.clear();
        AsiaHud.setEditorMode(true);
    }

    private void finishHudEditing() {
        if (!hudEditEnabled) return;
        AsiaHud.finishEditorResize();
        hudEditEnabled = false;
        draggedHudId = null;
        AsiaHud.setEditorMode(false);
        AsiaHud.saveEditorPosition();
    }

    private void renderHudEditor(NVG nvg, int screenMouseX, int screenMouseY) {
        targets.clear();
        PvpSidebarFont.setPixelScale(client.getWindow().getFramebufferHeight() / (float) Math.max(1, height));
        AsiaHud.renderEditor(nvg, ACCENT);
        if (draggedHudId != null) {
            float[] position = AsiaHud.editorPosition(draggedHudId);
            float[] size = AsiaHud.editorSize(draggedHudId);
            AsiaHud.renderEditorRulers(nvg, position[0], position[1], size[0], size[1], width, height, ACCENT);
        }
        float x = width - 105;
        boolean hovered = inside(screenMouseX, screenMouseY, x, 8, 97, 24);
        box(nvg, x, 8, 97, 24, hovered ? SELECTED : PANEL, ACCENT, 5);
        centered(tr("完成 / 保存位置", "Done / Save"), x + 48.5F, 20, ACTIVE_TEXT, 10);
        if (AsiaHud.hasItemCounterEditorElements()) {
            String hint = fit(tr("将鼠标放在物品上，滚动调整大小", "Scroll over an item to resize"), x - 16, 9);
            right(hint, x - 8, 8, 24, MUTED, 9);
        }
    }

    private void backSettings(ClientModule module) {
        CardMotion motion = motion(module);
        draggedSlider = null;
        commitField();
        motion.openOptions = null;
        if (motion.selectedColor != null) motion.selectedColor = null;
        else if (!motion.groupPath.isEmpty()) motion.groupPath.removeLast();
        else { closeSettings(module); return; }
        scroll = Math.min(scroll, motion.offset);
    }

    private void closeSettings(ClientModule module) {
        draggedSlider = null;
        commitField();
        motion(module).open = false;
        if (selectedModule == module) selectedModule = null;
        if (bindingModule == module) bindingModule = null;
        save();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (hudEditEnabled) {
            if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                float screenX = (float) click.x();
                float screenY = (float) click.y();
                if (inside(screenX, screenY, width - 105, 8, 97, 24)) {
                    finishHudEditing();
                    return true;
                }
                if (AsiaHud.beginEditorResize(screenX, screenY)) return true;
                draggedHudId = AsiaHud.editorHit(screenX, screenY);
                if (draggedHudId != null) {
                    float[] offset = AsiaHud.editorOffset(draggedHudId, screenX, screenY);
                    hudDragOffsetX = offset[0];
                    hudDragOffsetY = offset[1];
                }
            }
            return true;
        }

        if (!interactive()) return true;
        float x = (float) (click.x() - frameLeft) / frameScale;
        float y = (float) (click.y() - frameTop) / frameScale;
        mouseX = x;
        mouseY = y;
        if (bindingModule != null) {
            AsiaClient.get().setModuleKeybind(bindingModule, ClientModule.mouseKeybind(click.button()));
            bindingModule = null;
            return true;
        }
        for (int index = targets.size() - 1; index >= 0; index--) {
            HitTarget target = targets.get(index);
            if (target.contains(x, y, click.button())) {
                target.action().run();
                return true;
            }
        }
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            commitField();
            movingWindow = inside(x, y, 0, 0, windowWidth, PvpSidebarNav.HEADER_HEIGHT);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (hudEditEnabled) {
            if (draggedHudId == null && !AsiaHud.isEditorResizing()) {
                AsiaHud.resizeEditorItem((float) mouseX, (float) mouseY, verticalAmount);
            }
            return true;
        }
        if (draggedSlider != null || !interactive()) return true;
        float x = (float) (mouseX - frameLeft) / frameScale;
        float y = (float) (mouseY - frameTop) / frameScale;
        if (inCardViewport(x, y)) scroll = Math.clamp(scroll - (float) (verticalAmount * 46), 0, maxScroll);
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (hudEditEnabled) {
            if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT
                && AsiaHud.resizeEditorElement((float) click.x(), (float) click.y(), width, height)) return true;
            if (draggedHudId != null) {
                float[] snapped = AsiaHud.snapEditorPosition(draggedHudId,
                    (float) click.x() - hudDragOffsetX, (float) click.y() - hudDragOffsetY, width, height);
                AsiaHud.setEditorPosition(draggedHudId, snapped[0], snapped[1], width, height);
            }
            return true;
        }
        if (movingWindow) {
            windowOffsetX += (float) offsetX;
            windowOffsetY += (float) offsetY;
            clampWindowOffset(uiScale());
            return true;
        }
        if (resizingWindow) {
            float scale = uiScale();
            float rightSpace = (width - frameLeft - 8) / scale;
            float bottomSpace = (height - frameTop - 8) / scale;
            float nextWidth = Math.clamp(windowWidth + (float) offsetX / scale, 520F, Math.max(520, rightSpace));
            float nextHeight = Math.clamp(windowHeight + (float) offsetY / scale, MIN_WINDOW_HEIGHT,
                Math.max(MIN_WINDOW_HEIGHT, bottomSpace));
            windowOffsetX += (nextWidth - windowWidth) * scale / 2;
            windowOffsetY += (nextHeight - windowHeight) * scale / 2;
            windowWidth = nextWidth;
            windowHeight = nextHeight;
            clampWindowOffset(uiScale());
            return true;
        }
        if (draggedSlider == null) return false;
        draggedSlider.update((float) (click.x() - frameLeft) / dragScale);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (hudEditEnabled) {
            if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && AsiaHud.finishEditorResize()) return true;
            if (draggedHudId != null) AsiaHud.saveEditorPosition();
            draggedHudId = null;
            return true;
        }
        if (movingWindow || resizingWindow) {
            movingWindow = resizingWindow = false;
            saveWindow();
            return true;
        }
        if (draggedSlider == null) return false;
        draggedSlider = null;
        save();
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (hudEditEnabled) {
            if (input.key() == GLFW.GLFW_KEY_ESCAPE) finishHudEditing();
            else if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) close();
            return true;
        }
        if (closingAt != 0) return true;
        if (bindingModule != null) {
            int key = input.key();
            AsiaClient.get().setModuleKeybind(bindingModule,
                key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE ? -1 : key);
            bindingModule = null;
            return true;
        }
        if (focusedField != null) {
            if (input.key() == GLFW.GLFW_KEY_ESCAPE || input.key() == GLFW.GLFW_KEY_ENTER) {
                commitField();
                return true;
            }
            boolean control = (input.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
            boolean shift = (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
            EditField field = focusedField;
            if (control && input.key() == GLFW.GLFW_KEY_A) { field.anchor = 0; field.cursor = field.value.length(); }
            else if (control && (input.key() == GLFW.GLFW_KEY_C || input.key() == GLFW.GLFW_KEY_X)) {
                client.keyboard.setClipboard(field.value.substring(Math.min(field.cursor, field.anchor), Math.max(field.cursor, field.anchor)));
                if (input.key() == GLFW.GLFW_KEY_X) field.replace("");
            } else if (control && input.key() == GLFW.GLFW_KEY_V) field.replace(client.keyboard.getClipboard());
            else if (input.key() == GLFW.GLFW_KEY_BACKSPACE) field.erase(true);
            else if (input.key() == GLFW.GLFW_KEY_DELETE) field.erase(false);
            else if (input.key() == GLFW.GLFW_KEY_LEFT) field.move(-1, shift);
            else if (input.key() == GLFW.GLFW_KEY_RIGHT) field.move(1, shift);
            else if (input.key() == GLFW.GLFW_KEY_HOME) { field.cursor = 0; if (!shift) field.anchor = 0; }
            else if (input.key() == GLFW.GLFW_KEY_END) { field.cursor = field.value.length(); if (!shift) field.anchor = field.cursor; }
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (guide) guide = false;
            else if (selectedModule != null && motion(selectedModule).openOptions != null) motion(selectedModule).openOptions = null;
            else close();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) { close(); return true; }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (closingAt != 0 || hudEditEnabled || bindingModule != null || Character.isISOControl(input.codepoint())) return false;
        if (focusedField == null) {
            guide = false;
            focusedField = search;
        }
        focusedField.replace(new String(Character.toChars(input.codepoint())));
        return true;
    }

    private void commitField() {
        if (focusedField != null && focusedField != search) save();
        focusedField = null;
        editingSetting = null;
        settingField = null;
    }

    @Override
    public void close() {
        boolean editingHud = hudEditEnabled;
        finishHudEditing();
        draggedSlider = null;
        bindingModule = null;
        commitField();
        save();
        if (editingHud || glassOpenedAt == 0) client.setScreen(parent);
        else if (closingAt == 0) closingAt = System.nanoTime();
    }

    @Override
    public void tick() {
        if (closingAt != 0 && System.nanoTime() - closingAt >= 200_000_000L) client.setScreen(parent);
    }

    @Override
    public void removed() {
        finishHudEditing();
        save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private boolean interactive() {
        return closingAt == 0 && glassOpenedAt != 0 && lastFrameAt - glassOpenedAt >= 220_000_000L;
    }

    private float uiScale() {
        if (draggedSlider != null) return dragScale;
        ClientModule gui = AsiaClient.get().modules().get("clickgui");
        float requested = (float) gui.number("Scale", 1);
        var window = client.getWindow();
        int pixelHeight = Math.max(1, window.getFramebufferHeight());
        float quarterSteps = Math.round(Math.clamp(pixelHeight / 540F, 1F, 4F) * 4F);
        float referenceScale = Math.min(quarterSteps / 4F, Math.max(.5F, window.getFramebufferWidth() / 700F));
        float fitted = Math.min((width - 16) / windowWidth, (height - 16) / windowHeight);
        return Math.max(.05F, Math.min(referenceScale * height / pixelHeight * requested, fitted));
    }

    private void clampWindowOffset(float scale) {
        float limitX = Math.max(0, (width - windowWidth * scale) / 2 - 8);
        float limitY = Math.max(0, (height - windowHeight * scale) / 2 - 8);
        windowOffsetX = Math.clamp(windowOffsetX, -limitX, limitX);
        windowOffsetY = Math.clamp(windowOffsetY, -limitY, limitY);
    }

    private void loadWindow() {
        double[] layout = AsiaClient.get().config().panelPositions.get("pvp-sidebar");
        if (layout != null && layout.length == 5 && java.util.Arrays.stream(layout).allMatch(Double::isFinite)) {
            windowOffsetX = (float) layout[0];
            windowOffsetY = (float) layout[1];
            windowWidth = Math.clamp((float) layout[2], 520F, 4096F);
            windowHeight = Math.clamp((float) layout[3], MIN_WINDOW_HEIGHT, 4096F);
            theme = Math.clamp((int) layout[4], 0, THEME_SWATCHES.length - 1);
        } else {
            windowOffsetX = 0;
            windowOffsetY = 0;
            windowWidth = DEFAULT_WIDTH;
            windowHeight = DEFAULT_HEIGHT;
            theme = 0;
        }
        refreshProfiles();
    }

    private void saveWindow() {
        AsiaClient.get().config().panelPositions.put("pvp-sidebar",
            new double[] {windowOffsetX, windowOffsetY, windowWidth, windowHeight, theme});
        save();
    }

    private float cardWidth() { return (windowWidth - CARD_X - PvpSidebarNav.CONTENT_PAD - CARD_GAP) / 2; }
    private float contentBottom() { return windowHeight - 6; }
    private boolean chinese() { return ClientGui.isChinese(); }
    private String tr(String zh, String en) { return PvpGuiText.text(chinese(), zh, en); }
    private void save() { AsiaClient.get().saveConfig(); }
    private boolean hovered(float x, float y, float width, float height) {
        return (!drawingCards || inCardViewport(mouseX, mouseY)) && inside(mouseX, mouseY, x, y, width, height);
    }
    private boolean inCardViewport(float x, float y) {
        return inside(x, y, PvpSidebarNav.WIDTH, CONTENT_TOP, windowWidth - PvpSidebarNav.WIDTH, contentBottom() - CONTENT_TOP);
    }
    private static boolean inside(float mx, float my, float x, float y, float width, float height) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }

    private String keyName(int key) {
        if (key == -1) return tr("未绑定", "Not bound");
        if (chinese() && ClientModule.isMouseKeybind(key)) return "鼠标 " + (ClientModule.mouseButton(key) + 1);
        return ClientGui.keyName(key);
    }

    private String numberValue(ClientModule module, ClientSetting setting) {
        if ("tab_traces".equals(module.id()) && "Player Limit".equals(setting.name()) && setting.number() > 10.0D) {
            return tr("全部", "All");
        }
        if (module.id().equals("notification") && setting.number() == -1) return tr("原位置", "Original");
        boolean blockHighlight = module.id().equals(MODULE_ID);
        String format = blockHighlight && setting.name().equals("Expansion") ? "%.4f" : "%.2f";
        String value = String.format(Locale.ROOT, format, setting.number()).replaceAll("0+$", "").replaceAll("\\.$", "");
        if (blockHighlight) {
            return switch (setting.name()) {
                case "Rainbow Delay" -> value + " ms";
                case "Width" -> value + " px";
                case "Expansion" -> value + tr(" 格", " blocks");
                case "Size Multiplier", "Inner Width", "Outer Width" -> value + "×";
                default -> value;
            };
        }
        if (module.id().equals("hitbox") && setting.name().equals("Thickness")) return value + "×";
        if (setting.name().equals("Fade-Duration") || setting.name().equals("Fade Duration")) return value + tr(" 刻", " tick");
        if (setting.name().equals("Level") || setting.name().contains("Scale")) return value + "×";
        return value;
    }


    private static float textWidth(String text, float size) { return PvpSidebarFont.width(text, size); }

    private void label(String text, float x, float y, float height, Color color, float size) {
        PvpSidebarFont.drawRow(text, x, y, height, ink(color), size, NvgText.Align.LEFT, false, glassRendered && theme == 0);
    }

    private void bold(String text, float x, float y, float height, Color color, float size) {
        PvpSidebarFont.drawRow(text, x, y, height, ink(color), size, NvgText.Align.LEFT, true, glassRendered && theme == 0);
    }

    private void centered(String text, float x, float y, Color color, float size) {
        PvpSidebarFont.drawCentered(text, x, y, ink(color), size, false, glassRendered && theme == 0);
    }

    private void right(String text, float x, float y, float height, Color color, float size) {
        PvpSidebarFont.drawRow(text, x, y, height, color, size, NvgText.Align.RIGHT, false, glassRendered && theme == 0);
    }

    private static String fit(String text, float width, float size) {
        if (textWidth(text, size) <= width) return text;
        if (width < textWidth("…", size)) return "";
        String result = text;
        while (!result.isEmpty() && textWidth(result + "…", size) > width) {
            result = result.substring(0, result.offsetByCodePoints(result.length(), -1));
        }
        return result + "…";
    }

    private Color ink(Color color) {
        if (theme != 1 || hudEditEnabled) return color;
        float brightness = (color.getRed() * .21F + color.getGreen() * .72F + color.getBlue() * .07F) / 255;
        return mix(new Color(0x808796), new Color(0x1C2029), Math.clamp((brightness - .47F) * 1.9F, 0F, 1F));
    }

    private Color wash(float amount) {
        return theme == 1 ? alpha(new Color(0x10141C), Math.min(1, amount * 1.2F)) : alpha(Color.WHITE, amount);
    }

    private static Color alpha(Color color, float opacity) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.round(255 * Math.clamp(opacity, 0F, 1F)));
    }

    private static Color mix(Color start, Color end, float progress) {
        return new Color(Math.round(start.getRed() + (end.getRed() - start.getRed()) * progress),
            Math.round(start.getGreen() + (end.getGreen() - start.getGreen()) * progress),
            Math.round(start.getBlue() + (end.getBlue() - start.getBlue()) * progress),
            Math.round(start.getAlpha() + (end.getAlpha() - start.getAlpha()) * progress));
    }

    private static void box(NVG nvg, float x, float y, float width, float height, Color fill, Color border, float radius) {
        fill(nvg, x, y, width, height, fill, radius);
        nvg.hollowRect(x + .5F, y + .5F, width - 1, height - 1, 1, border, radius - .5F);
    }

    private static void colorPreview(NVG nvg, float x, float y, float width, float height, float radius, int argb) {
        Color color = new Color(argb, true);
        Color opaque = new Color(argb);
        if (color.getAlpha() == 255) {
            fill(nvg, x, y, width, height, opaque, radius);
            return;
        }
        float opacity = color.getAlpha() / 255F;
        Color light = mix(new Color(80, 91, 106), opaque, opacity);
        Color dark = mix(new Color(42, 52, 65), opaque, opacity);
        fill(nvg, x, y, width, height, light, radius);
        PvpSidebarNav.checkerTiles(nvg, x, y, width, height, radius, dark);
    }

    private static final class EditField {
        private String value;
        private int cursor;
        private int anchor;
        private final Consumer<String> changed;

        private EditField(String value, Consumer<String> changed) {
            this.value = value;
            this.cursor = value.length();
            this.anchor = cursor;
            this.changed = changed;
        }

        private void replace(String inserted) {
            String clean = inserted.codePoints().filter(codepoint -> !Character.isISOControl(codepoint))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
            int start = Math.min(cursor, anchor);
            int end = Math.max(cursor, anchor);
            int allowed = Math.max(0, 256 - value.length() + end - start);
            if (clean.length() > allowed) clean = clean.substring(0, allowed);
            value = value.substring(0, start) + clean + value.substring(end);
            cursor = start + clean.length();
            anchor = cursor;
            changed.accept(value);
        }

        private void erase(boolean backwards) {
            if (cursor == anchor) {
                if (backwards && cursor > 0) anchor = value.offsetByCodePoints(cursor, -1);
                else if (!backwards && cursor < value.length()) anchor = value.offsetByCodePoints(cursor, 1);
            }
            replace("");
        }

        private void move(int direction, boolean selecting) {
            if (direction < 0 && cursor > 0 || direction > 0 && cursor < value.length()) cursor = value.offsetByCodePoints(cursor, direction);
            if (!selecting) anchor = cursor;
        }
    }
}
