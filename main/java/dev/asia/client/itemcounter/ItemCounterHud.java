package dev.asia.client.itemcounter;

import dev.asia.client.AsiaClient;
import dev.asia.client.config.ClientConfig;
import dev.asia.client.hud.AsiaHud;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;
import dev.asia.client.ui.AsiaClickGuiScreen;
import dev.asia.client.ui.ClientGui;
import dev.asia.client.ui.ItemCounterScreen;
import dev.asia.client.ui.PvpClickGuiScreen;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.resource.language.TranslationStorage;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.Language;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ItemCounterHud {
    public static final String MODULE_ID = "item_counter";
    private static final String WIDGET_PREFIX = MODULE_ID + "/";
    private static final String CHINESE = "zh_cn";
    private static final int ICON_SIZE = 16;
    private static final int ICON_PADDING = 1;
    private static final int BACKGROUND_SIZE = ICON_SIZE + ICON_PADDING * 2;
    private static final int CONTENT_GAP = 2;
    private static final int GAP = 3;
    private static final int MIN_SCALE_STEPS = 5;
    private static final int MAX_SCALE_STEPS = 30;
    private static final ItemCounterInventory INVENTORY = new ItemCounterInventory();

    private static ClientModule module;
    private static ClientSetting hideZero;
    private static ClientSetting opacity;
    private static ClientSetting numberPosition;
    private static List<String> selectedIds;
    private static List<Item> selectedItems = List.of();
    private static List<Counter> counters = List.of();
    private static List<Counter> placedCounters = List.of();
    private static List<EditorBounds> editorBounds;
    private static Language countLanguage;
    private static Language editorLanguage;
    private static Language chineseNames;
    private static Language chineseNamesSource;
    private static ClientConfig layoutConfig;
    private static String layoutPosition;
    private static boolean editorChinese;
    private static int layoutWidth;
    private static int layoutHeight;
    private static boolean layoutDirty = true;
    private static boolean tracking;

    public record EditorBounds(String id, String label, int x, int y, int width, int height) {
    }

    private enum NumberPosition {
        LEFT, BELOW, RIGHT
    }

    private static final class Counter {
        private final Item item;
        private final ItemStack icon;
        private final String id;
        private String amount = "0";
        private int count;
        private int textWidth = -1;
        private int width;
        private int height;
        private int displayWidth;
        private int displayHeight;
        private float scale;
        private int itemX;
        private int itemY;
        private int numberX;
        private int numberY;
        private int x;
        private int y;

        private Counter(Item item) {
            this.item = item;
            icon = item.getDefaultStack();
            id = WIDGET_PREFIX + Registries.ITEM.getId(item);
        }
    }

    private ItemCounterHud() {
    }

    public static ClientModule createModule() {
        return new ClientModule(MODULE_ID, "Item Counter", "Show selected inventory item counts on the HUD",
            ModuleCategory.OTHER, false)
            .setting("Hide Zero", "Hide items with a count of zero", false)
            .enumValue("Number Position", "Place the count to the left, below, or to the right of the item",
                "RIGHT", "LEFT", "BELOW", "RIGHT")
            .number("Opacity", "Item counter background opacity in percent", 60.0, 0.0, 100.0, 1.0);
    }

    public static void initialize() {
        module = AsiaClient.get().modules().get(MODULE_ID);
        hideZero = setting("Hide Zero");
        numberPosition = setting("Number Position");
        opacity = setting("Opacity");
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
            Identifier.of(AsiaClient.MOD_ID, MODULE_ID), (context, tickCounter) -> render(context));
    }

    private static ClientSetting setting(String name) {
        return module.settings().stream().filter(entry -> entry.name().equals(name)).findFirst().orElseThrow();
    }

    public static Screen picker(Screen parent) {
        updateSelection();
        return new ItemCounterScreen(parent, selectedItems, items -> {
            AsiaClient client = AsiaClient.get();
            client.config().itemCounterItems = items.stream().map(item -> Registries.ITEM.getId(item).toString()).toList();
            client.saveConfig();
        });
    }

    private static void updateSelection() {
        List<String> ids = AsiaClient.get().config().itemCounterItems;
        if (ids == selectedIds) return;

        Set<Item> items = new LinkedHashSet<>();
        for (String value : ids) {
            if (value == null) continue;
            Identifier id = Identifier.tryParse(value);
            if (id != null && Registries.ITEM.containsId(id)) {
                Item item = Registries.ITEM.get(id);
                if (item != Items.AIR) items.add(item);
            }
        }
        selectedIds = ids;
        selectedItems = List.copyOf(items);
        counters = selectedItems.stream().map(Counter::new).toList();
        layoutDirty = true;
    }

    public static void tick(MinecraftClient client) {
        if (!visible(client)) {
            if (tracking) {
                INVENTORY.reset();
                tracking = false;
            }
            return;
        }

        updateSelection();
        boolean countsChanged = INVENTORY.update(client.player.getInventory(), selectedItems);
        Language language = Language.getInstance();
        boolean fontChanged = countLanguage != language;
        if (!tracking || countsChanged || fontChanged) refreshCounts(client, fontChanged);
        countLanguage = language;
        tracking = true;
    }

    private static void refreshCounts(MinecraftClient client, boolean fontChanged) {
        for (Counter counter : counters) {
            int count = INVENTORY.getCount(counter.item);
            boolean changed = count != counter.count;
            if (changed) {
                counter.count = count;
                counter.amount = Integer.toString(count);
            }
            if (changed || counter.textWidth < 0 || fontChanged) {
                int width = client.textRenderer.getWidth(counter.amount);
                layoutDirty |= counter.textWidth != width || fontChanged;
                counter.textWidth = width;
            }
        }
    }

    private static boolean visible(MinecraftClient client) {
        return module != null && module.enabled() && client.player != null
            && client.world != null && !client.options.hudHidden
            && (AsiaClient.get().config().hudEnabled || editing(client));
    }

    private static boolean editing(MinecraftClient client) {
        return AsiaHud.isEditorMode()
            && (client.currentScreen instanceof AsiaClickGuiScreen || client.currentScreen instanceof PvpClickGuiScreen);
    }

    private static void updateLayout(MinecraftClient client) {
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();
        ClientConfig config = AsiaClient.get().config();
        String position = numberPosition.option();
        if (!layoutDirty && layoutWidth == screenWidth && layoutHeight == screenHeight
            && layoutConfig == config && position.equals(layoutPosition)) return;

        layoutWidth = screenWidth;
        layoutHeight = screenHeight;
        layoutConfig = config;
        layoutPosition = position;
        layoutDirty = false;
        editorBounds = null;

        NumberPosition arrangement = NumberPosition.valueOf(position);
        int textHeight = client.textRenderer.fontHeight;
        int columnStride = 1;
        int rowStride = 1;
        for (Counter counter : counters) {
            arrange(counter, arrangement, textHeight);
            float requestedScale = getEditorScale(counter.id);
            float fitScale = Math.min(Math.max(1, screenWidth) / (float) counter.width,
                Math.max(1, screenHeight) / (float) counter.height);
            counter.scale = Math.min(requestedScale, fitScale);
            counter.displayWidth = (int) Math.ceil(counter.width * counter.scale);
            counter.displayHeight = (int) Math.ceil(counter.height * counter.scale);
            columnStride = Math.max(columnStride, counter.width + GAP);
            rowStride = Math.max(rowStride, counter.height + GAP);
        }

        int baseX = Math.round(screenWidth * 0.02F);
        int baseY = Math.min(Math.round(screenHeight * 0.30F), Math.max(0, screenHeight - rowStride));
        int rowsPerColumn = Math.max(1, (screenHeight - baseY + GAP) / rowStride);

        List<Counter> placed = new ArrayList<>();
        for (int index = 0; index < counters.size(); index++) {
            Counter counter = counters.get(index);
            int maxX = Math.max(0, screenWidth - counter.displayWidth);
            int maxY = Math.max(0, screenHeight - counter.displayHeight);
            double[] saved = config.hudPositions.get(counter.id);
            if (saved != null && saved.length >= 2 && Double.isFinite(saved[0]) && Double.isFinite(saved[1])) {
                counter.x = (int) Math.round(Math.clamp(saved[0], 0, maxX));
                counter.y = (int) Math.round(Math.clamp(saved[1], 0, maxY));
            } else {
                int columnX = baseX + index / rowsPerColumn * columnStride;
                if (columnX >= screenWidth && index >= rowsPerColumn) continue;
                counter.x = Math.min(columnX, maxX);
                counter.y = Math.min(baseY + index % rowsPerColumn * rowStride, maxY);
            }
            placed.add(counter);
        }
        placedCounters = placed;
    }

    private static void arrange(Counter counter, NumberPosition position, int textHeight) {
        if (position == NumberPosition.BELOW) {
            counter.width = Math.max(BACKGROUND_SIZE, counter.textWidth);
            counter.itemX = counter.width - BACKGROUND_SIZE + ICON_PADDING;
            counter.itemY = ICON_PADDING;
            counter.numberX = counter.width - counter.textWidth;
            counter.numberY = counter.itemY + 9;
            counter.height = Math.max(BACKGROUND_SIZE, counter.numberY + textHeight);
        } else {
            counter.width = BACKGROUND_SIZE + CONTENT_GAP + counter.textWidth;
            counter.height = Math.max(BACKGROUND_SIZE, textHeight);
            counter.itemX = ICON_PADDING + (position == NumberPosition.LEFT ? counter.textWidth + CONTENT_GAP : 0);
            counter.itemY = (counter.height - ICON_SIZE) / 2;
            counter.numberX = position == NumberPosition.RIGHT ? BACKGROUND_SIZE + CONTENT_GAP : 0;
            counter.numberY = (counter.height - textHeight) / 2;
        }
    }

    public static float getEditorScale(String id) {
        Double saved = AsiaClient.get().config().itemCounterScales.get(id);
        if (saved == null || !Double.isFinite(saved)) return 1.0F;
        return (float) Math.clamp(saved, MIN_SCALE_STEPS / 10.0, MAX_SCALE_STEPS / 10.0);
    }

    public static void setEditorScale(String id, float scale) {
        if (scale == getEditorScale(id)) return;
        AsiaClient.get().config().itemCounterScales.put(id, (double) scale);
        layoutDirty = true;
    }

    public static List<EditorBounds> editorBounds(MinecraftClient client) {
        if (!editing(client) || !visible(client) || !tracking) return List.of();
        updateLayout(client);
        Language language = Language.getInstance();
        boolean chinese = client.currentScreen instanceof PvpClickGuiScreen && ClientGui.isChinese();
        if (editorBounds == null || editorLanguage != language || editorChinese != chinese) {
            List<EditorBounds> bounds = new ArrayList<>(placedCounters.size());
            Language labels = chinese ? itemNameLanguage(client, language) : language;
            for (Counter counter : placedCounters) {
                String translationKey = counter.item.getTranslationKey();
                String label = labels.hasTranslation(translationKey) ? labels.get(translationKey) : counter.item.getName().getString();
                bounds.add(new EditorBounds(counter.id, label, counter.x, counter.y, counter.displayWidth, counter.displayHeight));
            }
            editorBounds = bounds;
            editorLanguage = language;
            editorChinese = chinese;
        }
        return editorBounds;
    }

    private static Language itemNameLanguage(MinecraftClient client, Language current) {
        if (CHINESE.equals(client.getLanguageManager().getLanguage())) return current;
        if (chineseNamesSource != current) {
            chineseNames = TranslationStorage.load(client.getResourceManager(), List.of(CHINESE), false);
            chineseNamesSource = current;
        }
        return chineseNames;
    }

    public static boolean isEditorElement(String id) {
        return id.startsWith(WIDGET_PREFIX);
    }

    public static void setEditorPosition(String id, float x, float y) {
        AsiaClient.get().config().hudPositions.put(id, new double[]{x, y});
        layoutDirty = true;
    }

    public static void resizeEditorItem(String id, double delta) {
        int scale = Math.round(getEditorScale(id) * 10.0F);
        int step = (int) Math.copySign(Math.max(1.0, Math.min(Math.abs(delta), MAX_SCALE_STEPS)), delta);
        int resized = Math.clamp(scale + step, MIN_SCALE_STEPS, MAX_SCALE_STEPS);
        setEditorScale(id, resized / 10.0F);
    }

    private static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!visible(client) || !tracking) return;
        boolean editing = editing(client);
        if (!editing && (client.getDebugHud().shouldShowDebugHud()
            || client.currentScreen != null && !(client.currentScreen instanceof ChatScreen))) return;

        updateLayout(client);
        boolean hide = !editing && hideZero.enabled();
        int alpha = (int) Math.round(opacity.number() * 255.0 / 100.0);
        var matrices = context.getMatrices();
        for (int index = 0; index < placedCounters.size(); index++) {
            Counter counter = placedCounters.get(index);
            if (hide && counter.count == 0) continue;
            matrices.pushMatrix();
            try {
                matrices.translate(counter.x, counter.y);
                matrices.scale(counter.scale, counter.scale);
                if (alpha != 0) {
                    int left = counter.itemX - ICON_PADDING;
                    int top = counter.itemY - ICON_PADDING;
                    context.fill(left, top, left + BACKGROUND_SIZE, top + BACKGROUND_SIZE, alpha << 24);
                }
                context.drawItem(counter.icon, counter.itemX, counter.itemY);
                context.drawTextWithShadow(client.textRenderer, counter.amount, counter.numberX, counter.numberY, 0xFFFFFFFF);
            } finally {
                matrices.popMatrix();
            }
        }
    }
}
