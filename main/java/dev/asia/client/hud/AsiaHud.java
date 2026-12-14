package dev.asia.client.hud;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.github.noamm9.nvgrenderer.nvg.Font;
import com.github.noamm9.nvgrenderer.nvg.NVG;
import dev.asia.client.AsiaClient;
import dev.asia.client.armorstatus.ArmorStatusHud;
import dev.asia.client.betterchat.BetterChat;
import dev.asia.client.config.ClientConfig;
import dev.asia.client.coolite.CooldownHud;
import dev.asia.client.itemcounter.ItemCounterHud;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;
import dev.asia.client.module.ModuleManager;
import dev.asia.client.music.MusicController;
import dev.asia.client.notification.AsiaNotificationManager;
import dev.asia.client.reachdisplay.ReachDisplay;
import dev.asia.client.render.AsiaTextRenderer;
import dev.asia.client.sprint.Sprint;
import dev.asia.client.sprint.SprintHud;
import dev.asia.client.ui.ClientGui;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public final class AsiaHud {
    public static final String CACHING_SETTING = "HUD Caching";
    private static final Font FONT = new Font("assets/asia/font/sf_ui_display.ttf");
    private static final Font EDITOR_ITEM_FONT = new Font("assets/asia/font/wqy_microhei.ttf");
    private static final Color WHITE = Color.WHITE;
    private static final Color TEXT_SHADOW = new Color(0, 0, 0, 72);
    private static final Color TAB_BACKGROUND = new Color(0, 0, 0, 160);
    private static final Color TAB_VALUE_COLOR = new Color(220, 220, 220);
    private static final Color CLARITY_WARNING = new Color(0xFFA500);
    private static final Color CLARITY_CRITICAL = new Color(0xFF0000);
    private static final int[] ROMAN_VALUES = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
    private static final String[] ROMAN_DIGITS = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
    private static final float RESIZE_HANDLE_SIZE = 4.0F;
    private static final Map<String, Float> hudTextWidths = new HashMap<>();
    private static float hudTextSize;
    private static float hudPixelRatio;
    private static final Map<String, ArrayAnimation> arrayAnimations = new HashMap<>();
    private static final float[] tpsSamples = new float[20];
    private static int tpsSampleCount;
    private static int tpsSampleIndex;
    private static long lastTimeUpdateNanos;
    private static boolean draggingCompass;
    private static EditorResize editorResize;
    private static boolean textShadowEnabled = true;
    private static boolean editorMode;
    private static boolean tabStringEditing;
    private static final List<EditorElement> visibleElements = new ArrayList<>();
    private static final List<TabPanel> tabPanels = new ArrayList<>();
    private static final Map<String, InformationWidth> informationWidths = new HashMap<>();
    private static ClientConfig informationConfig;
    private static boolean informationVanillaFont;

    public static final int TAB_UP = 0;
    public static final int TAB_DOWN = 1;
    public static final int TAB_LEFT = 2;
    public static final int TAB_RIGHT = 3;
    public static final int TAB_ENTER = 4;

    private record EditorElement(String id, String label, float x, float y, float width, float height,
                                 float anchorOffsetX, float anchorOffsetY) {
    }

    private record EditorResize(EditorElement element, float mouseX, float mouseY, float startScale,
                                boolean left, boolean top) {
    }

    private record ArrayRow(ClientModule module, float textWidth, float left, float rowY, float xOffset, float progress, Color color) {
    }

    private record PotionRow(String text, Color color, float width, StatusEffectInstance effect) {
    }

    private record ClarityPotionRow(StatusEffectInstance effect, String timer, String level, Color color,
                                    float width, float iconColumnWidth) {
    }

    private record InformationWidth(float contentWidth, float anchorWidth, String contentKey) {
    }

    public record InformationRegion(float x, float y, float width, float height) {
    }

    public record CachedInformation(List<InformationRegion> regions, Runnable drawBackgrounds) {
    }

    private record InformationLayer(InformationBackgrounds backgrounds, List<Runnable> contents) {
        private void drawContents() {
            contents.forEach(Runnable::run);
        }
    }

    private static final class ArrayAnimation {
        private float progress;
        private long updatedAt;

        private ArrayAnimation(long now) {
            updatedAt = now;
        }

        private void update(boolean enabled, long now, boolean immediate) {
            float delta = Math.max(0L, now - updatedAt) / 180.0F;
            progress = immediate ? (enabled ? 1.0F : 0.0F)
                : Math.max(0.0F, Math.min(1.0F, progress + (enabled ? delta : -delta)));
            updatedAt = now;
        }
    }

    private enum TabPanelType {
        CATEGORY,
        MODULE,
        SETTING
    }

    private static final class TabPanel {
        private final TabPanelType type;
        private final Object owner;
        private final List<?> entries;
        private final String[] values;
        private int selectedIndex;
        private float selectorY;

        private TabPanel(TabPanelType type, Object owner, List<?> entries) {
            this.type = type;
            this.owner = owner;
            this.entries = entries;
            this.values = new String[entries.size()];
        }
    }

    private AsiaHud() {
    }

    public static void setEditorMode(boolean enabled) {
        editorMode = enabled;
    }

    public static boolean isEditorMode() {
        return editorMode;
    }

    public static void prepareInformationFont() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientModule hud = AsiaClient.get().modules().get("hud");
        if (hud == null || !hud.enabled()) return;
        boolean vanillaFont = usesVanillaInformationFont(hud);
        boolean clarity = usesClarityPotions(hud) && bool(hud, "Potions...", "Enabled", false);
        if (!vanillaFont && !clarity) return;
        StringBuilder glyphs = new StringBuilder("0123456789:");
        if (clarity) glyphs.append("IVXLCDM∞");
        if (vanillaFont) {
            glyphs.append("., -FPSPingmsTPSblocks/secSNWEAsid");
            glyphs.append(watermarkText(client, hud)).append(" Client Release ").append(AsiaClient.RELEASE_DATE);
            String sprintText = SprintHud.text(client, editorMode);
            if (sprintText != null) glyphs.append(sprintText);
            if (client.player != null) {
                for (StatusEffectInstance effect : client.player.getStatusEffects()) {
                    glyphs.append(effect.getEffectType().value().getName().getString());
                }
            }
        }
        // Minecraft bakes glyph textures during measurement; keep that outside NanoVG's frame.
        client.textRenderer.getWidth(glyphs.toString());
    }

    public static boolean shouldHideVanillaPotions() {
        AsiaClient asia = AsiaClient.get();
        if (asia == null || !asia.config().hudEnabled) return false;
        ClientModule hud = asia.modules().get("hud");
        ClientSetting potions = hud == null ? null : hud.findGroup("Potions...");
        return hud != null && hud.enabled() && potions != null && enabled(potions, "Enabled");
    }

    public static void handleTabGuiKey(int action) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientModule hud = AsiaClient.get().modules().get("hud");
        if (hud == null || !hud.enabled() || !hud.setting("Tab-Gui", true)) {
            tabStringEditing = false;
            return;
        }
        if (client.player == null || client.world == null || client.currentScreen != null) return;
        ensureTabPanels(AsiaClient.get().modules());
        if (tabPanels.isEmpty()) return;

        if (tabStringEditing) {
            if (action == TAB_ENTER || action == TAB_LEFT) tabStringEditing = false;
            return;
        }

        TabPanel panel = tabPanels.getLast();
        if (action == TAB_UP || action == TAB_DOWN) {
            int next = panel.selectedIndex + (action == TAB_UP ? -1 : 1);
            if (next >= 0 && next < panel.entries.size()) panel.selectedIndex = next;
            return;
        }

        Object selected = selectedEntry(panel);
        if (selected == null) return;
        if (action == TAB_LEFT) {
            if (tabPanels.size() > 1) tabPanels.removeLast();
            return;
        }

        if (action == TAB_RIGHT) {
            if (selected instanceof ModuleCategory category) {
                openModules(category, AsiaClient.get().modules());
            } else if (selected instanceof ClientModule module) {
                openSettings(module, module.settings());
            } else if (selected instanceof ClientSetting setting) {
                if (setting.type() == ClientSetting.Type.GROUP) {
                    openSettings(setting, setting.children());
                } else if (setting.type() == ClientSetting.Type.BOOLEAN) {
                    setting.toggle();
                    AsiaClient.get().saveConfig();
                } else if (setting.type() == ClientSetting.Type.NUMBER) {
                    return;
                } else if (setting.type() == ClientSetting.Type.ENUM) {
                    setting.cycleOption();
                    AsiaClient.get().saveConfig();
                }
            }
            return;
        }

        if (action == TAB_ENTER) {
            if (selected instanceof ModuleCategory category) {
                openModules(category, AsiaClient.get().modules());
            } else if (selected instanceof ClientModule module) {
                module.toggle();
                AsiaClient.get().saveConfig();
            } else if (selected instanceof ClientSetting setting) {
                if (setting.type() == ClientSetting.Type.BOOLEAN) {
                    setting.toggle();
                    AsiaClient.get().saveConfig();
                } else if (setting.type() == ClientSetting.Type.ACTION) {
                    setting.runAction();
                    AsiaClient.get().saveConfig();
                } else if (setting.type() == ClientSetting.Type.ENUM) {
                    setting.cycleOption();
                    AsiaClient.get().saveConfig();
                } else if (setting.type() == ClientSetting.Type.STRING) {
                    tabStringEditing = true;
                } else if (setting.type() == ClientSetting.Type.GROUP) {
                    openSettings(setting, setting.children());
                }
            }
        }
    }

    private static void ensureTabPanels(ModuleManager modules) {
        if (tabPanels.isEmpty()) {
            List<ModuleCategory> categories = java.util.Arrays.stream(ModuleCategory.values())
                .filter(category -> !modules.byCategory(category).isEmpty())
                .toList();
            tabPanels.add(new TabPanel(TabPanelType.CATEGORY, null, categories));
        }
        for (int index = 1; index < tabPanels.size(); index++) {
            TabPanel previous = tabPanels.get(index - 1);
            Object selected = selectedEntry(previous);
            TabPanel current = tabPanels.get(index);
            if (selected == null || (current.owner != selected && !tabEntryMatches(current.owner, selected))) {
                tabPanels.subList(index, tabPanels.size()).clear();
                break;
            }
            if (current.entries.isEmpty()) {
                tabPanels.subList(index, tabPanels.size()).clear();
                break;
            }
            current.selectedIndex = Math.min(current.selectedIndex, current.entries.size() - 1);
        }
        if (tabPanels.size() == 1 && !tabPanels.getFirst().entries.isEmpty()) {
            tabPanels.getFirst().selectedIndex = Math.min(tabPanels.getFirst().selectedIndex,
                tabPanels.getFirst().entries.size() - 1);
        }
    }

    private static boolean tabEntryMatches(Object owner, Object selected) {
        return owner instanceof ClientSetting setting && selected instanceof ClientSetting selectedSetting
            && setting == selectedSetting;
    }

    private static Object selectedEntry(TabPanel panel) {
        if (panel.entries.isEmpty() || panel.selectedIndex < 0 || panel.selectedIndex >= panel.entries.size()) return null;
        return panel.entries.get(panel.selectedIndex);
    }

    private static void openModules(ModuleCategory category, ModuleManager modules) {
        ensureTabPanels(modules);
        if (tabPanels.size() > 1) tabPanels.subList(1, tabPanels.size()).clear();
        List<ClientModule> entries = modules.byCategory(category).stream().toList();
        if (!entries.isEmpty()) tabPanels.add(new TabPanel(TabPanelType.MODULE, category, entries));
    }

    private static void openSettings(Object owner, List<ClientSetting> settings) {
        if (settings.isEmpty()) return;
        if (!tabPanels.isEmpty() && tabPanels.getLast().owner == owner) return;
        tabPanels.add(new TabPanel(TabPanelType.SETTING, owner, List.copyOf(settings)));
    }

    private static double numberStep(ClientSetting setting) {
        return setting.step() > 0.0D ? setting.step() : 1.0D;
    }

    public static void adjustSelectedTabNumber(boolean increase) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientModule hud = AsiaClient.get().modules().get("hud");
        if (client.currentScreen != null || tabPanels.isEmpty() || hud == null || !hud.enabled()
            || !hud.setting("Tab-Gui", true)) return;
        TabPanel panel = tabPanels.getLast();
        Object selected = selectedEntry(panel);
        if (panel.type != TabPanelType.SETTING || !(selected instanceof ClientSetting setting)
            || setting.type() != ClientSetting.Type.NUMBER) return;
        setting.setNumber(setting.number() + (increase ? numberStep(setting) : -numberStep(setting)));
        AsiaClient.get().saveConfig();
    }

    public static boolean isTabStringEditing() {
        return tabStringEditing;
    }

    public static void appendSelectedTabString(String value) {
        if (!tabStringEditing || tabPanels.isEmpty()) return;
        Object selected = selectedEntry(tabPanels.getLast());
        if (!(selected instanceof ClientSetting setting) || setting.type() != ClientSetting.Type.STRING
            || setting.stringValue().length() + value.length() > 128) return;
        setting.setStringValue(setting.stringValue() + value);
        AsiaClient.get().saveConfig();
    }

    public static void deleteSelectedTabStringCharacter() {
        if (!tabStringEditing || tabPanels.isEmpty()) return;
        Object selected = selectedEntry(tabPanels.getLast());
        if (!(selected instanceof ClientSetting setting) || setting.type() != ClientSetting.Type.STRING) return;
        String value = setting.stringValue();
        if (value.isEmpty()) return;
        int end = value.offsetByCodePoints(value.length(), -1);
        setting.setStringValue(value.substring(0, end));
        AsiaClient.get().saveConfig();
    }

    private static void renderTabGui(NVG nvg, float scale, float size, Color accent, ModuleManager modules) {
        ensureTabPanels(modules);
        float x = 0.0F;
        EditorElement watermark = findEditorElement("watermark");
        float y = watermark == null ? 2.0F * scale : watermark.y() + watermark.height() + 2.0F * scale;
        float rowHeight = size + 2.0F * scale;
        float availableWidth = MinecraftClient.getInstance().getWindow().getScaledWidth() - 2.0F;
        for (TabPanel panel : tabPanels) {
            if (panel.entries.isEmpty()) continue;
            float panelWidth = tabPanelWidth(panel, size, Math.max(1.0F, availableWidth - x));
            float panelHeight = panel.entries.size() * rowHeight;
            nvg.rect(x, y, panelWidth, panelHeight, TAB_BACKGROUND, 0.0F);
            panel.selectorY += (panel.selectedIndex * rowHeight - panel.selectorY) / 6.5F;
            nvg.rect(x, y + panel.selectorY, panelWidth, rowHeight, accent, 0.0F);
            nvg.pushScissor(x, y, panelWidth, panelHeight);
            for (int index = 0; index < panel.entries.size(); index++) {
                float rowY = y + index * rowHeight;
                Object entry = panel.entries.get(index);
                String label = tabEntryLabel(entry);
                String value = panel.values[index];
                if (entry instanceof ClientSetting setting && setting.type() == ClientSetting.Type.STRING
                    && setting == selectedEntry(panel) && tabStringEditing) value += "_";
                float textX = x + (index == panel.selectedIndex ? 8.0F : 2.0F) * scale;
                float valueWidth = 0.0F;
                if (!value.isEmpty()) {
                    value = fitHudText(value, size, panelWidth - 8.0F);
                    valueWidth = hudTextWidth(value, size);
                    drawRightAlignedHudRow(value, valueWidth, x + panelWidth - 3.0F * scale, rowY, rowHeight,
                        TAB_VALUE_COLOR, size);
                }
                float maxLabelWidth = panelWidth - (value.isEmpty() ? 6.0F : valueWidth + 10.0F * scale);
                label = fitHudText(label, size, maxLabelWidth);
                drawHudRow(label, textX, rowY, rowHeight, WHITE, size, NvgText.Align.LEFT);
            }
            nvg.popScissor();
            x += panelWidth + 3.0F * scale;
            if (x >= availableWidth) break;
        }
    }

    private static float tabPanelWidth(TabPanel panel, float size, float availableWidth) {
        float width = 0.0F;
        for (int index = 0; index < panel.entries.size(); index++) {
            Object entry = panel.entries.get(index);
            String value = tabEntryValue(entry);
            panel.values[index] = value;
            width = Math.max(width, hudTextWidth(tabEntryLabel(entry), size) + hudTextWidth(value, size));
        }
        return Math.min(width + 15.0F, availableWidth);
    }

    private static String tabEntryLabel(Object entry) {
        if (entry instanceof ModuleCategory category) return category.title();
        if (entry instanceof ClientModule module) return module.name();
        if (entry instanceof ClientSetting setting) return setting.name();
        return "";
    }

    private static String tabEntryValue(Object entry) {
        if (entry instanceof ClientModule module) return module.enabled() ? "ON" : "OFF";
        if (!(entry instanceof ClientSetting setting)) return "";
        return switch (setting.type()) {
            case BOOLEAN -> setting.enabled() ? "ON" : "OFF";
            case NUMBER -> setting.step() < 1.0D ? String.format(java.util.Locale.ROOT, "%.1f", setting.number())
                : String.valueOf(Math.round(setting.number()));
            case ENUM, STRING -> setting.option();
            case COLOR -> "COLOR";
            case GROUP -> ">";
            case ACTION -> "";
        };
    }

    private static String fitHudText(String text, float size, float maxWidth) {
        if (maxWidth <= 0.0F) return "";
        String fitted = text;
        while (!fitted.isEmpty() && hudTextWidth(fitted, size) > maxWidth) {
            fitted = fitted.substring(0, fitted.length() - 1);
        }
        return fitted;
    }

    public static void recordWorldTimeUpdate() {
        long now = System.nanoTime();
        if (lastTimeUpdateNanos != 0L) {
            double seconds = (now - lastTimeUpdateNanos) / 1_000_000_000.0D;
            tpsSamples[tpsSampleIndex] = (float) MathHelper.clamp(20.0D / seconds, 0.0D, 20.0D);
            tpsSampleIndex = (tpsSampleIndex + 1) % tpsSamples.length;
            tpsSampleCount = Math.min(tpsSampleCount + 1, tpsSamples.length);
        }
        lastTimeUpdateNanos = now;
    }

    public static void beginCompassDrag(float mouseX, float mouseY) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!(client.currentScreen instanceof ChatScreen) || client.player == null
            || !AsiaClient.get().config().hudEnabled || client.getDebugHud().shouldShowDebugHud()) return;
        ClientModule hud = AsiaClient.get().modules().get("hud");
        ClientSetting direction = hud == null ? null : hud.findGroup("Direction...");
        if (direction == null || !hud.enabled() || !enabled(direction, "Enabled")) return;
        EditorElement compass = findEditorElement("direction");
        if (compass == null || beginEditorResize(compass, mouseX, mouseY)) return;
        draggingCompass = mouseX >= compass.x() && mouseX <= compass.x() + compass.width()
            && mouseY >= compass.y() && mouseY <= compass.y() + compass.height();
    }

    public static void updateCompassDrag(float mouseX, float mouseY) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (resizeEditorElement(mouseX, mouseY, client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight())) return;
        if (!draggingCompass) return;
        ClientModule hud = AsiaClient.get().modules().get("hud");
        float screenWidth = client.getWindow().getScaledWidth();
        float screenHeight = client.getWindow().getScaledHeight();
        float scale = HudScale.get("direction");
        float halfWidth = Math.min(150.0F * scale, screenWidth) * 0.5F;
        float compassHeight = Math.min(20.0F * scale, screenHeight);
        hud.findChild("Direction...", "Pos-X").setNumber(
            MathHelper.clamp(mouseX, halfWidth, Math.max(halfWidth, screenWidth - halfWidth)));
        hud.findChild("Direction...", "Pos-Y").setNumber(
            MathHelper.clamp(mouseY, 0.0F, Math.max(0.0F, screenHeight - compassHeight)));
    }

    public static void endCompassDrag() {
        finishEditorResize();
        if (draggingCompass) AsiaClient.get().saveConfig();
        draggingCompass = false;
    }

    public static boolean beginEditorResize(float mouseX, float mouseY) {
        for (int i = visibleElements.size() - 1; i >= 0; i--) {
            if (beginEditorResize(visibleElements.get(i), mouseX, mouseY)) return true;
        }
        return false;
    }

    private static boolean beginEditorResize(EditorElement element, float mouseX, float mouseY) {
        if (element.width() <= 0.0F || element.height() <= 0.0F) return false;
        boolean left = mouseX < element.x() + element.width() * 0.5F;
        boolean top = mouseY < element.y() + element.height() * 0.5F;
        float cornerX = element.x() + (left ? 0.0F : element.width());
        float cornerY = element.y() + (top ? 0.0F : element.height());
        float hitSize = RESIZE_HANDLE_SIZE + 1.0F;
        if (Math.abs(mouseX - cornerX) > Math.min(hitSize, element.width() * 0.5F)
            || Math.abs(mouseY - cornerY) > Math.min(hitSize, element.height() * 0.5F)) return false;
        editorResize = new EditorResize(element, mouseX, mouseY, HudScale.get(element.id()), left, top);
        return true;
    }

    public static boolean resizeEditorElement(float mouseX, float mouseY, int screenWidth, int screenHeight) {
        EditorResize resize = editorResize;
        if (resize == null) return false;
        EditorElement start = resize.element();
        float dx = resize.left() ? -start.width() : start.width();
        float dy = resize.top() ? -start.height() : start.height();
        float ratio = 1.0F + ((mouseX - resize.mouseX()) * dx + (mouseY - resize.mouseY()) * dy) / (dx * dx + dy * dy);
        float fitScale = resize.startScale() * Math.min(screenWidth / start.width(), screenHeight / start.height());
        String id = start.id();
        boolean reachDisplay = ReachDisplay.MODULE_ID.equals(id);
        float minScale = reachDisplay ? ReachDisplay.MIN_SCALE : HudScale.MIN;
        float maxScale = MathHelper.clamp(fitScale, minScale, reachDisplay ? ReachDisplay.MAX_SCALE : HudScale.MAX);
        float scale = MathHelper.clamp(resize.startScale() * ratio, minScale, maxScale);
        if (scale == HudScale.get(id)) return true;
        HudScale.set(id, scale);
        ratio = HudScale.get(id) / resize.startScale();
        float width = start.width() * ratio;
        float height = start.height() * ratio;
        float x = start.x() + (resize.left() ? start.width() - width : 0.0F);
        float y = start.y() + (resize.top() ? start.height() - height : 0.0F);
        EditorElement resized = new EditorElement(id, start.label(), x, y, width, height,
            start.anchorOffsetX() * ratio, start.anchorOffsetY() * ratio);
        setEditorPosition(resized, x, y, screenWidth, screenHeight);
        return true;
    }

    public static boolean isEditorResizing() {
        return editorResize != null;
    }

    public static boolean finishEditorResize() {
        EditorResize resize = editorResize;
        if (resize == null) return false;
        editorResize = null;
        if (resize.startScale() != HudScale.get(resize.element().id())) saveEditorPosition();
        return true;
    }

    public static String editorHit(float mouseX, float mouseY) {
        for (int i = visibleElements.size() - 1; i >= 0; i--) {
            EditorElement element = visibleElements.get(i);
            if (ScoreboardHud.ID.equals(element.id())) continue;
            if (mouseX >= element.x() && mouseX <= element.x() + element.width()
                && mouseY >= element.y() && mouseY <= element.y() + element.height()) return element.id();
        }
        return null;
    }

    public static boolean hasItemCounterEditorElements() {
        for (EditorElement element : visibleElements) {
            if (ItemCounterHud.isEditorElement(element.id())) return true;
        }
        return false;
    }

    public static boolean resizeEditorItem(float mouseX, float mouseY, double verticalAmount) {
        if (!editorMode || verticalAmount == 0.0 || !Double.isFinite(verticalAmount)) return false;
        String id = editorHit(mouseX, mouseY);
        if (id == null || !ItemCounterHud.isEditorElement(id)) return false;
        ItemCounterHud.resizeEditorItem(id, verticalAmount);
        return true;
    }

    public static float[] editorOffset(String id, float mouseX, float mouseY) {
        EditorElement element = findEditorElement(id);
        return element == null ? new float[]{0, 0} : new float[]{mouseX - element.x(), mouseY - element.y()};
    }

    public static float[] editorSize(String id) {
        EditorElement element = findEditorElement(id);
        return element == null ? new float[]{0, 0} : new float[]{element.width(), element.height()};
    }

    public static float[] editorPosition(String id) {
        EditorElement element = findEditorElement(id);
        return element == null ? new float[]{0, 0} : new float[]{element.x(), element.y()};
    }

    public static float[] snapEditorPosition(String id, float x, float y, float screenWidth, float screenHeight) {
        EditorElement moving = findEditorElement(id);
        if (moving == null || BetterChat.MODULE_ID.equals(id)) return new float[]{x, y};
        x = snapAxis(moving, x, y, screenWidth, true);
        y = snapAxis(moving, y, x, screenHeight, false);
        return new float[]{x, y};
    }

    public static float[] setEditorPosition(String id, float x, float y, float screenWidth, float screenHeight) {
        EditorElement element = findEditorElement(id);
        if (element == null) return new float[]{x, y};
        return setEditorPosition(element, x, y, screenWidth, screenHeight);
    }

    private static float[] setEditorPosition(EditorElement element, float x, float y, float screenWidth, float screenHeight) {
        String id = element.id();
        x = Math.max(0.0F, Math.min(Math.max(0.0F, screenWidth - element.width()), x));
        y = Math.max(0.0F, Math.min(Math.max(0.0F, screenHeight - element.height()), y));
        if ("direction".equals(id)) {
            ClientModule hud = AsiaClient.get().modules().get("hud");
            hud.findChild("Direction...", "Pos-X").setNumber(x - element.anchorOffsetX());
            hud.findChild("Direction...", "Pos-Y").setNumber(y - element.anchorOffsetY());
        } else if ("notification".equals(id)) {
            AsiaNotificationManager.setEditorPosition(x, y, screenWidth, screenHeight,
                element.width(), element.height());
        } else if ("coolite".equals(id)) {
            CooldownHud.setEditorPosition(x, y);
        } else if (ScoreboardHud.ID.equals(id)) {
            ScoreboardHud.setEditorPosition(x, y);
        } else if (HopliteKillsHud.MODULE_ID.equals(id)) {
            PlayerListPosition.setPosition(x, y);
        } else if (BetterChat.MODULE_ID.equals(id)) {
            BetterChat.move(Math.round(x), Math.round(y + element.height()), (int) screenWidth, (int) screenHeight);
        } else if (ItemCounterHud.isEditorElement(id)) {
            ItemCounterHud.setEditorPosition(id, x, y);
        } else {
            float anchorOffsetX = element.anchorOffsetX();
            InformationWidth reserved = informationWidths.get(id);
            if (reserved != null) {
                float scale = HudScale.get(id)
                    * (float) (AsiaClient.get().modules().get("hud").number("HUD-Scale", 2.0D) / 2.0D);
                float padding = scale;
                storeInformationWidth(id, new InformationWidth(reserved.contentWidth(),
                    (element.width() - padding * 2.0F) / scale, reserved.contentKey()));
                anchorOffsetX = -padding;
            }
            AsiaClient.get().config().hudPositions.put(id,
                new double[]{x - anchorOffsetX, y - element.anchorOffsetY()});
        }
        return new float[]{x, y};
    }

    public static void saveEditorPosition() {
        AsiaClient.get().saveConfig();
    }

    public static void renderEditorChatPreview(DrawContext context, boolean chinese) {
        MinecraftClient client = MinecraftClient.getInstance();
        EditorElement chat = chatEditorElement(client);
        int left = (int) chat.x();
        int top = (int) chat.y();
        int right = left + (int) chat.width();
        int bottom = top + (int) chat.height();
        float opacity = BetterChat.backgroundOpacity(client.options.getTextBackgroundOpacity().getValue().floatValue());
        if (opacity > 0.0F) {
            context.fill(left, top, right, bottom, ColorHelper.withAlpha(opacity, 0));
        }
        context.enableScissor(left, top, right, bottom);
        var matrices = context.getMatrices();
        float scale = (float) BetterChat.scale();
        matrices.pushMatrix().translate(left, bottom).scale(scale, scale);
        int lineHeight = BetterChat.lineHeight();
        int textColor = ColorHelper.withAlpha(client.options.getChatOpacity().getValue().floatValue() * 0.9F + 0.1F,
            0xFFFFFF);
        context.drawText(client.textRenderer, chinese ? "聊天消息预览" : "Chat message preview",
            BetterChat.PADDING, -lineHeight - 8, textColor, BetterChat.shadow());
        context.drawText(client.textRenderer, chinese ? "拖动此处移动聊天栏" : "Drag to move chat",
            BetterChat.PADDING, -8, textColor, BetterChat.shadow());
        matrices.popMatrix();
        context.disableScissor();
    }

    private static EditorElement chatEditorElement(MinecraftClient client) {
        int width = client.getWindow().getScaledWidth();
        int height = client.getWindow().getScaledHeight();
        int chatHeight = BetterChat.previewHeight(height);
        int bottom = Math.max(chatHeight, BetterChat.bottom(height));
        return new EditorElement(BetterChat.MODULE_ID, BetterChat.NAME, BetterChat.left(width),
            bottom - chatHeight, BetterChat.boxWidth(width), chatHeight, 0, 0);
    }

    public static void renderEditor(NVG nvg) {
        renderEditor(nvg, new Color(32, 190, 164, 55), new Color(130, 255, 229));
    }

    public static void renderEditor(NVG nvg, Color accent) {
        renderEditor(nvg, new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 55), accent.brighter());
    }

    private static void renderEditor(NVG nvg, Color fill, Color labelColor) {
        float screenWidth = MinecraftClient.getInstance().getWindow().getScaledWidth();
        float screenHeight = MinecraftClient.getInstance().getWindow().getScaledHeight();
        for (EditorElement element : visibleElements) {
            float x = element.x();
            float y = element.y();
            nvg.rect(x, y, Math.min(element.width(), screenWidth - x), Math.min(element.height(), screenHeight - y),
                fill, 1.0F);
            if (BetterChat.MODULE_ID.equals(element.id())) continue;
            if (ItemCounterHud.isEditorElement(element.id())) {
                float labelWidth = AsiaTextRenderer.width(element.label(), 8.0F, EDITOR_ITEM_FONT);
                float labelX = MathHelper.clamp(x + (element.width() - labelWidth) * 0.5F,
                    0.0F, Math.max(0.0F, screenWidth - labelWidth));
                float labelY = Math.min(screenHeight - 1, y >= 10.0F ? y - 2.0F : y + element.height() + 9.0F);
                AsiaTextRenderer.draw(element.label(), labelX, labelY, labelColor, 8.0F,
                    EDITOR_ITEM_FONT, NvgText.Align.LEFT, true);
                continue;
            }
            float labelWidth = AsiaTextRenderer.width(element.label(), 7.0F, FONT);
            float labelX = MathHelper.clamp(x, 0.0F, Math.max(0.0F, screenWidth - labelWidth));
            float labelY = MathHelper.clamp(Math.max(8.0F, y), 0.0F, screenHeight);
            drawHudText(element.label(), labelX, labelY, labelColor, 7.0F, NvgText.Align.LEFT);
        }
        for (EditorElement element : visibleElements) {
            drawResizeHandles(nvg, element, labelColor);
        }
    }

    private static void drawResizeHandles(NVG nvg, EditorElement element, Color color) {
        float size = Math.min(RESIZE_HANDLE_SIZE, Math.min(element.width(), element.height()) * 0.5F);
        if (size <= 0.0F) return;
        float x = element.x();
        float y = element.y();
        float right = x + element.width() - size;
        float bottom = y + element.height() - size;
        nvg.rect(x, y, size, size, color, 1.0F);
        nvg.rect(right, y, size, size, color, 1.0F);
        nvg.rect(x, bottom, size, size, color, 1.0F);
        nvg.rect(right, bottom, size, size, color, 1.0F);
    }

    public static void renderEditorRulers(NVG nvg, float x, float y, float elementWidth, float elementHeight,
                                          float screenWidth, float screenHeight) {
        renderEditorRulers(nvg, x, y, elementWidth, elementHeight, screenWidth, screenHeight, new Color(75, 225, 192));
    }

    public static void renderEditorRulers(NVG nvg, float x, float y, float elementWidth, float elementHeight,
                                          float screenWidth, float screenHeight, Color accent) {
        Color guide = new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 125);
        Color edgeGuide = new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 65);
        nvg.rect(x, 0, 1, screenHeight, guide, 0.0F);
        nvg.rect(0, y, screenWidth, 1, guide, 0.0F);
        nvg.rect(x + elementWidth, 0, 1, screenHeight, edgeGuide, 0.0F);
        nvg.rect(0, y + elementHeight, screenWidth, 1, edgeGuide, 0.0F);
        for (int tick = 0; tick < screenWidth; tick += 10) {
            float length = tick % 50 == 0 ? 7.0F : 3.0F;
            nvg.rect(tick, 0, 1, length, new Color(220, 220, 220, 90), 0.0F);
        }
        for (int tick = 0; tick < screenHeight; tick += 10) {
            float length = tick % 50 == 0 ? 7.0F : 3.0F;
            nvg.rect(0, tick, length, 1, new Color(220, 220, 220, 90), 0.0F);
        }
        String label = Math.round(x) + " x " + Math.round(y);
        float labelWidth = AsiaTextRenderer.width(label, 8.0F, FONT);
        float labelX = MathHelper.clamp(x + 4, 0.0F, Math.max(0.0F, screenWidth - labelWidth));
        float labelY = MathHelper.clamp(Math.max(8.0F, y - 4), 0.0F, screenHeight);
        drawHudText(label, labelX, labelY, WHITE, 8.0F, NvgText.Align.LEFT);
    }

    public static void render(NVG nvg, ModuleManager modules) {
        render(nvg, modules, null);
    }

    public static void render(NVG nvg, ModuleManager modules, Runnable cachedInformation) {
        MinecraftClient client = MinecraftClient.getInstance();
        visibleElements.clear();
        if (editorMode) {
            float[] scoreboardBounds = ScoreboardHud.bounds();
            if (scoreboardBounds != null) {
                trackEditorElement(ScoreboardHud.ID, "Scoreboard", scoreboardBounds[0], scoreboardBounds[1],
                    scoreboardBounds[2], scoreboardBounds[3]);
            }
            float[] playerListBounds = PlayerListPosition.bounds();
            if (playerListBounds != null) {
                trackEditorElement(HopliteKillsHud.MODULE_ID, ClientGui.isChinese() ? "击杀统计" : "Hoplite Kills",
                    playerListBounds[0], playerListBounds[1], playerListBounds[2], playerListBounds[3]);
            }
            float[] notificationBounds = AsiaNotificationManager.previewBounds();
            if (notificationBounds != null) {
                trackEditorElement("notification", "Notification", notificationBounds[0], notificationBounds[1],
                    notificationBounds[2], notificationBounds[3]);
            }
            float[] cooldownBounds = CooldownHud.bounds();
            if (cooldownBounds != null) {
                trackEditorElement("coolite", "Coolite", cooldownBounds[0], cooldownBounds[1],
                    cooldownBounds[2], cooldownBounds[3]);
            }
            float[] armorBounds = ArmorStatusHud.editorBounds(client);
            if (armorBounds != null) {
                trackEditorElement(ArmorStatusHud.MODULE_ID, "Armor Status", armorBounds[0], armorBounds[1],
                    armorBounds[2], armorBounds[3]);
            }
            float[] reachBounds = ReachDisplay.editorBounds(client);
            if (reachBounds != null) {
                trackEditorElement(ReachDisplay.MODULE_ID, ClientGui.isChinese() ? "攻击距离显示" : "Reach Display",
                    reachBounds[0], reachBounds[1],                    reachBounds[2], reachBounds[3]);
            }
            for (ItemCounterHud.EditorBounds bounds : ItemCounterHud.editorBounds(client)) {
                trackEditorElement(bounds.id(), bounds.label(), bounds.x(), bounds.y(), bounds.width(), bounds.height());
            }
            visibleElements.add(chatEditorElement(client));
        }
        ClientModule hud = modules.get("hud");
        if (hud == null || !hud.enabled() || client.getDebugHud().shouldShowDebugHud()) return;
        if (client.currentScreen != null && !(client.currentScreen instanceof ChatScreen)
            && !(client.currentScreen instanceof dev.asia.client.ui.AsiaClickGuiScreen)
            && !(client.currentScreen instanceof dev.asia.client.ui.PvpClickGuiScreen)) return;

        float width = client.getWindow().getScaledWidth();
        float height = client.getWindow().getScaledHeight();
        float scale = (float) (hud.number("HUD-Scale", 2.0D) / 2.0D);
        float fontSize = 9.0F * scale;
        float pixelRatio = client.getFramebuffer().textureWidth / width;
        if (hudTextSize != fontSize || hudPixelRatio != pixelRatio) {
            hudTextWidths.clear();
            hudTextSize = fontSize;
            hudPixelRatio = pixelRatio;
        }
        long now = System.currentTimeMillis();
        HudPalette palette = HudPalette.from(hud, now);
        Color accent = palette.color(0);
        textShadowEnabled = hud.setting("Text-Shadow", true);

        boolean watermarkEnabled = bool(hud, "Watermark...", "Enabled", true);
        if (watermarkEnabled) {
            drawWatermark(hud, accent, fontSize * HudScale.get("watermark"), now);
        }
        if (hud.setting("Tab-Gui", true)) {
            renderTabGui(nvg, scale, fontSize, accent, modules);
        }
        if (bool(hud, "Array...", "Enabled", true)) {
            float arrayScale = HudScale.get("array");
            drawArray(nvg, modules, width, height, scale * arrayScale, fontSize * arrayScale, arrayScale, palette, now);
        }
        if (cachedInformation == null) {
            InformationLayer information = prepareInformation(nvg, client, hud, width, height, fontSize, accent);
            information.backgrounds().render(nvg);
            information.drawContents();
        } else {
            cachedInformation.run();
        }
        if (client.currentScreen instanceof ChatScreen) {
            EditorElement compass = findEditorElement("direction");
            if (compass != null) drawResizeHandles(nvg, compass, accent.brighter());
        }
    }

    public static boolean canCacheInformation(MinecraftClient client, ClientModule hud, String sprintText) {
        if (hud == null || !hud.enabled() || !hud.setting(CACHING_SETTING, false) || editorMode
            || client.currentScreen != null || client.getOverlay() != null || client.options.hudHidden
            || client.getDebugHud().shouldShowDebugHud()) return false;
        ClientSetting information = hud.findGroup("Information...");
        // The compass and the rows share one background pass, so preserve it when the compass needs live drawing.
        return information != null && !enabled(information, "Direction")
            && (sprintText != null || enabled(information, "Version") || enabled(information, "TPS")
                || enabled(information, "Speed") || enabled(information, "Cords") || enabled(information, "Potions")
                || enabled(information, "Ping") || enabled(information, "FPS"));
    }

    public static boolean usesVanillaInformationFont(ClientModule hud) {
        return bool(hud, "Information...", "Vanilla-Font", false);
    }

    public static boolean usesClarityPotions(ClientModule hud) {
        return "CLARITY".equals(option(hud, "Potions...", "Mode", "NORMAL"));
    }

    public static boolean hasInformationForegroundPixels(MinecraftClient client, ClientModule hud) {
        if (!usesVanillaInformationFont(hud)) return true;
        ClientSetting potions = hud.findGroup("Potions...");
        return client.player != null && !client.player.getStatusEffects().isEmpty()
            && enabled(potions, "Enabled") && enabled(potions, "Effect Icons");
    }

    public static CachedInformation renderInformationCache(NVG nvg, MinecraftClient client, ClientModule hud) {
        float size = 9.0F * (float) (hud.number("HUD-Scale", 2.0D) / 2.0D);
        float width = client.getWindow().getScaledWidth();
        float height = client.getWindow().getScaledHeight();
        textShadowEnabled = hud.setting("Text-Shadow", true);
        visibleElements.clear();
        try {
            InformationLayer information = prepareInformation(nvg, client, hud, width, height, size, WHITE);
            information.drawContents();
            List<InformationRegion> regions = new ArrayList<>(visibleElements.size());
            for (EditorElement element : visibleElements) {
                float padding = 3.0F;
                regions.add(new InformationRegion(element.x() - padding, element.y() - padding,
                    element.width() + padding * 2.0F, element.height() + padding * 2.0F));
            }
            // Draw shadows and grouped translucent backgrounds on the same framebuffer as the uncached HUD.
            InformationBackgrounds backgrounds = information.backgrounds();
            return new CachedInformation(regions, () -> backgrounds.render(nvg));
        } finally {
            visibleElements.clear();
        }
    }

    private static void drawWatermark(ClientModule hud, Color accent, float size, long now) {
        MinecraftClient client = MinecraftClient.getInstance();
        String mode = option(hud, "Watermark...", "Mode", "COLOR");
        String text = watermarkText(client, hud);
        if (text.isEmpty()) return;
        float[] position = hudPosition("watermark", 1.0F, 1.0F);
        float textWidth = hudTextWidth(text, size);
        float maxWidth = client.getWindow().getScaledWidth();
        if (textWidth > maxWidth && textWidth > 0.0F) {
            size *= maxWidth / textWidth;
            textWidth = AsiaTextRenderer.width(text, size, FONT);
        }
        float topOffset = size - AsiaTextRenderer.ascender(size, FONT);
        float lineHeight = AsiaTextRenderer.lineHeight(size, FONT);
        float[] frame = clampHudPosition(new float[]{position[0], position[1] + topOffset}, textWidth, lineHeight,
            client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight());
        position = new float[]{frame[0], frame[1] - topOffset};
        float x = position[0];
        float baseline = position[1] + size;
        if ("SOLID".equals(mode)) {
            drawHudText(text, x, baseline, accent, size, NvgText.Align.LEFT);
            trackEditorElement("watermark", "Watermark", frame[0], frame[1], textWidth, lineHeight, 0.0F, topOffset);
            return;
        }
        Color firstColor = "WHITE".equals(mode) ? WHITE : accent;
        if ("RAINBOW".equals(mode)) {
            firstColor = Color.getHSBColor((now % 1000L) / 1000.0F, 0.4F, 0.8F);
        }
        if ("BREATH".equals(mode)) {
            float breath = (float) (0.4D + 0.6D * (1.0D - Math.abs(Math.sin(now / 4500.0D * Math.PI * 2.0D))));
            firstColor = new Color(Math.round(accent.getRed() * breath), Math.round(accent.getGreen() * breath), Math.round(accent.getBlue() * breath));
        }
        String first = text.substring(0, 1);
        drawHudText(first, x, baseline, firstColor, size, NvgText.Align.LEFT);
        drawHudText(text.substring(1), x + hudTextWidth(first, size), baseline, WHITE, size, NvgText.Align.LEFT);
        trackEditorElement("watermark", "Watermark", frame[0], frame[1], textWidth, lineHeight, 0.0F, topOffset);
    }

    private static String watermarkText(MinecraftClient client, ClientModule hud) {
        ClientSetting display = hud.findChild("Watermark...", "Display");
        String text = display == null ? "Asid" : display.stringValue();
        if (text.indexOf('%') < 0) return text;
        if (text.contains("%fps%")) text = text.replace("%fps%", String.valueOf(client.getCurrentFps()));
        if (text.contains("%time%")) {
            text = text.replace("%time%", LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a")));
        }
        if (text.contains("%user%")) {
            text = text.replace("%user%", client.getSession() == null ? "" : client.getSession().getUsername());
        }
        if (text.contains("%ping%")) {
            String ping = "";
            if (enabled(hud.findGroup("Information..."), "Ping") && client.player != null && client.getNetworkHandler() != null) {
                var entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
                if (entry != null && entry.getLatency() > 1) ping = entry.getLatency() + "ms";
            }
            text = text.replace("%ping%", ping);
        }
        if (text.contains("%ip%")) {
            text = text.replace("%ip%", client.getCurrentServerEntry() == null ? "" : client.getCurrentServerEntry().address);
        }
        return text;
    }

    private static float hudTextWidth(String text, float size) {
        if (size != hudTextSize) return AsiaTextRenderer.width(text, size, FONT);
        Float cached = hudTextWidths.get(text);
        if (cached != null) return cached;
        float width = AsiaTextRenderer.width(text, size, FONT);
        if (hudTextWidths.size() >= 512) hudTextWidths.clear();
        hudTextWidths.put(text, width);
        return width;
    }

    private static void drawArray(NVG nvg, ModuleManager modules, float width, float height, float scale, float size,
                                  float elementScale, HudPalette palette, long now) {
        List<ClientModule> active = new ArrayList<>();
        ClientModule hud = modules.get("hud");
        String animation = option(hud, "Array...", "Animation", "IN");
        boolean animate = !editorMode && !"OFF".equals(animation);
        for (ClientModule module : modules.all()) {
            if ("hud".equals(module.id()) || "clickgui".equals(module.id())) continue;
            ArrayAnimation state = arrayAnimations.get(module.id());
            if (state == null && module.enabled()) {
                state = new ArrayAnimation(now);
                arrayAnimations.put(module.id(), state);
            }
            if (state != null) {
                state.update(module.enabled(), now, !animate);
                if (!module.enabled() && state.progress <= 0.0F) {
                    arrayAnimations.remove(module.id());
                    continue;
                }
                active.add(module);
            }
        }
        float sortSize = size;
        if ("ABC".equals(option(hud, "Array...", "Sort", "WIDTH"))) {
            active.sort(Comparator.comparing(ClientModule::name, String.CASE_INSENSITIVE_ORDER));
        } else {
            active.sort(Comparator.comparingDouble(module -> -hudTextWidth(module.name(), sortSize)));
        }

        String position = option(hud, "Array...", "Position", "UP");
        String bar = option(hud, "Array...", "Bar", "NONE");
        String mode = option(hud, "Array...", "Mode", "WAVY");
        float spacing = (float) number(hud, "Array...", "Spacing", 0.0D);
        Color background = new Color(1, 1, 1, (int) number(hud, "Array...", "Background", 60.0D));
        Color customColor = color(hud, "Array...", "Color", 0xFF6F247F);
        float maxTextWidth = 0.0F;
        for (ClientModule module : active) maxTextWidth = Math.max(maxTextWidth, hudTextWidth(module.name(), size));
        float padding = 3.0F * elementScale;
        float barWidth = 2.0F * elementScale;
        float outline = elementScale;
        if (maxTextWidth > Math.max(1.0F, width - padding * 2.0F)) {
            size *= Math.max(1.0F, width - padding * 2.0F) / maxTextWidth;
            maxTextWidth = 0.0F;
            for (ClientModule module : active) maxTextWidth = Math.max(maxTextWidth, AsiaTextRenderer.width(module.name(), size, FONT));
        }
        float rowHeight = (11.0F - spacing) * scale;
        float defaultLeft = width - maxTextWidth - padding * 2.0F;
        float animatedHeight = 0.0F;
        for (ClientModule module : active) animatedHeight += arrayAnimations.get(module.id()).progress * rowHeight;
        float defaultTop = "DOWN".equals(position) ? height - animatedHeight : 0.0F;
        float anchorOffsetX = "LEFT".equals(bar) ? -barWidth : 0.0F;
        float anchorOffsetY = outline;
        float editorWidth = maxTextWidth + padding * 2.0F - anchorOffsetX;
        float editorHeight = animatedHeight;
        float[] savedPosition = hudPosition("array", defaultLeft, defaultTop);
        float[] editorPosition = clampHudPosition(
            new float[]{savedPosition[0] + anchorOffsetX, savedPosition[1] + anchorOffsetY},
            editorWidth, editorHeight, width, height);
        float[] groupPosition = {editorPosition[0] - anchorOffsetX, editorPosition[1] - anchorOffsetY};
        float right = groupPosition[0] + maxTextWidth + padding * 2.0F;
        List<ArrayRow> rows = new ArrayList<>(active.size());
        float rowOffset = 0.0F;
        for (int i = 0; i < active.size(); i++) {
            ClientModule module = active.get(i);
            float textWidth = hudTextWidth(module.name(), size);
            float left = right - textWidth - padding * 2.0F;
            float progress = arrayAnimations.get(module.id()).progress;
            if (progress <= 0.0F) continue;
            Color row = arrayColor(module, mode, palette, customColor, i, now);
            float xOffset = animate ? (1.0F - progress) * (textWidth + padding * 2.0F + barWidth) : 0.0F;
            left = Math.min(right, left + xOffset);
            float rowY = groupPosition[1] + ("DOWN".equals(position)
                ? animatedHeight - rowHeight - rowOffset : rowOffset);
            rows.add(new ArrayRow(module, textWidth, left, rowY, xOffset, progress, row));
            rowOffset += progress * rowHeight;
        }
        nvg.pushScissor(groupPosition[0] - barWidth, 0.0F, maxTextWidth + padding * 2.0F + barWidth, height);
        for (ArrayRow row : rows) {
            clipArrayRow(nvg, row, position, rowHeight, width, outline);
            nvg.rect(row.left(), row.rowY() + outline, Math.max(0.0F, right - row.left()), rowHeight, background, 0.0F);
            if ("LEFT".equals(bar)) {
                nvg.rect(row.left() - barWidth, row.rowY() + outline, barWidth, rowHeight, row.color(), 0.0F);
            } else if ("RIGHT".equals(bar)) {
                nvg.rect(right - barWidth, row.rowY() + outline, barWidth, rowHeight, row.color(), 0.0F);
            }
            nvg.popScissor();
        }
        if ("FULL".equals(bar) && !rows.isEmpty()) {
            for (int i = 0; i < rows.size(); i++) {
                ArrayRow row = rows.get(i);
                clipArrayRow(nvg, row, position, rowHeight, width, outline);
                nvg.rect(row.left(), row.rowY() + outline, outline, rowHeight, row.color(), 0.0F);
                nvg.popScissor();
                if (i + 1 < rows.size()) {
                    ArrayRow next = rows.get(i + 1);
                    float connectorX = Math.min(row.left(), next.left());
                    float connectorWidth = Math.abs(row.left() - next.left());
                    float connectorY = row.rowY() + ("DOWN".equals(position)
                        ? (1.0F - row.progress()) * rowHeight + outline : row.progress() * rowHeight + outline);
                    if (connectorWidth > 0.0F) {
                        nvg.rect(connectorX, connectorY, connectorWidth, outline, row.color(), 0.0F);
                    }
                }
            }
            ArrayRow bottom = "DOWN".equals(position) ? rows.getFirst() : rows.getLast();
            float bottomY = bottom.rowY() + ("DOWN".equals(position) ? rowHeight : bottom.progress() * rowHeight) + outline;
            nvg.rect(bottom.left(), bottomY, right - bottom.left(), outline,
                bottom.color(), 0.0F);
        }
        for (ArrayRow row : rows) {
            clipArrayRow(nvg, row, position, rowHeight, width, outline);
            drawRightAlignedHudRow(row.module().name(), row.textWidth(), right - padding + row.xOffset(),
                row.rowY() + outline, rowHeight, row.color(), size);
            nvg.popScissor();
        }
        nvg.popScissor();
        if (!active.isEmpty()) trackEditorElement("array", "Array", editorPosition[0], editorPosition[1],
            editorWidth, editorHeight, anchorOffsetX, anchorOffsetY);
    }

    private static void clipArrayRow(NVG nvg, ArrayRow row, String position, float rowHeight, float width, float outline) {
        float visibleHeight = rowHeight * row.progress();
        float top = row.rowY() + outline + ("DOWN".equals(position) ? rowHeight - visibleHeight : 0.0F);
        nvg.pushScissor(0.0F, top, width, visibleHeight);
    }

    private static InformationLayer prepareInformation(NVG nvg, MinecraftClient client, ClientModule hud, float width,
                                                       float height, float size, Color accent) {
        ClientSetting information = hud.findGroup("Information...");
        InformationBackgrounds backgrounds = new InformationBackgrounds();
        if (information == null) return new InformationLayer(backgrounds, List.of());
        ClientConfig config = AsiaClient.get().config();
        boolean vanillaFont = enabled(information, "Vanilla-Font");
        if (informationVanillaFont != vanillaFont) {
            informationWidths.clear();
            config.informationWidths.clear();
            informationVanillaFont = vanillaFont;
        }
        if (informationConfig != config) {
            informationWidths.clear();
            informationConfig = config;
        }
        List<Runnable> contents = new ArrayList<>();
        boolean chatInputOpen = client.currentScreen instanceof ChatScreen;
        float bottomOffset = chatInputOpen ? 15.0F : 0.0F;
        float rowStep = informationLineHeight(size);
        float leftY = height - 2.0F - bottomOffset;
        if (!chatInputOpen && enabled(information, "Cords") && client.player != null) {
            String cords = String.format(java.util.Locale.ROOT, "%d, %d, %d", (int) client.player.getX(), (int) client.player.getY(), (int) client.player.getZ());
            float itemHeight = drawPositionedItem(backgrounds, contents, "coordinates", "Coordinates", cords, 1.0F, leftY - size, size, WHITE);
            leftY -= Math.max(rowStep, itemHeight);
        }
        if (!chatInputOpen && enabled(information, "Speed") && client.player != null) {
            double speed = client.player.getVelocity().horizontalLength() * 20.0D;
            float itemHeight = drawPositionedItem(backgrounds, contents, "speed", "Speed", String.format(java.util.Locale.ROOT, "%.2f blocks/sec", speed), 1.0F, leftY - size, size, WHITE);
            leftY -= Math.max(rowStep, itemHeight);
        }
        if (!chatInputOpen) {
            String sprintText = SprintHud.text(client, editorMode);
            if (sprintText != null) {
                float itemHeight = drawPositionedItem(backgrounds, contents, Sprint.MODULE_ID, "Sprint",
                    sprintText, 1.0F, leftY - size, size, WHITE);
                leftY -= Math.max(rowStep, itemHeight);
            }
        }
        if (!chatInputOpen && enabled(information, "FPS")
            && (!AsiaNotificationManager.isDynamicIslandEnabled()
                || !MusicController.isMusicIslandEnabled()
                || MusicController.isPlaying())) {
            drawPositionedItem(backgrounds, contents, "fps", "FPS", "FPS: " + client.getCurrentFps(), 1.0F, leftY - size, size, WHITE);
        }

        float rightY = "DOWN".equals(option(hud, "Array...", "Position", "UP")) ? 11.0F : height - bottomOffset;
        if (!chatInputOpen && enabled(information, "Version")) {
            String watermarkName = watermarkText(client, hud).strip();
            if (watermarkName.isEmpty()) watermarkName = "Asid";
            if (!watermarkName.toLowerCase(java.util.Locale.ROOT).endsWith("client")) watermarkName += " Client";
            String version = watermarkName + " Release " + AsiaClient.RELEASE_DATE;
            float itemHeight = drawPositionedItem(backgrounds, contents, "version", "Client Info", version,
                width - informationTextWidth(version, size) - 1.0F, rightY - size, size, WHITE);
            float step = Math.max(rowStep, itemHeight);
            rightY += "DOWN".equals(option(hud, "Array...", "Position", "UP")) ? step : -step;
        }
        if (!chatInputOpen && enabled(information, "Ping") && client.player != null && client.getNetworkHandler() != null) {
            var entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry != null && entry.getLatency() > 0) {
                String ping = "Ping: " + Math.min(entry.getLatency(), 999) + "ms";
                float itemHeight = drawPositionedItem(backgrounds, contents, "ping", "Ping", ping, width - informationTextWidth(ping, size) - 1.0F,
                    rightY - size, size, WHITE);
                float step = Math.max(rowStep, itemHeight);
                rightY += "DOWN".equals(option(hud, "Array...", "Position", "UP")) ? step : -step;
            }
        }
        if (!chatInputOpen && enabled(information, "TPS") && client.world != null && tpsSampleCount > 0) {
            float total = 0.0F;
            for (int i = 0; i < tpsSampleCount; i++) total += tpsSamples[i];
            String tps = String.format(java.util.Locale.ROOT, "TPS: %.1f", total / tpsSampleCount);
            float itemHeight = drawPositionedItem(backgrounds, contents, "tps", "TPS", tps, width - informationTextWidth(tps, size) - 1.0F,
                rightY - size, size, WHITE);
            float step = Math.max(rowStep, itemHeight);
            rightY += "DOWN".equals(option(hud, "Array...", "Position", "UP")) ? step : -step;
        }

        ClientSetting potionOptions = hud.findGroup("Potions...");
        boolean showPotions = !chatInputOpen && enabled(potionOptions, "Enabled") && client.player != null;
        if (showPotions && usesClarityPotions(hud)) {
            prepareClarityPotions(nvg, backgrounds, contents, client, hud, potionOptions, width, height, size, rightY);
        } else if (showPotions) {
            float potionBaseSize = size * HudScale.get("potions");
            clearInformationWidth("potions");
            List<PotionRow> potions = new ArrayList<>();
            for (StatusEffectInstance effect : client.player.getStatusEffects()) {
                String label = effect.getEffectType().value().getName().getString();
                if (effect.getAmplifier() > 0) label += " " + (effect.getAmplifier() + 1);
                label += " - " + effect.getDuration() / 20 / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", effect.getDuration() / 20 % 60);
                potions.add(new PotionRow(label, new Color(effect.getEffectType().value().getColor()),
                    potionTextWidth(label, potionBaseSize), effect));
            }
            if (!potions.isEmpty()) {
                String legacyFirstText = potions.getFirst().text();
                potions.sort(Comparator.comparingDouble(PotionRow::width));
                boolean cjk = potions.stream().anyMatch(potion -> potion.text().codePoints().anyMatch(codePoint -> codePoint >= 0x2E80));
                int potionOpacity = (int) number(hud, "Potions...", "Background", 150.0D);
                boolean potionBackground = potionOpacity > 0;
                boolean potionShadow = enabled(potionOptions, "Shadow");
                boolean effectIcons = enabled(potionOptions, "Effect Icons");
                float padding = potionBackground || potionShadow
                    ? ceilPixel(Math.min(potionBaseSize / 9.0F, Math.min(width, height) * 0.25F)) : 0.0F;
                float horizontalPadding = potionBackground || potionShadow
                    ? ceilPixel(Math.min(padding + potionBaseSize / 9.0F, width * 0.25F)) : 0.0F;
                float availableWidth = Math.max(1.0F, width - horizontalPadding * 2.0F);
                float availableHeight = Math.max(1.0F, height - padding * 2.0F);
                float potionSize = potionBaseSize;
                float maxWidth = potions.getLast().width() + (effectIcons ? potionBaseSize * 1.2F : 0.0F);
                if (maxWidth > availableWidth) potionSize *= availableWidth / maxWidth;
                float lineHeight = ceilPixel(Math.max(potionLineHeight(potionSize, cjk), effectIcons ? potionSize : 0.0F));
                float step = ceilPixel(Math.max(10.0F * potionSize / 9.0F, lineHeight));
                float blockHeight = (potions.size() - 1) * step + lineHeight;
                if (blockHeight > availableHeight) {
                    potionSize *= availableHeight / blockHeight;
                    lineHeight = ceilPixel(Math.max(potionLineHeight(potionSize, cjk), effectIcons ? potionSize : 0.0F));
                    step = ceilPixel(Math.max(10.0F * potionSize / 9.0F, lineHeight));
                    blockHeight = (potions.size() - 1) * step + lineHeight;
                }
                float iconSize = effectIcons ? potionSize : 0.0F;
                float iconSpace = effectIcons ? potionSize * 1.2F : 0.0F;
                maxWidth = potionTextWidth(potions.getLast().text(), potionSize) + iconSpace;
                float topOffset = potionSize - potionAscender(potionSize, cjk);
                boolean down = "DOWN".equals(option(hud, "Array...", "Position", "UP"));
                float defaultX = width - maxWidth - horizontalPadding - 1.0F;
                float defaultY = rightY - potionSize - (down ? 0 : (potions.size() - 1) * step)
                    + (down ? padding : -padding);
                double[] legacyPosition = AsiaClient.get().config().hudPositions.get("potion_0");
                if (legacyPosition != null && legacyPosition.length >= 2) {
                    defaultX = (float) legacyPosition[0] + potionTextWidth(legacyFirstText, potionSize) - maxWidth;
                    defaultY = (float) legacyPosition[1] - (down ? 0 : (potions.size() - 1) * step);
                }
                float[] stored = hudPosition("potions", defaultX, defaultY);
                float frameWidth = ceilPixel(maxWidth + horizontalPadding * 2.0F);
                float frameHeight = ceilPixel(blockHeight + padding * 2.0F);
                float[] frame = clampHudPosition(new float[]{stored[0] - horizontalPadding, stored[1] + topOffset - padding},
                    frameWidth, frameHeight, width, height);
                frame[0] = roundPixel(frame[0]);
                frame[1] = roundPixel(frame[1]);
                float radius = 1.5F * potionBaseSize / 9.0F;
                if (potionShadow) {
                    backgrounds.shadow(frame[0], frame[1], frameWidth, frameHeight,
                        4.0F * potionBaseSize / 9.0F, 0.0F, radius);
                }
                backgrounds.add(frame[0], frame[1], frameWidth, frameHeight, potionOpacity, radius);
                boolean alignRight = frame[0] + frameWidth * 0.5F >= width * 0.5F;
                float textX = alignRight ? frame[0] + frameWidth - horizontalPadding : frame[0] + horizontalPadding;
                float renderSize = potionSize;
                float renderStep = step;
                float renderLineHeight = lineHeight;
                contents.add(() -> {
                    for (int i = 0; i < potions.size(); i++) {
                        PotionRow potion = potions.get(i);
                        float rowY = frame[1] + padding + i * renderStep;
                        if (effectIcons) {
                            float iconX = alignRight
                                ? textX - potionTextWidth(potion.text(), renderSize) - iconSpace : textX;
                            PotionIcons.draw(nvg, potion.effect(), roundPixel(iconX), roundPixel(rowY + (renderLineHeight - iconSize) * 0.5F), iconSize);
                        }
                        float textTop = rowY + (renderLineHeight - potionLineHeight(renderSize, cjk)) * .5F;
                        drawPotionText(potion.text(), textX + (alignRight ? 0.0F : iconSpace), textTop + potionAscender(renderSize, cjk),
                            potion.color(), renderSize, alignRight ? NvgText.Align.RIGHT : NvgText.Align.LEFT);
                    }
                });
                trackEditorElement("potions", "Potions", frame[0], frame[1], frameWidth, frameHeight,
                    -horizontalPadding, topOffset - padding);
            }
        }
        ClientSetting direction = hud.findGroup("Direction...");
        if (direction != null && enabled(direction, "Enabled") && client.player != null) {
            drawCompass(nvg, backgrounds, contents, client.player.getYaw(), (float) number(hud, "Direction...", "Pos-X", 150.0D),
                (float) number(hud, "Direction...", "Pos-Y", 150.0D), width, height, size, accent,
                (int) number(hud, "Direction...", "Background", 180.0D));
        }
        return new InformationLayer(backgrounds, contents);
    }

    private static void prepareClarityPotions(NVG nvg, InformationBackgrounds backgrounds, List<Runnable> contents,
                                               MinecraftClient client, ClientModule hud, ClientSetting potionOptions,
                                               float width, float height, float size, float rightY) {
        Collection<StatusEffectInstance> effects = client.player.getStatusEffects();
        if (effects.isEmpty()) {
            if (!editorMode) return;
            effects = List.of(new StatusEffectInstance(StatusEffects.SPEED, 1200, 1),
                new StatusEffectInstance(StatusEffects.STRENGTH, 200, 4));
        }
        clearInformationWidth("potions");
        boolean showIcons = enabled(potionOptions, "Effect Icons");
        float rowHeight = 20.0F;
        float iconSize = 18.0F;
        float padding = 2.0F;
        List<ClarityPotionRow> rows = new ArrayList<>(effects.size());
        float maxWidth = 0.0F;
        for (StatusEffectInstance effect : effects) {
            int ticks = effect.getDuration();
            int seconds = ticks / 20;
            String timer = ticks < 0 ? "∞" : clarityTimer(seconds);
            String level = showIcons ? clarityLevel(effect.getAmplifier() + 1) : "";
            Color color = ticks < 0 || seconds > 30 ? WHITE : seconds > 10 ? CLARITY_WARNING : CLARITY_CRITICAL;
            float iconColumnWidth = showIcons ? Math.max(iconSize, client.textRenderer.getWidth(level)) + padding : 0.0F;
            float rowWidth = padding * 2.0F + iconColumnWidth + client.textRenderer.getWidth(timer);
            rows.add(new ClarityPotionRow(effect, timer, level, color, rowWidth, iconColumnWidth));
            maxWidth = Math.max(maxWidth, rowWidth);
        }
        rows.sort(Comparator.comparingInt((ClarityPotionRow row) -> row.effect().getDuration()).reversed());
        float baseHeight = rows.size() * rowHeight + (rows.getLast().level().isEmpty() ? 0.0F : padding);
        float scale = Math.min(size / 9.0F * HudScale.get("potions"), Math.min(width / maxWidth, height / baseHeight));
        float frameWidth = maxWidth * scale;
        float frameHeight = baseHeight * scale;
        float offset = padding * scale;
        boolean down = "DOWN".equals(option(hud, "Array...", "Position", "UP"));
        float defaultX = width - frameWidth - 1.0F + offset;
        float defaultY = (down ? rightY : rightY - frameHeight) + offset;
        double[] legacyPosition = AsiaClient.get().config().hudPositions.get("potion_0");
        if (legacyPosition != null && legacyPosition.length >= 2) {
            defaultX = (float) legacyPosition[0];
            defaultY = (float) legacyPosition[1] - (down ? 0.0F : (rows.size() - 1) * rowHeight * scale);
        }
        float[] stored = hudPosition("potions", defaultX, defaultY);
        float[] frame = clampHudPosition(new float[]{stored[0] - offset, stored[1] - offset},
            frameWidth, frameHeight, width, height);
        float x = roundPixel(frame[0]);
        float y = roundPixel(frame[1]);
        int opacity = (int) number(hud, "Potions...", "Background", 150.0D);
        if (enabled(potionOptions, "Shadow")) {
            backgrounds.shadow(x, y, frameWidth, rows.size() * rowHeight * scale, 4.0F * scale, 0.0F, 0.0F);
        }
        for (int i = 0; i < rows.size(); i++) {
            backgrounds.addSeparate(x, y + i * rowHeight * scale, rows.get(i).width() * scale, rowHeight * scale, opacity);
        }
        float fontSize = 9.0F * scale;
        contents.add(() -> {
            for (int i = 0; i < rows.size(); i++) {
                ClarityPotionRow row = rows.get(i);
                float top = y + i * rowHeight * scale;
                float contentX = x + offset;
                VanillaHudTextRenderer.draw(row.timer(), contentX + row.iconColumnWidth() * scale, top + 7.0F * scale,
                    row.color(), fontSize, NvgText.Align.LEFT, textShadowEnabled);
                if (showIcons) {
                    float iconCenter = contentX + (row.iconColumnWidth() - padding) * scale * 0.5F;
                    PotionIcons.draw(nvg, row.effect(), iconCenter - iconSize * scale * 0.5F, top + offset, iconSize * scale);
                    VanillaHudTextRenderer.draw(row.level(), iconCenter, top + 12.0F * scale,
                        row.color(), fontSize, NvgText.Align.CENTER, textShadowEnabled);
                }
            }
        });
        trackEditorElement("potions", "Potions", x, y, frameWidth, frameHeight, -offset, -offset);
    }

    private static String clarityTimer(int seconds) {
        int hours = seconds / 3600;
        int minutes = seconds / 60 % 60;
        return hours > 0 ? String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds % 60)
            : String.format(Locale.ROOT, "%02d:%02d", minutes, seconds % 60);
    }

    private static String clarityLevel(int level) {
        if (level <= 1) return "";
        if (level > 3999) return Integer.toString(level);
        StringBuilder numeral = new StringBuilder();
        for (int i = 0; i < ROMAN_VALUES.length; i++) {
            while (level >= ROMAN_VALUES[i]) {
                level -= ROMAN_VALUES[i];
                numeral.append(ROMAN_DIGITS[i]);
            }
        }
        return numeral.toString();
    }

    private static void drawCompass(NVG nvg, InformationBackgrounds backgrounds, List<Runnable> contents,
                                   float yaw, float x, float y, float width, float height, float size,
                                   Color accent, int backgroundOpacity) {
        float scale = HudScale.get("direction");
        float fontSize = size * scale;
        float compassWidth = Math.min(150.0F * scale, width);
        float compassHeight = Math.min(20.0F * scale, height);
        float halfWidth = compassWidth * 0.5F;
        x = MathHelper.clamp(x, halfWidth, Math.max(halfWidth, width - halfWidth));
        y = MathHelper.clamp(y, 0.0F, Math.max(0.0F, height - compassHeight));
        backgrounds.add(x - halfWidth, y, compassWidth, compassHeight, backgroundOpacity, 0.0F);
        float centerX = x;
        float topY = y;
        contents.add(() -> {
            nvg.pushScissor(centerX - halfWidth, topY, compassWidth, compassHeight);
            String[] directions = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
            for (int i = 0; i < directions.length; i++) {
                float angle = i * 45.0F;
                float offset = MathHelper.wrapDegrees(angle - yaw) / 360.0F * 500.0F * scale;
                if (Math.abs(offset) < halfWidth) {
                    float alpha = Math.max(0.0F, 1.0F - Math.abs(offset) / Math.max(1.0F, halfWidth));
                    Color color = new Color(1.0F, 1.0F, 1.0F, alpha);
                    if (informationVanillaFont) {
                        VanillaHudTextRenderer.draw(directions[i], centerX + offset,
                            topY + (compassHeight - informationLineHeight(fontSize)) * .5F, color, fontSize,
                            NvgText.Align.CENTER, textShadowEnabled, centerX - halfWidth, topY, compassWidth, compassHeight);
                    } else {
                        drawHudCentered(directions[i], centerX + offset, topY + compassHeight * 0.5F,
                            color, fontSize, NvgText.Align.CENTER);
                    }
                }
            }
            nvg.popScissor();
            nvg.rect(centerX - scale, topY, Math.min(2.0F * scale, compassWidth), Math.min(6.0F * scale, compassHeight),
                accent, 0.0F);
        });
        trackEditorElement("direction", "Direction", x - halfWidth, y, compassWidth, compassHeight, -halfWidth, 0.0F);
    }

    private static float drawPositionedItem(InformationBackgrounds backgrounds, List<Runnable> contents,
                                            String id, String label, String text, float defaultX, float defaultY,
                                            float size, Color color) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientModule hud = AsiaClient.get().modules().get("hud");
        float baseSize = size;
        size *= HudScale.get(id);
        defaultY += baseSize - size;
        String group = switch (id) {
            case "coordinates" -> "Cords...";
            case "speed" -> "Speed...";
            case "fps" -> "FPS...";
            case Sprint.MODULE_ID -> Sprint.HUD_GROUP;
            case "version" -> "Version...";
            case "ping" -> "Ping...";
            case "tps" -> "TPS...";
            default -> "";
        };
        int opacity = (int) number(hud, group, "Background", 0.0D);
        float padding = opacity > 0 ? size / 9.0F : 0.0F;
        if (opacity <= 0) clearInformationWidth(id);
        float textWidth = informationTextWidth(text, size);
        float maxWidth = Math.max(1.0F, client.getWindow().getScaledWidth() - padding * 2.0F);
        InformationWidth reserved = opacity > 0
            ? reserveInformationWidth(id, id.equals("version") ? text : "", textWidth, size / 9.0F) : null;
        float contentWidth = Math.min(maxWidth, reserved == null ? textWidth : reserved.contentWidth() * size / 9.0F);
        float anchorWidth = reserved == null ? textWidth : reserved.anchorWidth() * size / 9.0F;
        float topOffset = informationVanillaFont ? 0 : size - AsiaTextRenderer.ascender(size, FONT);
        float lineHeight = informationLineHeight(size);
        if (id.equals("version") || id.equals("ping") || id.equals("tps")) {
            defaultX = client.getWindow().getScaledWidth() - anchorWidth - 1.0F;
        }
        float[] storedPosition = hudPosition(id, defaultX, defaultY);
        boolean alignRight = reserved != null
            && storedPosition[0] + anchorWidth * 0.5F >= client.getWindow().getScaledWidth() * 0.5F;
        float anchorOffsetX = alignRight ? anchorWidth - contentWidth - padding : -padding;
        float frameWidth = contentWidth + padding * 2.0F;
        float frameHeight = lineHeight + padding * 2.0F;
        float[] frame = clampHudPosition(new float[]{storedPosition[0] + anchorOffsetX, storedPosition[1] + topOffset - padding}, frameWidth, frameHeight,
            client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight());
        backgrounds.add(frame[0], frame[1], frameWidth, frameHeight, opacity, 0.0F);
        float textX = alignRight ? frame[0] + frameWidth - padding : frame[0] + padding;
        float renderSize = textWidth > contentWidth && textWidth > 0.0F ? size * contentWidth / textWidth : size;
        contents.add(() -> {
            NvgText.Align align = alignRight ? NvgText.Align.RIGHT : NvgText.Align.LEFT;
            if (informationVanillaFont) {
                VanillaHudTextRenderer.draw(text, textX,
                    frame[1] + padding + (lineHeight - informationLineHeight(renderSize)) * .5F,
                    color, renderSize, align, textShadowEnabled);
            } else {
                drawHudRow(text, textX, frame[1] + padding, lineHeight, color, renderSize, align);
            }
        });
        trackEditorElement(id, label, frame[0], frame[1], frameWidth, frameHeight, anchorOffsetX, topOffset - padding);
        return frameHeight;
    }

    private static InformationWidth reserveInformationWidth(String id, String contentKey, float textWidth, float scale) {
        float requiredWidth = textWidth / scale;
        float desiredWidth = (float) Math.ceil(requiredWidth + 2.0F);
        InformationWidth previous = informationWidths.get(id);
        if (previous == null) {
            float contentWidth = desiredWidth;
            float anchorWidth = requiredWidth;
            double[] saved = AsiaClient.get().config().informationWidths.get(id);
            if (saved != null && saved.length >= 2 && Float.isFinite((float) saved[0])
                && Float.isFinite((float) saved[1]) && saved[0] >= 0 && saved[1] >= 0
                && (saved.length < 3 ? !informationVanillaFont : saved[2] == (informationVanillaFont ? 1 : 0))) {
                contentWidth = Math.max(contentWidth, (float) saved[0]);
                if (desiredWidth <= contentWidth - 2.0F) contentWidth = desiredWidth;
                anchorWidth = (float) saved[1];
            }
            previous = new InformationWidth(contentWidth, anchorWidth, contentKey);
            storeInformationWidth(id, previous);
        } else if (!previous.contentKey().equals(contentKey) || requiredWidth > previous.contentWidth()
            || desiredWidth <= previous.contentWidth() - 2.0F) {
            previous = new InformationWidth(desiredWidth, previous.anchorWidth(), contentKey);
            storeInformationWidth(id, previous);
        }
        return previous;
    }

    private static void storeInformationWidth(String id, InformationWidth width) {
        informationWidths.put(id, width);
        AsiaClient.get().config().informationWidths.put(id,
            new double[]{width.contentWidth(), width.anchorWidth(), informationVanillaFont ? 1 : 0});
    }

    private static void clearInformationWidth(String id) {
        informationWidths.remove(id);
        AsiaClient.get().config().informationWidths.remove(id);
    }

    private static float[] hudPosition(String id, float defaultX, float defaultY) {
        double[] stored = AsiaClient.get().config().hudPositions.get(id);
        return stored == null || stored.length < 2
            ? new float[]{defaultX, defaultY}
            : new float[]{(float) stored[0], (float) stored[1]};
    }

    private static float[] clampHudPosition(float[] position, float elementWidth, float elementHeight,
                                            float screenWidth, float screenHeight) {
        return new float[]{MathHelper.clamp(position[0], 0.0F, Math.max(0.0F, screenWidth - elementWidth)),
            MathHelper.clamp(position[1], 0.0F, Math.max(0.0F, screenHeight - elementHeight))};
    }

    private static void trackEditorElement(String id, String label, float x, float y, float width, float height) {
        trackEditorElement(id, label, x, y, width, height, 0.0F, 0.0F);
    }

    private static void trackEditorElement(String id, String label, float x, float y, float width, float height,
                                           float anchorOffsetX, float anchorOffsetY) {
        visibleElements.add(new EditorElement(id, label, x, y, width, height, anchorOffsetX, anchorOffsetY));
    }

    private static EditorElement findEditorElement(String id) {
        for (EditorElement element : visibleElements) {
            if (element.id().equals(id)) return element;
        }
        return null;
    }

    private static float snapAxis(EditorElement moving, float position, float crossPosition, float extent, boolean horizontal) {
        float size = horizontal ? moving.width() : moving.height();
        float crossSize = horizontal ? moving.height() : moving.width();
        float max = Math.max(0.0F, extent - size);
        float bestFlushSnap = position;
        float bestFlushDistance = 10.0F;
        float bestAlignedSnap = position;
        float bestAlignedDistance = 5.0F;
        for (EditorElement candidate : visibleElements) {
            if (candidate.id().equals(moving.id())) continue;
            float peerPosition = horizontal ? candidate.x() : candidate.y();
            float peerSize = horizontal ? candidate.width() : candidate.height();
            float peerCrossPosition = horizontal ? candidate.y() : candidate.x();
            float peerCrossSize = horizontal ? candidate.height() : candidate.width();
            if (!overlapWithTolerance(crossPosition, crossSize, peerCrossPosition, peerCrossSize, 4.0F)) continue;

            float[] aligned = {peerPosition, peerPosition + (peerSize - size) * 0.5F, peerPosition + peerSize - size};
            for (float snap : aligned) {
                if (snap < 0.0F || snap > max) continue;
                float distance = Math.abs(position - snap);
                if (distance < bestAlignedDistance) {
                    bestAlignedSnap = snap;
                    bestAlignedDistance = distance;
                }
            }

            float[] flush = {peerPosition + peerSize, peerPosition - size};
            for (float snap : flush) {
                if (snap < 0.0F || snap > max) continue;
                float distance = Math.abs(position - snap);
                if (distance < bestFlushDistance) {
                    bestFlushSnap = snap;
                    bestFlushDistance = distance;
                }
            }
        }
        if (bestFlushDistance < 10.0F) return bestFlushSnap;
        if (bestAlignedDistance < 5.0F) return bestAlignedSnap;

        if (position <= 6.0F) return 0.0F;
        if (max - position <= 6.0F) return max;
        if (Math.abs(extent * 0.5F - (position + size * 0.5F)) <= 5.0F) return (extent - size) * 0.5F;
        return switch (moving.id()) {
            case "version", "tps", "speed", "coordinates", "potions", "ping", "fps", "direction" -> position;
            default -> Math.max(0.0F, Math.min(max, Math.round(position / 10.0F) * 10.0F));
        };
    }

    private static boolean overlapWithTolerance(float first, float firstSize, float second, float secondSize, float tolerance) {
        return first <= second + secondSize + tolerance && first + firstSize + tolerance >= second;
    }

    private static void drawHudText(String text, float x, float y, Color color, float size, NvgText.Align align) {
        if (text == null || text.isEmpty()) return;
        if (textShadowEnabled) {
            AsiaTextRenderer.draw(text, x + 0.45F, y + 0.45F, TEXT_SHADOW, size, FONT, align, false);
        }
        AsiaTextRenderer.draw(text, x, y, color, size, FONT, align, false);
    }

    private static void drawPotionText(String text, float x, float y, Color color, float size, NvgText.Align align) {
        if (informationVanillaFont) {
            VanillaHudTextRenderer.draw(text, x, y - size, color, size, align, textShadowEnabled);
            return;
        }
        if (textShadowEnabled) {
            PotionTextRenderer.draw(text, x + 0.45F, y + 0.45F, new Color(0, 0, 0, 72), size, align);
        }
        PotionTextRenderer.draw(text, x, y, color, size, align);
    }

    private static float informationTextWidth(String text, float size) {
        return informationVanillaFont ? VanillaHudTextRenderer.width(text, size) : AsiaTextRenderer.width(text, size, FONT);
    }

    private static float informationLineHeight(float size) {
        return informationVanillaFont ? VanillaHudTextRenderer.lineHeight(size) : AsiaTextRenderer.lineHeight(size, FONT);
    }

    private static float potionTextWidth(String text, float size) {
        return informationVanillaFont ? VanillaHudTextRenderer.width(text, size) : PotionTextRenderer.width(text, size);
    }

    private static float potionLineHeight(float size, boolean cjk) {
        return informationVanillaFont ? VanillaHudTextRenderer.lineHeight(size) : PotionTextRenderer.metrics(size, cjk).lineHeight();
    }

    private static float potionAscender(float size, boolean cjk) {
        return informationVanillaFont ? size : PotionTextRenderer.metrics(size, cjk).ascender();
    }

    private static float roundPixel(float value) {
        var window = MinecraftClient.getInstance().getWindow();
        float scale = window.getFramebufferWidth() / (float) window.getScaledWidth();
        return Math.round(value * scale) / scale;
    }

    private static float ceilPixel(float value) {
        var window = MinecraftClient.getInstance().getWindow();
        float scale = window.getFramebufferWidth() / (float) window.getScaledWidth();
        return (float) Math.ceil(value * scale) / scale;
    }

    private static void drawHudRow(String text, float x, float rowY, float rowHeight, Color color, float size, NvgText.Align align) {
        if (text == null || text.isEmpty()) return;
        float centerY = rowY + rowHeight * 0.5F;
        if (textShadowEnabled) {
            AsiaTextRenderer.drawCentered(text, x + 0.45F, centerY + 0.45F, TEXT_SHADOW, size, FONT, align, false);
        }
        AsiaTextRenderer.drawCentered(text, x, centerY, color, size, FONT, align, false);
    }

    private static void drawRightAlignedHudRow(String text, float textWidth, float right, float rowY, float rowHeight,
                                                Color color, float size) {
        if (text.isEmpty()) return;
        if (text.indexOf('\u00a7') >= 0) {
            drawHudRow(text, right, rowY, rowHeight, color, size, NvgText.Align.RIGHT);
            return;
        }
        float centerY = rowY + rowHeight * 0.5F;
        if (textShadowEnabled) {
            AsiaTextRenderer.drawCentered(text, right + 0.45F - textWidth, centerY + 0.45F,
                TEXT_SHADOW, size, FONT, NvgText.Align.LEFT, false);
        }
        AsiaTextRenderer.drawCentered(text, right - textWidth, centerY, color, size, FONT, NvgText.Align.LEFT, false);
    }

    private static void drawHudCentered(String text, float x, float centerY, Color color, float size, NvgText.Align align) {
        if (textShadowEnabled) {
            AsiaTextRenderer.drawCentered(text, x + 0.45F, centerY + 0.45F, new Color(0, 0, 0, 72), size, FONT, align, false);
        }
        AsiaTextRenderer.drawCentered(text, x, centerY, color, size, FONT, align, false);
    }

    private static boolean bool(ClientModule module, String group, String name, boolean fallback) {
        if (module == null) return fallback;
        ClientSetting setting = module.findChild(group, name);
        return setting == null ? fallback : setting.enabled();
    }

    private static boolean enabled(ClientSetting group, String name) {
        if (group == null) return false;
        for (ClientSetting setting : group.children()) {
            if (setting.name().equals(name)) return setting.enabled();
            if (setting.type() == ClientSetting.Type.GROUP && setting.name().equals(name + "...")) {
                return enabled(setting, "Enabled");
            }
        }
        return false;
    }

    private static double number(ClientModule module, String group, String name, double fallback) {
        ClientSetting setting = module.findChild(group, name);
        return setting == null ? fallback : setting.number();
    }

    private static Color color(ClientModule module, String group, String name, int fallback) {
        ClientSetting setting = module.findChild(group, name);
        return new Color(setting == null ? fallback : setting.color(), true);
    }

    private static String option(ClientModule module, String group, String name, String fallback) {
        ClientSetting setting = module.findChild(group, name);
        return setting == null ? fallback : setting.option();
    }

    private static Color arrayColor(ClientModule module, String mode, HudPalette palette, Color customColor, int index, long now) {
        if ("CATEGORY".equals(mode)) return new Color(module.category().color(), true);
        if ("STATIC".equals(mode)) return customColor;
        if ("WAVY".equals(mode)) return pulseColor(customColor, now);
        if ("RAINBOW".equals(mode)) return Color.getHSBColor((now % 6000L) / 6000.0F, 0.75F, 1.0F);
        if ("RAINBOW_2".equals(mode)) return Color.getHSBColor((index * 0.12F + (now % 4000L) / 4000.0F) % 1.0F, 1.0F, 1.0F);
        if ("TRANS".equals(mode)) return new Color[]{new Color(85, 205, 252), WHITE, new Color(247, 168, 184)}[index % 3];
        return palette.color("HUD_PALETTE".equals(mode) ? index : 0);
    }

    private static Color pulseColor(Color base, long now) {
        double phase = (now % 4500L) / 4500.0D * Math.PI * 2.0D;
        float factor = (float) (0.4D + 0.6D * (1.0D - Math.abs(Math.sin(phase) * 0.6D)));
        return new Color(Math.round(base.getRed() * factor), Math.round(base.getGreen() * factor),
            Math.round(base.getBlue() * factor), base.getAlpha());
    }
}
