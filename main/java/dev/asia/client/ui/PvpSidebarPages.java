package dev.asia.client.ui;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.github.noamm9.nvgrenderer.nvg.NVG;
import dev.asia.client.AsiaClient;
import dev.asia.client.config.ClientConfig;
import net.minecraft.util.Util;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

final class PvpSidebarPages {
    private static final Path PROFILE_DIRECTORY = ClientConfig.profileDirectory();
    private static final float ROW_HEIGHT = 26;
    private static final float ROW_STEP = ROW_HEIGHT + 5;
    private static final float PROFILE_TOP = 73;
    private static final Palette GLASS = new Palette(new Color(0xf3f4f7), new Color(0xa7adba), new Color(0x767d8b),
        new Color(255, 255, 255, 19), new Color(255, 255, 255, 36), new Color(255, 255, 255, 10));
    private static final Palette FROSTED_LIGHT = new Palette(new Color(0x1c2029), new Color(0x505867), new Color(0x808796),
        new Color(16, 20, 28, 24), new Color(16, 20, 28, 36), new Color(16, 20, 28, 12));
    private static Map<Path, FileTime> modifiedTimes = Map.of();

    private PvpSidebarPages() {
    }

    @FunctionalInterface
    interface MouseTargets {
        void add(float x, float y, float width, float height, Runnable action);
    }

    static List<Path> profiles() {
        if (!Files.isDirectory(PROFILE_DIRECTORY)) {
            modifiedTimes = Map.of();
            return List.of();
        }
        try (var paths = Files.list(PROFILE_DIRECTORY)) {
            List<Path> profiles = paths.filter(Files::isRegularFile)
                .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                .toList();
            Map<Path, FileTime> modified = new HashMap<>();
            for (Path path : profiles) {
                try {
                    modified.put(path, Files.getLastModifiedTime(path));
                } catch (IOException exception) {
                    AsiaClient.LOGGER.debug("Could not read modification time of profile {}", path, exception);
                }
            }
            modifiedTimes = modified;
            return profiles.stream()
                .sorted(Comparator.comparing((Path path) -> modified.get(path), Comparator.nullsFirst(Comparator.naturalOrder()))
                    .thenComparing(Path::getFileName).reversed())
                .toList();
        } catch (IOException exception) {
            AsiaClient.LOGGER.warn("Could not read ASID config profiles", exception);
            modifiedTimes = Map.of();
            return List.of();
        }
    }

    static boolean saveProfile() {
        AsiaClient client = AsiaClient.get();
        client.saveConfig();
        return client.config().saveProfile();
    }

    static String profileName(Path profile) {
        String name = profile.getFileName().toString();
        return name.substring(0, name.length() - ".json".length());
    }

    static float configHeight(int profileCount) {
        return PROFILE_TOP + Math.max(1, profileCount) * ROW_STEP;
    }

    static float drawConfigs(NVG nvg, float x, float y, float width, List<Path> profiles,
                             MouseTargets targets, Runnable refresh, Consumer<Path> loadProfile,
                             boolean lightTheme, Color accent) {
        Palette palette = lightTheme ? FROSTED_LIGHT : GLASS;
        boolean chinese = ClientGui.isChinese();
        float firstRow = y + 2;
        card(nvg, x, firstRow, width, palette);
        String autoSave = chinese ? "自动保存" : "Auto-save";
        float switchX = x + width - 34;
        float hintX = x + 12 + PvpSidebarFont.width(autoSave, 9.5F) + 8;
        String hint = chinese ? "更改会保存到当前配置" : "Changes are written to the current config";
        label(autoSave, x + 12, firstRow, palette.text(), 9.5F, NvgText.Align.LEFT);
        if (PvpSidebarFont.width(hint, 8) <= switchX - hintX - 8) {
            label(hint, hintX, firstRow, palette.muted(), 8, NvgText.Align.LEFT);
        }
        PvpSidebarNav.fill(nvg, switchX, firstRow + 7, 22, 12, accent, 6);
        nvg.circle(switchX + 16, firstRow + 13.6F, 4.5F, new Color(0, 0, 0, 50));
        nvg.circle(switchX + 16, firstRow + 13, 4.3F, Color.WHITE);

        float actionY = firstRow + ROW_STEP;
        float buttonWidth = (width - 10) / 3;
        button(nvg, chinese ? "保存当前配置" : "Save", x, actionY, buttonWidth, palette, targets, () -> AsiaClient.get().saveConfig());
        button(nvg, chinese ? "另存为新配置" : "New", x + buttonWidth + 5, actionY, buttonWidth, palette, targets, () -> {
            if (saveProfile()) refresh.run();
        });
        button(nvg, chinese ? "打开文件夹" : "Folder", x + (buttonWidth + 5) * 2, actionY, buttonWidth, palette,
            targets, PvpSidebarPages::openFolder);

        float rowY = y + PROFILE_TOP;
        if (profiles.isEmpty()) {
            label(chinese ? "还没有保存的配置" : "No saved configs", x + width / 2, rowY, palette.muted(), 8.5F,
                NvgText.Align.CENTER);
        } else {
            long now = System.currentTimeMillis();
            for (Path profile : profiles) {
                card(nvg, x, rowY, width, palette);
                String name = profileName(profile);
                FileTime modifiedAt = modifiedTimes.get(profile);
                String age = modifiedAt == null ? "" : age(now - modifiedAt.toMillis(), chinese);
                float ageWidth = PvpSidebarFont.width(age, 8);
                label(fit(name, width - ageWidth - 30, 9.5F), x + 12, rowY, palette.muted(), 9.5F, NvgText.Align.LEFT);
                label(age, x + width - 12, rowY, palette.faint(), 8, NvgText.Align.RIGHT);
                targets.add(x, rowY, width, ROW_HEIGHT, () -> loadProfile.accept(profile));
                rowY += ROW_STEP;
            }
        }
        return configHeight(profiles.size());
    }

    static void drawGuide(NVG nvg, float x, float y, float width, boolean lightTheme) {
        Palette palette = lightTheme ? FROSTED_LIGHT : GLASS;
        boolean chinese = ClientGui.isChinese();
        float actionOffset = 12 + PvpSidebarFont.width(chinese ? "调整 HUD 位置" : "Search modules", 9.5F) + 20;
        guideRow(nvg, x, y + 2, width, actionOffset, chinese ? "左键" : "Left click", chinese ? "启用或停用模块" : "Toggle a module", palette);
        guideRow(nvg, x, y + 2 + ROW_STEP, width, actionOffset, chinese ? "右键" : "Right click",
            chinese ? "展开或收起模块设置" : "Expand a module's settings", palette);
        guideRow(nvg, x, y + 2 + ROW_STEP * 2, width, actionOffset, chinese ? "中键" : "Middle click",
            chinese ? "设置模块快捷键" : "Set a module keybind", palette);
        guideRow(nvg, x, y + 2 + ROW_STEP * 3, width, actionOffset, chinese ? "搜索模块" : "Search modules",
            chinese ? "输入模块名称即可搜索所有分类" : "Find modules across all categories", palette);
        guideRow(nvg, x, y + 2 + ROW_STEP * 4, width, actionOffset, chinese ? "调整 HUD 位置" : "Move HUD",
            chinese ? "从侧栏进入，拖动组件后保存" : "Open it from the sidebar to edit and save HUD positions", palette);
    }

    private static void guideRow(NVG nvg, float x, float y, float width, float actionOffset,
                                 String input, String action, Palette palette) {
        card(nvg, x, y, width, palette);
        label(input, x + 12, y, palette.text(), 9.5F, NvgText.Align.LEFT);
        label(fit(action, width - actionOffset - 12, 9), x + actionOffset, y, palette.muted(), 9, NvgText.Align.LEFT);
    }

    private static void button(NVG nvg, String title, float x, float y, float width, Palette palette,
                               MouseTargets targets, Runnable action) {
        card(nvg, x, y, width, palette);
        label(title, x + width / 2, y, palette.muted(), 9, NvgText.Align.CENTER);
        targets.add(x, y, width, ROW_HEIGHT, action);
    }

    private static void card(NVG nvg, float x, float y, float width, Palette palette) {
        PvpSidebarNav.fill(nvg, x, y, width, ROW_HEIGHT, palette.rowFill(), 8);
        PvpSidebarNav.cardBorder(nvg, x, y, width, ROW_HEIGHT, 8, 0.6F,
            palette.outlineTop(), palette.outlineBottom(), false);
    }

    private static void label(String text, float x, float y, Color color, float size, NvgText.Align align) {
        PvpSidebarFont.drawRow(text, x, y - 0.5F, ROW_HEIGHT, color, size, align, false, true);
    }

    private static String fit(String text, float width, float size) {
        if (PvpSidebarFont.width(text, size) <= width) return text;
        String ellipsis = "…";
        if (PvpSidebarFont.width(ellipsis, size) > width) return "";
        int length = text.length();
        while (length > 0 && PvpSidebarFont.width(text.substring(0, length) + ellipsis, size) > width) {
            length = text.offsetByCodePoints(length, -1);
        }
        return text.substring(0, length) + ellipsis;
    }

    private static String age(long elapsedMillis, boolean chinese) {
        long seconds = Math.max(0, elapsedMillis / 1_000);
        if (seconds < 45) return chinese ? "刚刚" : "just now";
        if (seconds < 3_600) return Math.max(1, seconds / 60) + (chinese ? " 分钟前" : "m ago");
        if (seconds < 86_400) return seconds / 3_600 + (chinese ? " 小时前" : "h ago");
        return seconds / 86_400 + (chinese ? " 天前" : "d ago");
    }

    private static void openFolder() {
        try {
            Files.createDirectories(PROFILE_DIRECTORY);
        } catch (IOException exception) {
            AsiaClient.LOGGER.warn("Could not create the ASID profiles directory", exception);
            return;
        }
        Util.getOperatingSystem().open(PROFILE_DIRECTORY);
    }

    private record Palette(Color text, Color muted, Color faint, Color rowFill, Color outlineTop, Color outlineBottom) {
    }
}
