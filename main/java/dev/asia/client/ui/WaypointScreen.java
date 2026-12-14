package dev.asia.client.ui;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.github.noamm9.nvgrenderer.nvg.Font;
import com.github.noamm9.nvgrenderer.nvg.NVG;
import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;
import dev.asia.client.render.AsiaTextRenderer;
import dev.asia.client.waypoint.Waypoint;
import dev.asia.client.waypoint.WaypointManager;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.nanovg.NanoVG;

import java.awt.Color;
import java.util.List;
import java.util.Locale;

public final class WaypointScreen extends Screen {
    private static final int PANEL_WIDTH = 440;
    private static final int PANEL_HEIGHT = 340;
    private static final int LIST_X = 10;
    private static final int LIST_Y = 56;
    private static final int LIST_WIDTH = 166;
    private static final int LIST_HEIGHT = 224;
    private static final int ROW_HEIGHT = 32;
    private static final int EDITOR_X = 190;
    private static final int EDITOR_WIDTH = 236;
    private static final Font FONT = new Font("assets/asia/font/lato_bold.ttf");
    private static final Color TEXT = new Color(223, 223, 223);
    private static final Color MUTED = new Color(144, 144, 144);
    private static final Color ERROR = new Color(236, 120, 120);

    private final Screen parent;
    private final Input[] inputs = {
        new Input(EDITOR_X, 111, EDITOR_WIDTH, 64),
        new Input(EDITOR_X, 159, 74, 32),
        new Input(EDITOR_X + 81, 159, 74, 32),
        new Input(EDITOR_X + 162, 159, 74, 32)
    };
    private String selectedId;
    private int scrollOffset;
    private int focusedInput = -1;
    private boolean draggingScale;
    private String status = "Select a point to edit. Use Save to apply changes.";
    private boolean error;

    public WaypointScreen(Screen parent) {
        super(Text.literal("Waypoint"));
        this.parent = parent;
        Waypoint origin = WaypointManager.origin();
        if (origin != null) select(origin);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    public void renderNanoVg(NVG nvg, int mouseX, int mouseY) {
        nvg.rect(0, 0, width, height, new Color(1, 1, 1, 150), 0.0F);
        nvg.push();
        try {
            NanoVG.nvgTranslate(nvg.getVg(), left(), top());
            NanoVG.nvgScale(nvg.getVg(), scale(), scale());
            float x = (mouseX - left()) / scale();
            float y = (mouseY - top()) / scale();
            nvg.rect(-1, -1, PANEL_WIDTH + 2, PANEL_HEIGHT + 2, accent(), 0.0F);
            nvg.rect(0, 0, PANEL_WIDTH, PANEL_HEIGHT, new Color(26, 26, 26), 0.0F);
            nvg.rect(3, 26, PANEL_WIDTH - 6, PANEL_HEIGHT - 29, new Color(35, 35, 35), 0.0F);
            nvg.image("assets/asia/textures/client/categories/other.png", 9, 8, 10, 10, 0.0F);
            text("Waypoint", 26, 4, 18, TEXT, 11.0F);
            text("back", PANEL_WIDTH - 31, 4, 18,
                inside(x, y, PANEL_WIDTH - 40, 0, 40, 25) ? Color.WHITE : MUTED, 9.0F);

            List<Waypoint> points = WaypointManager.all();
            Waypoint selected = selected(points);
            if (selected == null && selectedId != null) {
                selected = WaypointManager.origin();
                select(selected);
            }
            renderList(nvg, points, x, y);
            boolean temporary = WaypointManager.isTemporary(selectedId);
            text(temporary ? "Temporary waypoint" : selected == null ? "New waypoint" : "Edit waypoint",
                EDITOR_X, 34, 18, TEXT, 10.0F);
            String dimension = selected == null ? currentDimension() : selected.dimension();
            text(fit(selected != null && selected.origin() ? "All dimensions" : dimensionLabel(dimension), EDITOR_WIDTH, 8.5F),
                EDITOR_X, 55, 16, MUTED, 8.5F);
            String world = selected == null ? currentWorld() : selected.world();
            text(fit(selected != null && selected.origin() ? "All worlds / servers" : worldLabel(world),
                EDITOR_WIDTH, 8.0F), EDITOR_X, 72, 16, MUTED, 8.0F);

            text("Name", EDITOR_X, 95, 14, MUTED, 8.5F);
            for (int index = 0; index < 3; index++) {
                text(new String[]{"X", "Y", "Z"}[index], EDITOR_X + index * 81, 143, 14, MUTED, 8.5F);
            }
            for (int index = 0; index < inputs.length; index++) renderInput(nvg, inputs[index], focusedInput == index);
            button(nvg, "Use current position", EDITOR_X, 192, EDITOR_WIDTH, !temporary && inWorld(), x, y);
            button(nvg, selectedId == null ? "Add waypoint" : "Save changes", EDITOR_X, 224, 114,
                !temporary && (selectedId != null || inWorld()), x, y);
            button(nvg, "Delete", EDITOR_X + 122, 224, 114,
                selected != null && !selected.origin(), x, y);
            if (selected != null && selected.origin()) {
                text("Default point appears in every world.", EDITOR_X, 249, 14, MUTED, 7.8F);
            }
            renderScale(nvg);
            button(nvg, "+ New waypoint", LIST_X, 286, LIST_WIDTH, inWorld(), x, y);
            text(fit(status, PANEL_WIDTH - 28, 8.0F), 14, 319, 14, error ? ERROR : MUTED, 8.0F);
        } finally {
            nvg.pop();
        }
    }

    private void renderList(NVG nvg, List<Waypoint> points, float mouseX, float mouseY) {
        text("Coordinates", LIST_X + 4, 34, 18, TEXT, 10.0F);
        String count = Integer.toString(points.size());
        text(count, LIST_X + LIST_WIDTH - 6 - textWidth(count, 8.0F), 34, 18, MUTED, 8.0F);
        nvg.rect(LIST_X, LIST_Y, LIST_WIDTH, LIST_HEIGHT, new Color(29, 29, 29), 0.0F);
        int visibleRows = LIST_HEIGHT / ROW_HEIGHT;
        scrollOffset = MathHelper.clamp(scrollOffset, 0, Math.max(0, points.size() - visibleRows));
        nvg.pushScissor(LIST_X, LIST_Y, LIST_WIDTH, LIST_HEIGHT);
        try {
            for (int index = scrollOffset; index < Math.min(points.size(), scrollOffset + visibleRows); index++) {
                Waypoint point = points.get(index);
                int rowY = LIST_Y + (index - scrollOffset) * ROW_HEIGHT;
                boolean selected = point.id().equals(selectedId);
                boolean hovered = inside(mouseX, mouseY, LIST_X, rowY, LIST_WIDTH, ROW_HEIGHT);
                nvg.rect(LIST_X + 2, rowY + 1, LIST_WIDTH - 4, ROW_HEIGHT - 2,
                    selected ? new Color(57, 47, 35) : hovered ? new Color(48, 48, 48) : new Color(37, 37, 37), 0.0F);
                if (selected) nvg.rect(LIST_X + 2, rowY + 1, 2, ROW_HEIGHT - 2, accent(), 0.0F);
                String tag = point.origin() ? "ALL" : shortDimension(point.dimension());
                float tagWidth = textWidth(tag, 7.0F);
                text(fit(point.name(), LIST_WIDTH - 20 - tagWidth, 8.5F), LIST_X + 7, rowY + 2, 14,
                    selected ? TEXT : MUTED, 8.5F);
                text(tag, LIST_X + LIST_WIDTH - tagWidth - 8, rowY + 2, 14, MUTED, 7.0F);
                String coordinates = coordinate(point.x()) + ", " + coordinate(point.y()) + ", " + coordinate(point.z());
                text(fit(coordinates, LIST_WIDTH - 15, 7.3F), LIST_X + 7, rowY + 16, 13, MUTED, 7.3F);
            }
        } finally {
            nvg.popScissor();
        }
        if (points.size() > visibleRows) {
            float thumbHeight = LIST_HEIGHT * visibleRows / (float) points.size();
            float thumbY = LIST_Y + (LIST_HEIGHT - thumbHeight) * scrollOffset / (points.size() - visibleRows);
            nvg.rect(LIST_X + LIST_WIDTH - 2, thumbY, 2, thumbHeight, accent(), 0.0F);
        }
    }

    private void renderInput(NVG nvg, Input input, boolean focused) {
        nvg.rect(input.x, input.y, input.width, 22, new Color(26, 26, 26), 0.0F);
        if (focused) nvg.rect(input.x, input.y + 21, input.width, 1, accent(), 0.0F);
        float cursorX = textWidth(input.value.substring(0, input.cursor), 8.5F);
        if (focused) input.scroll = MathHelper.clamp(input.scroll,
            Math.max(0, cursorX - input.width + 14), Math.max(0, cursorX - 1));
        else input.scroll = 0;
        nvg.pushScissor(input.x + 5, input.y, input.width - 10, 22);
        try {
            if (focused && input.cursor != input.selection) {
                float first = textWidth(input.value.substring(0, Math.min(input.cursor, input.selection)), 8.5F);
                float last = textWidth(input.value.substring(0, Math.max(input.cursor, input.selection)), 8.5F);
                nvg.rect(input.x + 6 + first - input.scroll, input.y + 4, last - first, 14,
                    new Color(accent().getRed(), accent().getGreen(), accent().getBlue(), 95), 0.0F);
            }
            text(input.value, input.x + 6 - input.scroll, input.y, 22, TEXT, 8.5F);
            if (focused && System.currentTimeMillis() / 500 % 2 == 0) {
                nvg.rect(input.x + 6 + cursorX - input.scroll, input.y + 5, 1, 12, TEXT, 0.0F);
            }
        } finally {
            nvg.popScissor();
        }
    }

    private void renderScale(NVG nvg) {
        ClientSetting setting = scaleSetting();
        if (setting == null) return;
        text("Label scale", EDITOR_X, 265, 16, TEXT, 9.0F);
        String value = String.format(Locale.ROOT, "%.2fx", setting.number());
        text(value, EDITOR_X + EDITOR_WIDTH - textWidth(value, 8.0F), 265, 16, MUTED, 8.0F);
        float progress = (float) ((setting.number() - setting.min()) / (setting.max() - setting.min()));
        nvg.rect(EDITOR_X + 4, 290, EDITOR_WIDTH - 8, 3, new Color(63, 63, 63), 0.0F);
        if (progress > 0) nvg.rect(EDITOR_X + 4, 290, (EDITOR_WIDTH - 8) * progress, 3, accent(), 0.0F);
        nvg.rect(EDITOR_X + 3 + (EDITOR_WIDTH - 8) * progress, 287, 2, 9, TEXT, 0.0F);
    }

    private static void button(NVG nvg, String label, int x, int y, int width, boolean enabled, float mouseX, float mouseY) {
        nvg.rect(x, y, width, 22, enabled && inside(mouseX, mouseY, x, y, width, 22)
            ? new Color(52, 52, 52) : new Color(40, 40, 40), 0.0F);
        text(label, x + (width - textWidth(label, 8.5F)) * 0.5F, y, 22, enabled ? TEXT : new Color(93, 93, 93), 8.5F);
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
        boolean temporary = WaypointManager.isTemporary(selectedId);
        for (int index = 0; !temporary && index < inputs.length; index++) {
            Input field = inputs[index];
            if (inside(x, y, field.x, field.y, field.width, 22)) {
                focusedInput = index;
                float position = x - field.x - 6 + field.scroll;
                int cursor = 0;
                while (cursor < field.value.length()) {
                    int next = field.value.offsetByCodePoints(cursor, 1);
                    float halfway = (textWidth(field.value.substring(0, cursor), 8.5F)
                        + textWidth(field.value.substring(0, next), 8.5F)) * 0.5F;
                    if (position < halfway) break;
                    cursor = next;
                }
                field.cursor = field.selection = cursor;
                return true;
            }
        }
        focusedInput = -1;
        List<Waypoint> points = WaypointManager.all();
        if (inside(x, y, LIST_X, LIST_Y, LIST_WIDTH, LIST_HEIGHT)) {
            int index = scrollOffset + (int) (y - LIST_Y) / ROW_HEIGHT;
            if (index < points.size()) select(points.get(index));
            return true;
        }
        if (inside(x, y, LIST_X, 286, LIST_WIDTH, 22) && inWorld()) {
            selectedId = null;
            inputs[0].set("home");
            useCurrentPosition();
            focusedInput = 0;
            inputs[0].selection = 0;
            setStatus("New point uses the current world and dimension.", false);
            return true;
        }
        if (!temporary && inside(x, y, EDITOR_X, 192, EDITOR_WIDTH, 22) && inWorld()) {
            useCurrentPosition();
            setStatus("Position copied. Use Save to apply changes.", false);
            return true;
        }
        if (!temporary && inside(x, y, EDITOR_X, 224, 114, 22) && (selectedId != null || inWorld())) {
            savePoint();
            return true;
        }
        if (inside(x, y, EDITOR_X + 122, 224, 114, 22)) {
            Waypoint point = selected(points);
            if (point != null && !point.origin()) {
                try {
                    if (WaypointManager.removeById(point.id())) {
                        select(WaypointManager.origin());
                        setStatus("Waypoint deleted.", false);
                    }
                } catch (IllegalArgumentException | IllegalStateException exception) {
                    setStatus(exception.getMessage(), true);
                }
            }
            return true;
        }
        if (inside(x, y, EDITOR_X, 283, EDITOR_WIDTH, 18) && scaleSetting() != null) {
            draggingScale = true;
            updateScale(x);
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        float x = (float) (mouseX - left()) / scale();
        float y = (float) (mouseY - top()) / scale();
        if (inside(x, y, LIST_X, LIST_Y, LIST_WIDTH, LIST_HEIGHT)) {
            int maximum = Math.max(0, WaypointManager.all().size() - LIST_HEIGHT / ROW_HEIGHT);
            scrollOffset = MathHelper.clamp(scrollOffset - (int) Math.signum(verticalAmount), 0, maximum);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (!draggingScale) return super.mouseDragged(click, offsetX, offsetY);
        updateScale((float) (click.x() - left()) / scale());
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (!draggingScale) return super.mouseReleased(click);
        draggingScale = false;
        AsiaClient.get().saveConfig();
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (focusedInput >= 0) focusedInput = -1;
            else close();
            return true;
        }
        if (WaypointManager.isTemporary(selectedId)) return super.keyPressed(input);
        if (input.key() == GLFW.GLFW_KEY_TAB) {
            boolean reverse = (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
            focusedInput = focusedInput < 0 ? (reverse ? inputs.length - 1 : 0)
                : Math.floorMod(focusedInput + (reverse ? -1 : 1), inputs.length);
            inputs[focusedInput].cursor = inputs[focusedInput].value.length();
            inputs[focusedInput].selection = 0;
            return true;
        }
        if (focusedInput < 0) return super.keyPressed(input);
        Input field = inputs[focusedInput];
        boolean control = (input.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
        boolean shift = (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
        if (control && input.key() == GLFW.GLFW_KEY_A) {
            field.cursor = field.value.length();
            field.selection = 0;
            return true;
        }
        if (control && (input.key() == GLFW.GLFW_KEY_C || input.key() == GLFW.GLFW_KEY_X)) {
            if (field.cursor != field.selection) {
                client.keyboard.setClipboard(field.value.substring(Math.min(field.cursor, field.selection), Math.max(field.cursor, field.selection)));
                if (input.key() == GLFW.GLFW_KEY_X) field.replace("");
            }
            return true;
        }
        if (control && input.key() == GLFW.GLFW_KEY_V) {
            field.replace(client.keyboard.getClipboard());
            return true;
        }
        switch (input.key()) {
            case GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_KEY_DELETE -> {
                if (field.cursor == field.selection) {
                    if (input.key() == GLFW.GLFW_KEY_BACKSPACE && field.cursor > 0) {
                        field.selection = field.value.offsetByCodePoints(field.cursor, -1);
                    } else if (input.key() == GLFW.GLFW_KEY_DELETE && field.cursor < field.value.length()) {
                        field.selection = field.value.offsetByCodePoints(field.cursor, 1);
                    }
                }
                field.replace("");
            }
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_HOME, GLFW.GLFW_KEY_END -> {
                if (input.key() == GLFW.GLFW_KEY_HOME) field.cursor = 0;
                else if (input.key() == GLFW.GLFW_KEY_END) field.cursor = field.value.length();
                else if (!shift && field.cursor != field.selection) {
                    field.cursor = input.key() == GLFW.GLFW_KEY_LEFT ? Math.min(field.cursor, field.selection) : Math.max(field.cursor, field.selection);
                } else if (input.key() == GLFW.GLFW_KEY_LEFT && field.cursor > 0) field.cursor = field.value.offsetByCodePoints(field.cursor, -1);
                else if (input.key() == GLFW.GLFW_KEY_RIGHT && field.cursor < field.value.length()) field.cursor = field.value.offsetByCodePoints(field.cursor, 1);
                if (!shift) field.selection = field.cursor;
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> savePoint();
            default -> {
                return super.keyPressed(input);
            }
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (focusedInput < 0) return super.charTyped(input);
        if (!Character.isISOControl(input.codepoint())) inputs[focusedInput].replace(input.asString());
        return true;
    }

    private void savePoint() {
        try {
            double x = Double.parseDouble(inputs[1].value.strip());
            double y = Double.parseDouble(inputs[2].value.strip());
            double z = Double.parseDouble(inputs[3].value.strip());
            Waypoint point = WaypointManager.upsert(selectedId, inputs[0].value, x, y, z);
            select(point);
            setStatus("Waypoint saved.", false);
        } catch (NumberFormatException exception) {
            setStatus("Enter valid X, Y and Z coordinates.", true);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            setStatus(exception.getMessage(), true);
        }
    }

    private void useCurrentPosition() {
        if (!inWorld()) return;
        inputs[1].set(coordinate(client.player.getX()));
        inputs[2].set(coordinate(client.player.getY()));
        inputs[3].set(coordinate(client.player.getZ()));
    }

    private void select(Waypoint point) {
        if (point == null) return;
        selectedId = point.id();
        int index = WaypointManager.all().indexOf(point);
        int visibleRows = LIST_HEIGHT / ROW_HEIGHT;
        if (index >= 0 && index < scrollOffset) scrollOffset = index;
        else if (index >= scrollOffset + visibleRows) scrollOffset = index - visibleRows + 1;
        inputs[0].set(point.name());
        inputs[1].set(coordinate(point.x()));
        inputs[2].set(coordinate(point.y()));
        inputs[3].set(coordinate(point.z()));
        focusedInput = -1;
    }

    private Waypoint selected(List<Waypoint> points) {
        return points.stream().filter(point -> point.id().equals(selectedId)).findFirst().orElse(null);
    }

    private void updateScale(float x) {
        ClientSetting setting = scaleSetting();
        if (setting != null) setting.setNumber(setting.min()
            + MathHelper.clamp((x - EDITOR_X - 4) / (EDITOR_WIDTH - 8), 0, 1) * (setting.max() - setting.min()));
    }

    private static ClientSetting scaleSetting() {
        ClientModule module = AsiaClient.get().modules().get("waypoint");
        return module == null ? null : module.settings().stream()
            .filter(setting -> setting.type() == ClientSetting.Type.NUMBER && setting.name().equals("Scale")).findFirst().orElse(null);
    }

    private boolean inWorld() {
        return client != null && client.world != null && client.player != null;
    }

    private String currentDimension() {
        return inWorld() ? WaypointManager.dimensionKey(client) : "";
    }

    private String currentWorld() {
        return inWorld() ? WaypointManager.worldKey(client) : "Join a world to add a waypoint";
    }

    private void setStatus(String message, boolean error) {
        status = message == null ? "Could not update waypoint." : message;
        this.error = error;
    }

    private float scale() {
        ClientModule gui = AsiaClient.get().modules().get("clickgui");
        float preferred = parent instanceof PvpClickGuiScreen && gui != null ? (float) gui.number("Scale", 1.0D) : 1.0F;
        return Math.max(0.1F, Math.min(preferred, Math.min((width - 16.0F) / PANEL_WIDTH, (height - 16.0F) / PANEL_HEIGHT)));
    }

    private float left() {
        return (width - PANEL_WIDTH * scale()) * 0.5F;
    }

    private float top() {
        return (height - PANEL_HEIGHT * scale()) * 0.5F;
    }

    private static String coordinate(double value) {
        return value == Math.rint(value) && Math.abs(value) < Long.MAX_VALUE ? Long.toString((long) value) : Double.toString(value);
    }

    private static String dimensionLabel(String dimension) {
        return switch (dimension) {
            case "minecraft:overworld" -> "Overworld";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "The End";
            case "" -> "No world loaded";
            default -> dimension;
        };
    }

    private static String shortDimension(String dimension) {
        return switch (dimension) {
            case "minecraft:overworld" -> "OW";
            case "minecraft:the_nether" -> "NET";
            case "minecraft:the_end" -> "END";
            default -> "DIM";
        };
    }

    private static String worldLabel(String world) {
        if (world.startsWith("save:")) {
            String path = world.substring(5).replace('\\', '/');
            while (path.endsWith("/")) path = path.substring(0, path.length() - 1);
            return "World: " + path.substring(path.lastIndexOf('/') + 1);
        }
        return world.startsWith("server:") ? "Server: " + world.substring(7) : world;
    }

    private static String fit(String value, float maxWidth, float size) {
        if (textWidth(value, size) <= maxWidth) return value;
        int end = value.length();
        while (end > 0 && textWidth(value.substring(0, end) + "...", size) > maxWidth) end = value.offsetByCodePoints(end, -1);
        return value.substring(0, end) + "...";
    }

    private static float textWidth(String value, float size) {
        return AsiaTextRenderer.width(value, size, FONT);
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
            ? new Color(ModuleCategory.OTHER.color(), true) : new Color(0x6F247F);
    }

    @Override
    public void close() {
        AsiaClient.get().saveConfig();
        client.setScreen(parent);
    }

    @Override
    public void removed() {
        if (draggingScale) AsiaClient.get().saveConfig();
        draggingScale = false;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static final class Input {
        private final int x;
        private final int y;
        private final int width;
        private final int limit;
        private String value = "";
        private int cursor;
        private int selection;
        private float scroll;

        private Input(int x, int y, int width, int limit) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.limit = limit;
        }

        private void set(String value) {
            this.value = value;
            cursor = selection = value.length();
            scroll = 0;
        }

        private void replace(String insertion) {
            int first = Math.min(cursor, selection);
            int last = Math.max(cursor, selection);
            int remaining = Math.max(0, limit - value.length() + last - first);
            StringBuilder accepted = new StringBuilder();
            insertion.codePoints().filter(codePoint -> !Character.isISOControl(codePoint)).forEach(codePoint -> {
                if (accepted.length() + Character.charCount(codePoint) <= remaining) accepted.appendCodePoint(codePoint);
            });
            value = value.substring(0, first) + accepted + value.substring(last);
            cursor = selection = first + accepted.length();
        }
    }
}
