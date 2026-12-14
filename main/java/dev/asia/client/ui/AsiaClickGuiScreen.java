package dev.asia.client.ui;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.github.noamm9.nvgrenderer.nvg.Font;
import com.github.noamm9.nvgrenderer.nvg.NVG;
import dev.asia.client.AsiaClient;
import dev.asia.client.armorstatus.ArmorStatusHud;
import dev.asia.client.attackindicator.AttackIndicatorRenderer;
import dev.asia.client.attackindicator.AttackIndicatorSettings;
import dev.asia.client.betterchat.BetterChat;
import dev.asia.client.reachdisplay.ReachDisplay;
import dev.asia.client.blockhighlight.BlockHighlightSettings;
import dev.asia.client.config.ClientConfig;
import dev.asia.client.crosshair.CrosshairSettings;
import dev.asia.client.hud.AsiaHud;
import dev.asia.client.hud.PlayerListPosition;
import dev.asia.client.itemcounter.ItemCounterHud;
import dev.asia.client.itemscale.ArtifactDropScale;
import dev.asia.client.itemscale.DropItemScale;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;
import dev.asia.client.render.AsiaTextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.nanovg.NanoVG;

import java.awt.Color;
import java.awt.Desktop;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class AsiaClickGuiScreen extends Screen {
    private static final int PANEL_WIDTH = 107;
    private static final int HEADER_HEIGHT = 17;
    private static final int ROW_HEIGHT = 15;
    private static final int SETTING_HEIGHT = 10;
    private static final int COLOR_PICKER_HEIGHT = 55;
    private static final int COLOR_SQUARE_X = 1;
    private static final int COLOR_SQUARE_Y = 3;
    private static final int COLOR_SQUARE_WIDTH = 68;
    private static final int COLOR_SQUARE_HEIGHT = 34;
    private static final int COLOR_HUE_X = 72;
    private static final int COLOR_HUE_Y = 3;
    private static final int COLOR_HUE_WIDTH = 7;
    private static final int COLOR_HUE_HEIGHT = 34;
    private static final int COLOR_PREVIEW_X = 83;
    private static final int COLOR_PREVIEW_WIDTH = 12;
    private static final int COLOR_PREVIEW_HEIGHT = 34;
    private static final int COLOR_ALPHA_X = 1;
    private static final int COLOR_ALPHA_Y = 41;
    private static final int COLOR_ALPHA_WIDTH = 94;
    private static final int COLOR_ALPHA_HEIGHT = 8;
    private static final int PANEL_STEP = 125;
    private static final float PANEL_LAYOUT_WIDTH = (ModuleCategory.values().length - 1) * PANEL_STEP + PANEL_WIDTH + 6;
    private static final int FOOTER_WIDTH = 107;
    private static final int FOOTER_HEADER = 17;
    private static final int FOOTER_ROW = 15;
    private static final int HUD_EDIT_WIDTH = 75;
    private static final int HUD_EDIT_HEIGHT = 19;
    private static final List<String> CHAT_ACTIONS = List.of("move chat...", "reset chat settings");
    private static final Font LATO_FONT = new Font("assets/asia/font/lato_bold.ttf");
    private static final Path PROFILE_DIRECTORY = ClientConfig.profileDirectory();
    private final Screen parentScreen;
    private final HitboxGuiSettings hitboxSettings = new HitboxGuiSettings(AsiaClient.get().modules().get("hitbox"));

    private final Map<ModuleCategory, PanelState> panels = new EnumMap<>(ModuleCategory.class);
    private final Set<String> collapsedSettings = new HashSet<>();
    private final Set<ClientSetting> expandedBlockHighlightGroups = new HashSet<>();
    private final Set<String> expandedColorPickers = new HashSet<>();
    private ClientSetting hoveredSetting;
    private ClientSetting draggedSetting;
    private ClientSetting draggedColor;
    private ColorPickerControl draggedColorControl;
    private ClientSetting focusedString;
    private ClientModule bindingModule;
    private int draggedSettingX;
    private int draggedColorX;
    private int draggedColorY;
    private boolean deferDragSave;
    private PanelState draggedPanel;
    private FooterPanel configsPanel = new FooterPanel("configs");
    private FooterPanel draggedFooter;
    private float footerDragOffsetX;
    private float footerDragOffsetY;
    private boolean hudEditEnabled;
    private String draggedHudId;
    private float hudDragOffsetX;
    private float hudDragOffsetY;
    private List<Path> profileFiles = List.of();
    private float dragOffsetX;
    private float dragOffsetY;

    public AsiaClickGuiScreen() {
        this(null);
    }

    public AsiaClickGuiScreen(Screen parentScreen) {
        super(Text.literal("Asid Client"));
        this.parentScreen = parentScreen;
        for (ModuleCategory category : ModuleCategory.values()) {
            panels.put(category, new PanelState(category));
        }
        restorePanelPositions();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        if (hudEditEnabled) {
            AsiaHud.renderEditorChatPreview(context, false);
            ArmorStatusHud.renderEditor(context);
            AttackIndicatorRenderer.renderEditor(context);
            ReachDisplay.renderEditor(context);
            PlayerListPosition.renderPreview(context);
        }
    }

    public boolean isModuleExpanded(String id) {
        return panels.values().stream().anyMatch(panel -> panel.selectedModule != null
            && panel.selectedModule.id().equals(id));
    }

    public void renderNanoVg(NVG nvg, int mouseX, int mouseY) {
        hoveredSetting = null;
        if (hudEditEnabled) {
            renderHudEditButton(nvg, mouseX, mouseY);
            AsiaHud.renderEditor(nvg);
            if (draggedHudId != null) {
                float[] position = AsiaHud.editorPosition(draggedHudId);
                float[] size = AsiaHud.editorSize(draggedHudId);
                AsiaHud.renderEditorRulers(nvg, position[0], position[1], size[0], size[1], width, height);
            }
            if (AsiaHud.hasItemCounterEditorElements()) {
                float hintRight = width - HUD_EDIT_WIDTH - 9;
                String hint = "Scroll over an item to resize";
                if (AsiaTextRenderer.width(hint, 8.5F, LATO_FONT) < hintRight - 3) {
                    AsiaTextRenderer.drawRow(hint, hintRight, 3, HUD_EDIT_HEIGHT, Color.WHITE,
                        8.5F, LATO_FONT, NvgText.Align.RIGHT, true);
                }
            }
            return;
        }
        float scale = guiScale();
        int scaledMouseX = (int) (mouseX / scale);
        int scaledMouseY = (int) (mouseY / scale);
        nvg.push();
        int overlayAlpha = "TRANSPARENT".equals(guiOption("Mode", "DEFAULT")) ? 0 : 140;
        nvg.rect(0, 0, width, height, new Color(1, 1, 1, overlayAlpha), 0.0F);
        NanoVG.nvgScale(nvg.getVg(), scale, scale);

        List<PanelState> renderOrder = new ArrayList<>(panels.values());
        if (draggedPanel != null && renderOrder.remove(draggedPanel)) renderOrder.add(draggedPanel);
        for (PanelState panel : renderOrder) {
            renderPanel(nvg, panel, scaledMouseX, scaledMouseY);
            renderPanelText(nvg, panel);
        }
        nvg.pop();

        initializeFooterPanel(configsPanel, "configs", width, height);
        renderFooterPanel(nvg, configsPanel, mouseX, mouseY);
        renderHudEditButton(nvg, mouseX, mouseY);
        renderFooterTooltip();
    }

    private void renderHudEditButton(NVG nvg, int mouseX, int mouseY) {
        int x = width - HUD_EDIT_WIDTH - 3;
        int y = 3;
        boolean hovered = inside(mouseX, mouseY, x, y, HUD_EDIT_WIDTH, HUD_EDIT_HEIGHT);
        Color accent = new Color(75, 225, 192);
        Color border = hudEditEnabled ? accent : hovered ? new Color(112, 78, 124) : new Color(64, 64, 64);
        Color fill = hudEditEnabled ? new Color(30, 62, 55) : hovered ? new Color(43, 38, 46) : new Color(29, 29, 29);
        nvg.rect(x, y, HUD_EDIT_WIDTH, HUD_EDIT_HEIGHT, border, 2.0F);
        nvg.rect(x + 1, y + 1, HUD_EDIT_WIDTH - 2, HUD_EDIT_HEIGHT - 2, fill, 1.0F);
        Color icon = hudEditEnabled ? accent : new Color(216, 202, 224);
        float centerX = x + 12;
        float centerY = y + HUD_EDIT_HEIGHT * 0.5F;
        if (hudEditEnabled) {
            nvg.line(centerX - 4, centerY, centerX - 1, centerY + 3, 1.4F, icon);
            nvg.line(centerX - 1, centerY + 3, centerX + 5, centerY - 3, 1.4F, icon);
        } else {
            nvg.line(centerX - 5, centerY, centerX + 5, centerY, 1.0F, icon);
            nvg.line(centerX, centerY - 5, centerX, centerY + 5, 1.0F, icon);
            for (int direction : new int[]{-1, 1}) {
                nvg.line(centerX + direction * 5, centerY, centerX + direction * 3, centerY - 2, 1.0F, icon);
                nvg.line(centerX + direction * 5, centerY, centerX + direction * 3, centerY + 2, 1.0F, icon);
                nvg.line(centerX, centerY + direction * 5, centerX - 2, centerY + direction * 3, 1.0F, icon);
                nvg.line(centerX, centerY + direction * 5, centerX + 2, centerY + direction * 3, 1.0F, icon);
            }
        }
        rowText(hudEditEnabled ? "done" : "move hud", x + 24, y, HUD_EDIT_HEIGHT, 8.5F, NvgText.Align.LEFT);
    }

    private void renderPanel(NVG nvg, PanelState panel, int mouseX, int mouseY) {
        int x = Math.round(panel.x);
        int y = Math.round(panel.y);
        int height = panelHeight(panel);
        Color color = argb(guiSetting("Category-Colors", true) ? panel.category.color() : 0xFF6F247F);

        nvg.rect(x - 1, y - 1, PANEL_WIDTH + 2, height + 2, color, 0.0F);
        nvg.rect(x, y, PANEL_WIDTH, height, new Color(26, 26, 26), 0.0F);
        nvg.rect(x + 2, y + HEADER_HEIGHT, PANEL_WIDTH - 4, height - HEADER_HEIGHT - 2, new Color(37, 37, 37), 0.0F);
        nvg.image(
            panel.expanded ? "assets/asia/textures/client/icon/eye_open.png" : "assets/asia/textures/client/icon/eye_close.png",
            x + PANEL_WIDTH - 21,
            y + 4,
            8,
            8,
            0.0F
        );
        nvg.image(
            "assets/asia/textures/client/categories/" + panel.category.icon() + ".png",
            x + PANEL_WIDTH - 11,
            y + 4,
            8,
            8,
            0.0F
        );

        if (!panel.expanded) {
            return;
        }

        nvg.pushScissor(x, y + HEADER_HEIGHT, PANEL_WIDTH, height - HEADER_HEIGHT);
        boolean contentHovered = inside(mouseX, mouseY, x, y + HEADER_HEIGHT, PANEL_WIDTH, height - HEADER_HEIGHT);
        int rowY = y + HEADER_HEIGHT - panel.scrollOffset;
        for (ClientModule module : AsiaClient.get().modules().byCategory(panel.category)) {
            boolean blockHighlight = BlockHighlightSettings.MODULE_ID.equals(module.id());
            boolean selected = panel.selectedModule == module;
            boolean hovered = contentHovered && inside(mouseX, mouseY, x + 2, rowY, PANEL_WIDTH - 4, ROW_HEIGHT);
            if ((module.enabled() && !module.id().equals("music")) || (selected && !blockHighlight)) {
                nvg.rect(x + 2, rowY, PANEL_WIDTH - 4, ROW_HEIGHT, color, 0.0F);
            } else if (hovered || selected) {
                nvg.rect(x + 2, rowY, PANEL_WIDTH - 4, ROW_HEIGHT, new Color(52, 52, 52), 0.0F);
            }
            rowY += ROW_HEIGHT;

            if (selected) {
                if (BetterChat.MODULE_ID.equals(module.id())) {
                    for (int action = 0; action < CHAT_ACTIONS.size(); action++) {
                        boolean hoveredAction = contentHovered && inside(mouseX, mouseY,
                            x + 4, rowY, PANEL_WIDTH - 8, SETTING_HEIGHT);
                        nvg.rect(x + 4, rowY, PANEL_WIDTH - 8, SETTING_HEIGHT,
                            hoveredAction ? new Color(52, 52, 52) : new Color(31, 31, 31), 0.0F);
                        rowY += SETTING_HEIGHT;
                    }
                }
                if (hasItemPicker(module)) {
                    boolean pickerHovered = contentHovered && inside(mouseX, mouseY, x + 4, rowY, PANEL_WIDTH - 8, SETTING_HEIGHT);
                    nvg.rect(x + 4, rowY, PANEL_WIDTH - 8, SETTING_HEIGHT,
                        pickerHovered ? new Color(52, 52, 52) : new Color(31, 31, 31), 0.0F);
                    rowY += SETTING_HEIGHT;
                }
                for (SettingEntry entry : settingEntries(module)) {
                    if (blockHighlight && (rowY + entry.height() <= y + HEADER_HEIGHT || rowY >= y + height)) {
                        rowY += entry.height();
                        continue;
                    }
                    ClientSetting setting = entry.setting();
                    if (entry.colorPicker()) {
                        if (contentHovered && inside(mouseX, mouseY, x + 4, rowY, PANEL_WIDTH - 8, entry.height())) {
                            hoveredSetting = setting;
                        }
                        drawColorPicker(nvg, setting, x + 4, rowY);
                        rowY += entry.height();
                        continue;
                    }
                    boolean settingHovered = contentHovered && inside(mouseX, mouseY, x + 4, rowY, PANEL_WIDTH - 8, SETTING_HEIGHT);
                    if (settingHovered) {
                        hoveredSetting = setting;
                    }
                    if (entry.group()) {
                        if (settingHovered || (!module.id().equals("hitbox") && !isGroupCollapsed(module, setting))) {
                            nvg.rect(x + 4, rowY, PANEL_WIDTH - 8, SETTING_HEIGHT,
                                settingHovered ? new Color(52, 52, 52) : new Color(31, 31, 31), 0.0F);
                        }
                    } else if (setting.type() == ClientSetting.Type.BOOLEAN && setting.enabled()) {
                        nvg.rect(x + 4, rowY, PANEL_WIDTH - 8, SETTING_HEIGHT, color, 0.0F);
                    } else if (setting.type() == ClientSetting.Type.NUMBER) {
                        if (settingHovered) {
                            nvg.rect(x + 4, rowY, PANEL_WIDTH - 8, SETTING_HEIGHT, new Color(52, 52, 52), 0.0F);
                        }
                        float progress = numberProgress(setting);
                        if (progress > 0.0F) {
                            nvg.rect(x + 4, rowY, (PANEL_WIDTH - 8) * progress, SETTING_HEIGHT, color, 0.0F);
                        }
                    } else if (setting.type() == ClientSetting.Type.COLOR) {
                        if (settingHovered) {
                            nvg.rect(x + 4, rowY, PANEL_WIDTH - 8, SETTING_HEIGHT, new Color(52, 52, 52), 0.0F);
                        }
                        drawColorSwatch(nvg, setting.color(), x + PANEL_WIDTH - 18, rowY + 2, 10, 6);
                    } else if (settingHovered) {
                        nvg.rect(x + 4, rowY, PANEL_WIDTH - 8, SETTING_HEIGHT, new Color(52, 52, 52), 0.0F);
                    }
                    rowY += entry.height();
                }
            }
        }
        nvg.popScissor();
    }

    private void renderPanelText(NVG nvg, PanelState panel) {
            int x = Math.round(panel.x);
            int y = Math.round(panel.y);
            int panelHeight = panelHeight(panel);
            nvg.pushScissor(x, y, PANEL_WIDTH, panelHeight);
            rowText(panel.category.title().toLowerCase(), x + 4, y, HEADER_HEIGHT, 9.0F, NvgText.Align.LEFT);

            if (!panel.expanded) {
                nvg.popScissor();
                return;
            }

            nvg.pushScissor(x, y + HEADER_HEIGHT, PANEL_WIDTH, panelHeight - HEADER_HEIGHT);
            int rowY = y + HEADER_HEIGHT - panel.scrollOffset;
            for (ClientModule module : AsiaClient.get().modules().byCategory(panel.category)) {
                boolean leftAlign = guiSetting("Left-Align", true);
                String label = module.id().equals("music") ? "open music" : module.name().toLowerCase();
                if (bindingModule == module) label = "press key/mouse...";
                rowText(label, leftAlign ? x + 5 : x + PANEL_WIDTH - 5, rowY, ROW_HEIGHT,
                    9.0F, leftAlign ? NvgText.Align.LEFT : NvgText.Align.RIGHT);
                if (bindingModule != module && module.keybind() != -1) {
                    String keyName = moduleKeybindName(module.keybind());
                    float available = PANEL_WIDTH - 14 - AsiaTextRenderer.width(label, 9.0F, LATO_FONT);
                    if (AsiaTextRenderer.width(keyName, 7.0F, LATO_FONT) <= available) {
                        rowText(keyName, leftAlign ? x + PANEL_WIDTH - 5 : x + 5, rowY, ROW_HEIGHT, 7.0F,
                            leftAlign ? NvgText.Align.RIGHT : NvgText.Align.LEFT);
                    }
                }
                rowY += ROW_HEIGHT;
                if (panel.selectedModule != module) {
                    continue;
                }

                if (BetterChat.MODULE_ID.equals(module.id())) {
                    for (String action : CHAT_ACTIONS) {
                        rowText(action, x + 7, rowY, SETTING_HEIGHT, 8.0F, NvgText.Align.LEFT);
                        rowY += SETTING_HEIGHT;
                    }
                }
                if (hasItemPicker(module)) {
                    String pickerLabel = ArtifactDropScale.MODULE_ID.equals(module.id()) ? "choose artifacts..." : "choose items...";
                    rowText(pickerLabel, x + 7, rowY, SETTING_HEIGHT, 8.0F, NvgText.Align.LEFT);
                    rowY += SETTING_HEIGHT;
                }
                boolean blockHighlight = BlockHighlightSettings.MODULE_ID.equals(module.id());
                boolean hitbox = module.id().equals("hitbox");
                for (SettingEntry entry : settingEntries(module)) {
                    ClientSetting setting = entry.setting();
                    if (entry.colorPicker()
                        || (blockHighlight && (rowY + entry.height() <= y + HEADER_HEIGHT || rowY >= y + panelHeight))) {
                        rowY += entry.height();
                        continue;
                    }
                    if (entry.group()) {
                        if (hitbox) {
                            rowText(hitboxSettings.name(setting, false).toLowerCase(Locale.ROOT), x + 7, rowY,
                                SETTING_HEIGHT, 8.0F, NvgText.Align.LEFT);
                            rowText(">", x + PANEL_WIDTH - 7, rowY, SETTING_HEIGHT, 8.0F, NvgText.Align.RIGHT);
                        } else {
                            String marker = isGroupCollapsed(module, setting) ? "+ " : "- ";
                            rowText(marker + setting.name(), x + entry.depth() * 4 + 7, rowY,
                                SETTING_HEIGHT, 8.0F, NvgText.Align.LEFT);
                        }
                    } else {
                        float settingX = x + 7 + entry.depth() * 4;
                        String settingName = hitbox ? hitboxSettings.name(setting, false).toLowerCase(Locale.ROOT)
                            : setting.name().toLowerCase();
                        float textSize = 8.0F;
                        if ((hitbox || blockHighlight || BetterChat.MODULE_ID.equals(module.id())) && setting.type() == ClientSetting.Type.ENUM) {
                            float textWidth = AsiaTextRenderer.width(settingName, textSize, LATO_FONT)
                                + AsiaTextRenderer.width(displayOption(setting), textSize, LATO_FONT);
                            float available = x + PANEL_WIDTH - 7 - settingX - 4;
                            if (textWidth > available) textSize *= available / textWidth;
                        }
                        rowText(settingName, settingX, rowY, SETTING_HEIGHT, textSize, NvgText.Align.LEFT);
                        if (setting.type() == ClientSetting.Type.NUMBER) {
                            String value = displayNumber(module, setting, blockHighlight);
                            rowText(value, x + PANEL_WIDTH - 7, rowY, SETTING_HEIGHT, 8.0F, NvgText.Align.RIGHT);
                        } else if (setting.type() == ClientSetting.Type.ENUM) {
                            rowText(displayOption(setting), x + PANEL_WIDTH - 7, rowY, SETTING_HEIGHT, textSize, NvgText.Align.RIGHT);
                        } else if (setting.type() == ClientSetting.Type.STRING) {
                            String value = setting.stringValue() + (setting == focusedString ? "|" : "");
                            rowText(fitText(value, 42.0F), x + PANEL_WIDTH - 7, rowY, SETTING_HEIGHT, 7.5F, NvgText.Align.RIGHT);
                        }
                    }
                    rowY += entry.height();
                }
            }
            nvg.popScissor();
            nvg.popScissor();
    }

    private void renderFooterTooltip() {
        if (hoveredSetting != null) {
            AsiaTextRenderer.drawRow(
                hitboxSettings.name(hoveredSetting, false) + ": " + hoveredSetting.description(),
                3.0F,
                height - 15,
                15,
                Color.WHITE,
                9.0F,
                LATO_FONT,
                NvgText.Align.LEFT,
                true
            );
        }
    }

    private void initializeFooterPanel(FooterPanel panel, String key, float screenWidth, float screenHeight) {
        if (!panel.initialized) {
            double[] saved = AsiaClient.get().config().panelPositions.get(key);
            boolean hasPosition = hasSavedPosition(saved);
            panel.x = hasPosition ? (float) saved[0] : screenWidth - FOOTER_WIDTH;
            panel.y = hasPosition ? (float) saved[1] : screenHeight - 18.0F;
            panel.initialized = true;
            if (panel == configsPanel) refreshProfiles();
        }
        clampFooterPanel(panel);
    }

    private void renderFooterPanel(NVG nvg, FooterPanel panel, int mouseX, int mouseY) {
        int x = Math.round(panel.x);
        int y = Math.round(panel.y);
        List<String> rows = visibleFooterRows(panel);
        int listHeight = panel.expanded ? rows.size() * FOOTER_ROW : 0;
        Color accent = new Color(128, 128, 128);
        nvg.rect(x - 1, y - listHeight - 1, FOOTER_WIDTH + 2, listHeight + FOOTER_HEADER + 2, accent, 0.0F);
        nvg.rect(x, y - listHeight, FOOTER_WIDTH, listHeight + FOOTER_HEADER, new Color(26, 26, 26), 0.0F);
        if (listHeight > 0) nvg.rect(x + 2, y - listHeight + 2, FOOTER_WIDTH - 4, listHeight, new Color(37, 37, 37), 0.0F);
        nvg.rect(x, y, FOOTER_WIDTH, FOOTER_HEADER,
            inside(mouseX, mouseY, x, y, FOOTER_WIDTH, FOOTER_HEADER) ? new Color(42, 42, 42) : new Color(26, 26, 26), 0.0F);

        if (inside(mouseX, mouseY, x + 41, y, 32, FOOTER_HEADER)) {
            nvg.rect(x + 41, y + 2, 32, FOOTER_HEADER - 4, new Color(48, 48, 48), 0.0F);
        }
        rowText("save", x + 57, y, FOOTER_HEADER, 7.5F, NvgText.Align.CENTER);
        nvg.image("assets/asia/textures/client/icon/options.png", x + 77, y + 2, 12, 12, 0.0F);
        nvg.image("assets/asia/textures/client/icon/folder.png", x + 94, y + 4, 8, 8, 0.0F);
        rowText(panel.title, x + 4, y, FOOTER_HEADER, 9.0F, NvgText.Align.LEFT);

        if (panel.expanded) {
            for (int i = 0; i < rows.size(); i++) {
                int rowY = y - (i + 1) * FOOTER_ROW;
                if (inside(mouseX, mouseY, x + 2, rowY, FOOTER_WIDTH - 4, FOOTER_ROW)) {
                    nvg.rect(x + 2, rowY, FOOTER_WIDTH - 4, FOOTER_ROW, new Color(48, 48, 48), 0.0F);
                }
                PvpSidebarFont.drawRow(rows.get(i), x + 4, rowY, FOOTER_ROW, Color.WHITE,
                    8.0F, NvgText.Align.LEFT, true, false);
                if (panel == configsPanel && i == 0) {
                    String date = configModifiedDate(profileFiles.get(i));
                    rowText(date, x + FOOTER_WIDTH - 4, rowY, FOOTER_ROW, 7.0F, NvgText.Align.RIGHT);
                }
            }
        }
    }

    private List<String> footerRows(FooterPanel panel) {
        if (!panel.expanded) return List.of();
        return profileFiles.stream().map(PvpSidebarPages::profileName).toList();
    }

    private List<String> visibleFooterRows(FooterPanel panel) {
        List<String> rows = footerRows(panel);
        int limit = Math.max(0, Math.min(rows.size(), ((int) height - FOOTER_HEADER) / FOOTER_ROW));
        return rows.subList(0, limit);
    }

    private boolean handleFooterClick(int button, int mouseX, int mouseY) {
        for (FooterPanel panel : List.of(configsPanel)) {
            int x = Math.round(panel.x);
            int y = Math.round(panel.y);
            if (inside(mouseX, mouseY, x, y, FOOTER_WIDTH, FOOTER_HEADER)) {
                if (button == 0 && panel == configsPanel && inside(mouseX, mouseY, x + 41, y, 32, FOOTER_HEADER)) {
                    saveProfile();
                    return true;
                }
                if (button == 0 && panel == configsPanel && inside(mouseX, mouseY, x + 75, y, 16, FOOTER_HEADER)) {
                    openFolder(PROFILE_DIRECTORY);
                    return true;
                }
                if (button == 0 && panel == configsPanel && inside(mouseX, mouseY, x + 92, y, 13, FOOTER_HEADER)) {
                    openFolder(PROFILE_DIRECTORY);
                    return true;
                }
                if (button == 1) {
                    panel.expanded = !panel.expanded;
                    if (panel == configsPanel && panel.expanded) refreshProfiles();
                    clampFooterPanel(panel);
                    return true;
                }
                if (button == 0) {
                    draggedFooter = panel;
                    footerDragOffsetX = mouseX - panel.x;
                    footerDragOffsetY = mouseY - panel.y;
                    return true;
                }
            }

            if (panel.expanded) {
                List<String> rows = visibleFooterRows(panel);
                int listHeight = rows.size() * FOOTER_ROW;
                if (button == 0 && inside(mouseX, mouseY, x + 2, y - listHeight, FOOTER_WIDTH - 4, listHeight)) {
                    int index = Math.min(rows.size() - 1, Math.max(0, (y - 1 - mouseY) / FOOTER_ROW));
                    if (index >= 0 && index < profileFiles.size()) {
                        loadProfile(profileFiles.get(index));
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void saveProfile() {
        if (PvpSidebarPages.saveProfile()) {
            refreshProfiles();
            configsPanel.expanded = true;
            clampFooterPanel(configsPanel);
        }
    }

    private void loadProfile(Path profile) {
        if (!AsiaClient.get().reloadConfig(profile)) return;
        if (ClientGui.isPvp()) {
            client.setScreen(ClientGui.create(parentScreen));
            return;
        }
        restorePanelPositions();
        configsPanel.initialized = false;
        initializeFooterPanel(configsPanel, "configs", width, height);
    }

    private void clampFooterPanel(FooterPanel panel) {
        int rowCount = panel.expanded ? visibleFooterRows(panel).size() : 0;
        float maxX = Math.max(0.0F, width - FOOTER_WIDTH);
        float maxY = Math.max(FOOTER_HEADER, height - FOOTER_HEADER);
        float minY = Math.min(maxY, rowCount * FOOTER_ROW + FOOTER_HEADER);
        panel.x = Math.max(0.0F, Math.min(maxX, panel.x));
        panel.y = Math.max(minY, Math.min(maxY, panel.y));
    }

    private void saveFooterPanelPosition(FooterPanel panel) {
        AsiaClient.get().config().panelPositions.put("configs", new double[]{panel.x, panel.y});
    }

    private String configModifiedDate(Path path) {
        try {
            return java.time.format.DateTimeFormatter.ofPattern("MM/dd/yyyy")
                .withZone(java.time.ZoneId.systemDefault())
                .format(Files.getLastModifiedTime(path).toInstant());
        } catch (IOException exception) {
            return "";
        }
    }

    private void refreshProfiles() {
        profileFiles = PvpSidebarPages.profiles();
    }

    private static void openFolder(Path folder) {
        try {
            Files.createDirectories(folder);
        } catch (IOException exception) {
            AsiaClient.LOGGER.warn("Could not create folder {}", folder, exception);
            return;
        }
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(folder.toFile());
                return;
            }
        } catch (IOException | UnsupportedOperationException exception) {
            AsiaClient.LOGGER.debug("Desktop open failed for {}; trying platform opener", folder, exception);
        }
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows")) {
            try {
                new ProcessBuilder("explorer.exe", folder.toAbsolutePath().toString()).start();
                return;
            } catch (IOException exception) {
                AsiaClient.LOGGER.warn("Could not open folder {}", folder, exception);
            }
        }
        AsiaClient.LOGGER.warn("No supported folder opener is available for {}", folder);
    }

    private static void rowText(String value, float x, float rowY, float rowHeight, float size, NvgText.Align align) {
        AsiaTextRenderer.drawRow(value, x, rowY, rowHeight, Color.WHITE, size, LATO_FONT, align, false);
    }

    private int panelHeight(PanelState panel) {
        int contentHeight = panelContentHeight(panel);
        int availableHeight = Math.max(HEADER_HEIGHT + ROW_HEIGHT,
            (int) (height / guiScale() - panel.y - 3));
        int visibleHeight = Math.min(contentHeight, availableHeight);
        panel.scrollOffset = Math.max(0, Math.min(panel.scrollOffset, contentHeight - visibleHeight));
        return visibleHeight;
    }

    private int panelContentHeight(PanelState panel) {
        if (!panel.expanded) {
            return HEADER_HEIGHT;
        }
        int height = HEADER_HEIGHT;
        for (ClientModule module : AsiaClient.get().modules().byCategory(panel.category)) {
            height += ROW_HEIGHT;
            if (module == panel.selectedModule) {
                if (hasItemPicker(module)) height += SETTING_HEIGHT;
                if (BetterChat.MODULE_ID.equals(module.id())) height += CHAT_ACTIONS.size() * SETTING_HEIGHT;
                height += settingEntries(module).stream().mapToInt(SettingEntry::height).sum();
            }
        }
        return height + 2;
    }

    private static boolean hasItemPicker(ClientModule module) {
        return ItemCounterHud.MODULE_ID.equals(module.id()) || DropItemScale.MODULE_ID.equals(module.id())
            || ArtifactDropScale.MODULE_ID.equals(module.id());
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        focusedString = null;
        float scale = guiScale();
        int screenMouseX = (int) click.x();
        int screenMouseY = (int) click.y();
        int mouseX = (int) (screenMouseX / scale);
        int mouseY = (int) (screenMouseY / scale);

        if (bindingModule != null) {
            int keybind = ClientModule.mouseKeybind(click.button());
            if (keybind != -1) AsiaClient.get().setModuleKeybind(bindingModule, keybind);
            bindingModule = null;
            return true;
        }

        initializeFooterPanel(configsPanel, "configs", width, height);
        if (click.button() == 0 && inside(screenMouseX, screenMouseY,
            width - HUD_EDIT_WIDTH - 3, 3, HUD_EDIT_WIDTH, HUD_EDIT_HEIGHT)) {
            setHudEditing(!hudEditEnabled);
            return true;
        }
        if (hudEditEnabled) {
            if (click.button() == 0) {
                if (AsiaHud.beginEditorResize((float) click.x(), (float) click.y())) return true;
                draggedHudId = AsiaHud.editorHit(screenMouseX, screenMouseY);
                if (draggedHudId != null) {
                    float[] offset = AsiaHud.editorOffset(draggedHudId, screenMouseX, screenMouseY);
                    hudDragOffsetX = offset[0];
                    hudDragOffsetY = offset[1];
                }
            }
            return true;
        }
        if (handleFooterClick(click.button(), screenMouseX, screenMouseY)) return true;

        for (PanelState panel : panels.values()) {
            int x = Math.round(panel.x);
            int y = Math.round(panel.y);
            if (inside(mouseX, mouseY, x + PANEL_WIDTH - 23, y + 3, 10, 11) && click.button() == 0) {
                panel.expanded = !panel.expanded;
                if (!panel.expanded) {
                    panel.selectedModule = null;
                }
                return true;
            }
            if (inside(mouseX, mouseY, x, y, PANEL_WIDTH - 24, HEADER_HEIGHT) && click.button() == 0) {
                draggedPanel = panel;
                dragOffsetX = mouseX - panel.x;
                dragOffsetY = mouseY - panel.y;
                return true;
            }
            if (inside(mouseX, mouseY, x, y, PANEL_WIDTH, HEADER_HEIGHT) && click.button() == 1) {
                panel.expanded = !panel.expanded;
                if (!panel.expanded) {
                    panel.selectedModule = null;
                }
                return true;
            }

            if (panel.expanded && inside(mouseX, mouseY, x, y + HEADER_HEIGHT, PANEL_WIDTH, panelHeight(panel) - HEADER_HEIGHT)) {
                int rowY = y + HEADER_HEIGHT - panel.scrollOffset;
                for (ClientModule module : AsiaClient.get().modules().byCategory(panel.category)) {
                    if (inside(mouseX, mouseY, x + 2, rowY, PANEL_WIDTH - 4, ROW_HEIGHT)) {
                        if (click.button() == 0) {
                            module.toggle();
                            AsiaClient.get().saveConfig();
                        } else if (click.button() == 1 && module.id().equals("hit_color")) {
                            client.setScreen(new HitColorScreen(this));
                        } else if (click.button() == 1 && module.id().equals(CrosshairSettings.MODULE_ID)) {
                            client.setScreen(new CrosshairScreen(this));
                        } else if (click.button() == 1 && module.id().equals(AttackIndicatorSettings.MODULE_ID)) {
                            client.setScreen(new AttackIndicatorScreen(this));
                        } else if (click.button() == 1 && module.id().equals("hitbox")) {
                            if (panel.selectedModule == module) client.setScreen(new HitboxScreen(this));
                            else panel.selectedModule = module;
                        } else if (click.button() == 1 && module.id().equals("waypoint")) {
                            client.setScreen(new WaypointScreen(this));
                        } else if (click.button() == 1 && (hasItemPicker(module) || !module.settings().isEmpty())) {
                            panel.selectedModule = panel.selectedModule == module ? null : module;
                        } else if (click.button() == 2) {
                            focusedString = null;
                            bindingModule = module;
                        }
                        return true;
                    }
                    rowY += ROW_HEIGHT;
                    if (panel.selectedModule == module) {
                        if (BetterChat.MODULE_ID.equals(module.id())) {
                            for (int action = 0; action < CHAT_ACTIONS.size(); action++) {
                                if (inside(mouseX, mouseY, x + 4, rowY, PANEL_WIDTH - 8, SETTING_HEIGHT)) {
                                    if (click.button() == 0) {
                                        if (action == 0) setHudEditing(true);
                                        else BetterChat.reset();
                                    }
                                    return true;
                                }
                                rowY += SETTING_HEIGHT;
                            }
                        }
                        if (hasItemPicker(module)) {
                            if (inside(mouseX, mouseY, x + 4, rowY, PANEL_WIDTH - 8, SETTING_HEIGHT)) {
                                if (click.button() == 0) {
                                    client.setScreen(switch (module.id()) {
                                        case ArtifactDropScale.MODULE_ID -> ArtifactDropScale.picker(this);
                                        case DropItemScale.MODULE_ID -> DropItemScale.picker(this);
                                        default -> ItemCounterHud.picker(this);
                                    });
                                }
                                return true;
                            }
                            rowY += SETTING_HEIGHT;
                        }
                        for (SettingEntry entry : settingEntries(module)) {
                            ClientSetting setting = entry.setting();
                            if (inside(mouseX, mouseY, x + 4, rowY, PANEL_WIDTH - 8, entry.height())) {
                                if (click.button() == 0) {
                                    if (entry.colorPicker()) {
                                        ColorPickerControl control = colorPickerControlAt(
                                            mouseX, mouseY, x + 4, rowY
                                        );
                                        if (control != null) {
                                            draggedColor = setting;
                                            draggedColorControl = control;
                                            draggedColorX = x + 4;
                                            draggedColorY = rowY;
                                            updateColorFromMouse(setting, control, mouseX, mouseY, draggedColorX, draggedColorY);
                                        }
                                    } else if (entry.group()) {
                                        if (module.id().equals("hitbox")) {
                                            client.setScreen(new HitboxScreen(this));
                                            return true;
                                        }
                                        toggleGroup(module, setting);
                                    } else {
                                        switch (setting.type()) {
                                            case BOOLEAN -> setting.toggle();
                                            case ACTION -> setting.runAction();
                                            case ENUM -> setting.cycleOption();
                                            case NUMBER -> {
                                                updateNumberSetting(setting, mouseX, x + 4, PANEL_WIDTH - 8);
                                                draggedSetting = setting;
                                                draggedSettingX = x + 4;
                                            }
                                            case STRING -> focusedString = setting;
                                            case COLOR -> toggleColorPicker(module, setting);
                                            case GROUP -> {
                                            }
                                        }
                                    }
                                    if ((BlockHighlightSettings.MODULE_ID.equals(module.id())
                                        || ItemCounterHud.MODULE_ID.equals(module.id()))
                                        && (draggedSetting == setting || draggedColor == setting)) {
                                        deferDragSave = true;
                                    } else {
                                        AsiaClient.get().saveConfig();
                                    }
                                    if (module.id().equals("clickgui") && setting.name().equals("Interface") && ClientGui.isPvp()) {
                                        client.setScreen(ClientGui.create(parentScreen));
                                    }
                                }
                                return true;
                            }
                            rowY += entry.height();
                        }
                    }
                }
            }
        }

        return super.mouseClicked(click, doubled);
    }

    private void setHudEditing(boolean editing) {
        if (!editing) AsiaHud.finishEditorResize();
        hudEditEnabled = editing;
        AsiaHud.setEditorMode(editing);
        draggedHudId = null;
        if (!editing) AsiaHud.saveEditorPosition();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (hudEditEnabled) {
            return draggedHudId == null && !AsiaHud.isEditorResizing()
                && AsiaHud.resizeEditorItem((float) mouseX, (float) mouseY, verticalAmount);
        }
        if (draggedColor != null || draggedSetting != null) return false;
        float scale = guiScale();
        for (PanelState panel : panels.values()) {
            int visibleHeight = panelHeight(panel);
            if (panel.expanded && inside((int) (mouseX / scale), (int) (mouseY / scale),
                Math.round(panel.x), Math.round(panel.y), PANEL_WIDTH, visibleHeight)) {
                int maximum = panelContentHeight(panel) - visibleHeight;
                panel.scrollOffset = Math.max(0, Math.min(maximum, panel.scrollOffset - (int) (verticalAmount * 20)));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (hudEditEnabled && click.button() == 0
            && AsiaHud.resizeEditorElement((float) click.x(), (float) click.y(), width, height)) return true;
        int rawMouseX = (int) click.x();
        int rawMouseY = (int) click.y();
        if (draggedHudId != null) {
            float nextX = rawMouseX - hudDragOffsetX;
            float nextY = rawMouseY - hudDragOffsetY;
            float[] snapped = AsiaHud.snapEditorPosition(draggedHudId, nextX, nextY, width, height);
            AsiaHud.setEditorPosition(draggedHudId, snapped[0], snapped[1], width, height);
            return true;
        }
        if (draggedFooter != null) {
            draggedFooter.x = rawMouseX - footerDragOffsetX;
            draggedFooter.y = rawMouseY - footerDragOffsetY;
            clampFooterPanel(draggedFooter);
            return true;
        }
        float scale = guiScale();
        int mouseX = (int) (click.x() / scale);
        int mouseY = (int) (click.y() / scale);
        if (draggedColor != null && draggedColorControl != null) {
            updateColorFromMouse(draggedColor, draggedColorControl, mouseX, mouseY, draggedColorX, draggedColorY);
            if (!deferDragSave) AsiaClient.get().saveConfig();
            return true;
        }
        if (draggedSetting != null) {
            updateNumberSetting(draggedSetting, mouseX, draggedSettingX, PANEL_WIDTH - 8);
            if (!deferDragSave) AsiaClient.get().saveConfig();
            return true;
        }
        if (draggedPanel != null) {
            draggedPanel.x = mouseX - dragOffsetX;
            draggedPanel.y = mouseY - dragOffsetY;
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (hudEditEnabled && click.button() == 0 && AsiaHud.finishEditorResize()) return true;
        if (draggedHudId != null) {
            AsiaHud.saveEditorPosition();
            draggedHudId = null;
            return true;
        }
        if (draggedFooter != null) {
            saveFooterPanelPosition(draggedFooter);
            AsiaClient.get().saveConfig();
            draggedFooter = null;
            return true;
        }
        if (draggedColor != null || draggedSetting != null) {
            draggedColor = null;
            draggedColorControl = null;
            draggedSetting = null;
            if (deferDragSave) {
                deferDragSave = false;
                AsiaClient.get().saveConfig();
            }
            return true;
        }
        if (draggedPanel != null) {
            AsiaClient asia = AsiaClient.get();
            asia.config().panelPositions.put(panelPositionKey(draggedPanel.category), new double[]{draggedPanel.x, draggedPanel.y});
            asia.saveConfig();
            draggedPanel = null;
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (bindingModule != null) {
            if (input.key() != GLFW.GLFW_KEY_ESCAPE) {
                AsiaClient.get().setModuleKeybind(bindingModule,
                    input.key() == GLFW.GLFW_KEY_BACKSPACE || input.key() == GLFW.GLFW_KEY_DELETE ? -1 : input.key());
            }
            bindingModule = null;
            return true;
        }
        if (focusedString != null) {
            if (input.key() == GLFW.GLFW_KEY_ENTER || input.key() == GLFW.GLFW_KEY_ESCAPE) {
                focusedString = null;
                AsiaClient.get().saveConfig();
                return true;
            }
            if (input.key() == GLFW.GLFW_KEY_BACKSPACE) {
                String value = focusedString.stringValue();
                if (!value.isEmpty()) {
                    int end = value.offsetByCodePoints(value.length(), -1);
                    focusedString.setStringValue(value.substring(0, end));
                }
                return true;
            }
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE || input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    private static String moduleKeybindName(int keybind) {
        return ClientGui.keyName(keybind);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (focusedString != null) {
            int codePoint = input.codepoint();
            if (!Character.isISOControl(codePoint) && focusedString.stringValue().length() < 128) {
                focusedString.setStringValue(focusedString.stringValue() + new String(Character.toChars(codePoint)));
            }
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public void close() {
        setHudEditing(false);
        client.setScreen(parentScreen);
    }

    @Override
    public void removed() {
        if (hudEditEnabled) setHudEditing(false);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static Color argb(int value) {
        return new Color(value >> 16 & 0xFF, value >> 8 & 0xFF, value & 0xFF, value >>> 24);
    }

    private List<SettingEntry> settingEntries(ClientModule module) {
        List<SettingEntry> entries = new ArrayList<>();
        List<ClientSetting> settings = switch (module.id()) {
            case "hitbox" -> hitboxSettings.classic();
            case ReachDisplay.MODULE_ID -> ReachDisplay.menuSettings();
            default -> module.settings();
        };
        appendSettingEntries(module, settings, 0, entries);
        return entries;
    }

    private void appendSettingEntries(ClientModule module, List<ClientSetting> settings, int depth, List<SettingEntry> result) {
        for (ClientSetting setting : settings) {
            if (module.id().equals("clickgui") && (setting.name().equals("Language") || setting.name().equals("Scale"))) {
                continue;
            }
            if (module.id().equals("hud") && setting == module.findChild("Array...", "Color") && !arrayColorEnabled(module)) {
                continue;
            }
            boolean group = setting.type() == ClientSetting.Type.GROUP;
            result.add(new SettingEntry(setting, group, false, depth, SETTING_HEIGHT));
            if (group && !module.id().equals("hitbox") && !isGroupCollapsed(module, setting)) {
                List<ClientSetting> children = ReachDisplay.MODULE_ID.equals(module.id())
                    ? ReachDisplay.visibleGroupSettings(setting) : setting.children();
                appendSettingEntries(module, children, depth + 1, result);
            } else if (setting.type() == ClientSetting.Type.COLOR && isColorPickerExpanded(module, setting)) {
                result.add(new SettingEntry(setting, false, true, depth + 1, COLOR_PICKER_HEIGHT));
            }
        }
    }

    private boolean arrayColorEnabled(ClientModule module) {
        ClientSetting mode = module.findChild("Array...", "Mode");
        return mode != null && ("STATIC".equals(mode.option()) || "WAVY".equals(mode.option()));
    }

    private boolean isGroupCollapsed(ClientModule module, ClientSetting group) {
        if (BlockHighlightSettings.MODULE_ID.equals(module.id())) {
            return !expandedBlockHighlightGroups.contains(group);
        }
        String key = settingKey(module, group);
        if (isInformationGroup(key)) {
            return !Boolean.TRUE.equals(AsiaClient.get().config().guiExpandedGroups.get(key));
        }
        return collapsedSettings.contains(key);
    }

    private void toggleGroup(ClientModule module, ClientSetting group) {
        if (BlockHighlightSettings.MODULE_ID.equals(module.id())) {
            if (!expandedBlockHighlightGroups.add(group)) expandedBlockHighlightGroups.remove(group);
            return;
        }
        String key = settingKey(module, group);
        if (isInformationGroup(key)) {
            AsiaClient.get().config().guiExpandedGroups.put(key, isGroupCollapsed(module, group));
        } else if (!collapsedSettings.add(key)) {
            collapsedSettings.remove(key);
        }
    }

    private static boolean isInformationGroup(String key) {
        return key.equals("hud.Information...") || key.startsWith("hud.Information.../");
    }

    private boolean isColorPickerExpanded(ClientModule module, ClientSetting setting) {
        return expandedColorPickers.contains(settingKey(module, setting));
    }

    private void toggleColorPicker(ClientModule module, ClientSetting setting) {
        String key = settingKey(module, setting);
        if (!expandedColorPickers.add(key)) expandedColorPickers.remove(key);
    }

    private static String settingKey(ClientModule module, ClientSetting setting) {
        return module.id() + "." + settingPath(module.settings(), setting, "");
    }

    private static String settingPath(List<ClientSetting> settings, ClientSetting target, String prefix) {
        for (ClientSetting setting : settings) {
            String path = prefix + setting.name();
            if (setting == target) return path;
            String child = settingPath(setting.children(), target, path + "/");
            if (child != null) return child;
        }
        return null;
    }

    private static void drawColorSwatch(NVG nvg, int argb, int x, int y, int width, int height) {
        nvg.rect(x, y, width, height, new Color(32, 32, 32), 0.0F);
        nvg.rect(x + 1, y + 1, width - 2, height - 2, new Color(argb, true), 0.0F);
        drawOutline(nvg, x, y, width, height, new Color(220, 220, 220, 180));
    }

    private static void drawColorPicker(NVG nvg, ClientSetting setting, int x, int y) {
        Color color = new Color(setting.color(), true);
        float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
        int columns = 12;
        int rows = 6;
        float cellWidth = COLOR_SQUARE_WIDTH / (float) columns;
        float cellHeight = COLOR_SQUARE_HEIGHT / (float) rows;
        int squareX = x + COLOR_SQUARE_X;
        int squareY = y + COLOR_SQUARE_Y;

        for (int row = 0; row < rows; row++) {
            float brightness = 1.0F - row / (float) (rows - 1);
            for (int column = 0; column < columns; column++) {
                float saturation = column / (float) (columns - 1);
                Color swatch = new Color(Color.HSBtoRGB(hsb[0], saturation, brightness), true);
                nvg.rect(squareX + column * cellWidth, squareY + row * cellHeight,
                    cellWidth + 0.2F, cellHeight + 0.2F, swatch, 0.0F);
            }
        }
        drawOutline(nvg, squareX, squareY, COLOR_SQUARE_WIDTH, COLOR_SQUARE_HEIGHT,
            new Color(220, 220, 220, 180));

        int hueX = x + COLOR_HUE_X;
        int hueY = y + COLOR_HUE_Y;
        int hueSegments = 12;
        float hueSegmentHeight = COLOR_HUE_HEIGHT / (float) hueSegments;
        for (int index = 0; index < hueSegments; index++) {
            Color hue = new Color(Color.HSBtoRGB(index / (float) hueSegments, 1.0F, 1.0F), true);
            nvg.rect(hueX, hueY + index * hueSegmentHeight, COLOR_HUE_WIDTH, hueSegmentHeight + 0.2F, hue, 0.0F);
        }
        drawOutline(nvg, hueX, hueY, COLOR_HUE_WIDTH, COLOR_HUE_HEIGHT, new Color(220, 220, 220, 180));

        int previewX = x + COLOR_PREVIEW_X;
        int previewY = y + COLOR_HUE_Y;
        int checkerSize = 4;
        for (int row = 0; row < COLOR_PREVIEW_HEIGHT / checkerSize; row++) {
            for (int column = 0; column < COLOR_PREVIEW_WIDTH / checkerSize; column++) {
                Color checker = (row + column) % 2 == 0 ? new Color(70, 70, 70) : new Color(40, 40, 40);
                nvg.rect(previewX + column * checkerSize, previewY + row * checkerSize,
                    checkerSize, checkerSize, checker, 0.0F);
            }
        }
        nvg.rect(previewX, previewY, COLOR_PREVIEW_WIDTH, COLOR_PREVIEW_HEIGHT, color, 0.0F);
        drawOutline(nvg, previewX, previewY, COLOR_PREVIEW_WIDTH, COLOR_PREVIEW_HEIGHT,
            new Color(220, 220, 220, 180));

        int alphaX = x + COLOR_ALPHA_X;
        int alphaY = y + COLOR_ALPHA_Y;
        int alphaSegments = 16;
        float alphaSegmentWidth = COLOR_ALPHA_WIDTH / (float) alphaSegments;
        for (int index = 0; index < alphaSegments; index++) {
            Color checker = index % 2 == 0 ? new Color(70, 70, 70) : new Color(40, 40, 40);
            nvg.rect(alphaX + index * alphaSegmentWidth, alphaY, alphaSegmentWidth + 0.2F,
                COLOR_ALPHA_HEIGHT, checker, 0.0F);
            int alpha = Math.round(index / (float) (alphaSegments - 1) * 255.0F);
            nvg.rect(alphaX + index * alphaSegmentWidth, alphaY, alphaSegmentWidth + 0.2F,
                COLOR_ALPHA_HEIGHT, new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha), 0.0F);
        }
        drawOutline(nvg, alphaX, alphaY, COLOR_ALPHA_WIDTH, COLOR_ALPHA_HEIGHT,
            new Color(220, 220, 220, 180));

        float markerX = squareX + hsb[1] * COLOR_SQUARE_WIDTH;
        float markerY = squareY + (1.0F - hsb[2]) * COLOR_SQUARE_HEIGHT;
        nvg.rect(markerX - 1.5F, markerY - 1.5F, 3.0F, 3.0F, Color.BLACK, 0.0F);
        nvg.rect(markerX - 0.5F, markerY - 0.5F, 1.0F, 1.0F, Color.WHITE, 0.0F);

        float hueMarkerY = hueY + hsb[0] * COLOR_HUE_HEIGHT;
        nvg.rect(hueX - 1.0F, hueMarkerY - 0.5F, COLOR_HUE_WIDTH + 2.0F, 1.0F, Color.WHITE, 0.0F);
        float alphaMarkerX = alphaX + color.getAlpha() / 255.0F * COLOR_ALPHA_WIDTH;
        nvg.rect(alphaMarkerX - 0.5F, alphaY - 1.0F, 1.0F, COLOR_ALPHA_HEIGHT + 2.0F, Color.WHITE, 0.0F);
    }

    private static ColorPickerControl colorPickerControlAt(int mouseX, int mouseY, int x, int y) {
        if (inside(mouseX, mouseY, x + COLOR_SQUARE_X, y + COLOR_SQUARE_Y,
            COLOR_SQUARE_WIDTH, COLOR_SQUARE_HEIGHT)) {
            return ColorPickerControl.SATURATION_BRIGHTNESS;
        }
        if (inside(mouseX, mouseY, x + COLOR_HUE_X, y + COLOR_HUE_Y,
            COLOR_HUE_WIDTH, COLOR_HUE_HEIGHT)) {
            return ColorPickerControl.HUE;
        }
        if (inside(mouseX, mouseY, x + COLOR_ALPHA_X, y + COLOR_ALPHA_Y,
            COLOR_ALPHA_WIDTH, COLOR_ALPHA_HEIGHT)) {
            return ColorPickerControl.ALPHA;
        }
        return null;
    }

    private static void updateColorFromMouse(ClientSetting setting, ColorPickerControl control,
                                             int mouseX, int mouseY, int x, int y) {
        Color color = new Color(setting.color(), true);
        float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
        int alpha = color.getAlpha();
        switch (control) {
            case HUE -> hsb[0] = clampUnit((mouseY - y - COLOR_HUE_Y) / (float) COLOR_HUE_HEIGHT);
            case SATURATION_BRIGHTNESS -> {
                hsb[1] = clampUnit((mouseX - x - COLOR_SQUARE_X) / (float) COLOR_SQUARE_WIDTH);
                hsb[2] = 1.0F - clampUnit((mouseY - y - COLOR_SQUARE_Y) / (float) COLOR_SQUARE_HEIGHT);
            }
            case ALPHA -> alpha = Math.round(clampUnit(
                (mouseX - x - COLOR_ALPHA_X) / (float) COLOR_ALPHA_WIDTH
            ) * 255.0F);
        }
        int rgb = Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 0x00FFFFFF;
        setting.setColor((alpha << 24) | rgb);
    }

    private static float clampUnit(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static void drawOutline(NVG nvg, float x, float y, float width, float height, Color color) {
        nvg.rect(x, y, width, 1.0F, color, 0.0F);
        nvg.rect(x, y + height - 1.0F, width, 1.0F, color, 0.0F);
        nvg.rect(x, y, 1.0F, height, color, 0.0F);
        nvg.rect(x + width - 1.0F, y, 1.0F, height, color, 0.0F);
    }

    private static String displayOption(ClientSetting setting) {
        return switch (setting.option()) {
            case "SHARPNESS_ESTIMATE" -> "Estimate";
            case "KILL_COUNT" -> "Kills";
            default -> setting.option().replace('_', ' ');
        };
    }

    private static String displayNumber(ClientModule module, ClientSetting setting, boolean blockHighlight) {
        if ((module.id().equals("zoom") && setting.step() == 0.0D) || ReachDisplay.MODULE_ID.equals(module.id())) {
            return BigDecimal.valueOf(setting.number()).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        }
        if (blockHighlight) {
            int places = Math.max(0, BigDecimal.valueOf(setting.step()).stripTrailingZeros().scale());
            return BigDecimal.valueOf(setting.number()).setScale(places, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
        }
        return setting.step() < 1.0D
            ? String.format(Locale.ROOT, "%.1f", setting.number())
            : String.valueOf(Math.round(setting.number()));
    }

    private String fitText(String text, float maxWidth) {
        String value = text;
        while (!value.isEmpty() && AsiaTextRenderer.width(value, 7.5F, LATO_FONT) > maxWidth) {
            value = value.substring(1);
        }
        return value;
    }

    private static void updateNumberSetting(ClientSetting setting, int mouseX, int x, int width) {
        float progress = width <= 0 ? 0.0F : Math.max(0.0F, Math.min(1.0F, (mouseX - x) / (float) width));
        setting.setNumber(setting.min() + (setting.max() - setting.min()) * progress);
    }

    private static float numberProgress(ClientSetting setting) {
        double range = setting.max() - setting.min();
        if (!(range > 0.0D)) return 0.0F;
        return (float) Math.max(0.0D, Math.min(1.0D, (setting.number() - setting.min()) / range));
    }

    private static boolean inside(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private float guiScale() {
        return Math.min(1.0F, Math.max(1, width) / PANEL_LAYOUT_WIDTH);
    }

    private boolean guiSetting(String name, boolean fallback) {
        ClientModule gui = AsiaClient.get().modules().get("clickgui");
        return gui == null ? fallback : gui.setting(name, fallback);
    }

    private String guiOption(String name, String fallback) {
        ClientModule gui = AsiaClient.get().modules().get("clickgui");
        return gui == null ? fallback : gui.settings().stream()
            .filter(setting -> setting.type() == ClientSetting.Type.ENUM && setting.name().equals(name))
            .findFirst().map(ClientSetting::option).orElse(fallback);
    }

    private void restorePanelPositions() {
        Map<String, double[]> positions = AsiaClient.get().config().panelPositions;
        for (PanelState panel : panels.values()) {
            double[] saved = positions.get(panelPositionKey(panel.category));
            boolean hasPosition = hasSavedPosition(saved);
            panel.x = hasPosition ? (float) saved[0] : 3.0F + panel.category.ordinal() * PANEL_STEP;
            panel.y = hasPosition ? (float) saved[1] : 3.0F;
        }
    }

    private static String panelPositionKey(ModuleCategory category) {
        return "classic-" + category.icon();
    }

    private static boolean hasSavedPosition(double[] position) {
        return position != null && position.length >= 2
            && Float.isFinite((float) position[0]) && Float.isFinite((float) position[1]);
    }

    private record SettingEntry(ClientSetting setting, boolean group, boolean colorPicker, int depth, int height) {
    }

    private enum ColorPickerControl {
        HUE,
        SATURATION_BRIGHTNESS,
        ALPHA
    }

    private static final class PanelState {
        private final ModuleCategory category;
        private float x;
        private float y;
        private boolean expanded = true;
        private int scrollOffset;
        private ClientModule selectedModule;

        private PanelState(ModuleCategory category) {
            this.category = category;
        }
    }

    private static final class FooterPanel {
        private final String title;
        private float x;
        private float y;
        private boolean expanded;
        private boolean initialized;

        private FooterPanel(String title) {
            this.title = title;
        }
    }
}
