package dev.asia.client.ui;

import dev.asia.client.itemscale.DropItemScale;
import dev.asia.client.itemscale.HopliteArtifactIds;
import dev.asia.client.module.ModuleCategory;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Language;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class ItemCounterScreen extends Screen {
    private static final int CELL_SIZE = 24;
    private static final int MAX_COLUMNS = 12;
    private static final int MAX_ROWS = 6;
    private static final int SCALE_ROW_HEIGHT = 28;
    private static final int BORDER = 0xFF464952;
    private static final int FIELD = 0xFF181A1F;

    private static Language catalogLanguage;
    private static List<Entry> catalog = List.of();

    private final Screen parent;
    private final Set<Item> selected;
    private final Map<Item, Integer> itemScales;
    private final Set<String> selectedArtifacts;
    private final List<Entry> artifactEntries;
    private int artifactScale;
    private final Runnable saveChanges;
    private final boolean pvp = ClientGui.isPvp();
    private final boolean chinese = pvp && ClientGui.isChinese();
    private final int accent = pvp ? Theme.TEXT : ModuleCategory.OTHER.color();
    private final Text heading;
    private final Text emptyResults = label("没有匹配的物品", "No matching items");

    private List<Entry> results = List.of();
    private TextFieldWidget search;
    private Text selectedCount;
    private Entry scaleTarget;
    private ScaleSlider scaleSlider;
    private ButtonWidget resetScale;
    private boolean selectedOnly;
    private int scroll;
    private int columns;
    private int rows;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private int gridX;
    private int gridY;

    public ItemCounterScreen(Screen parent, List<Item> initialSelection, Consumer<List<Item>> onSave) {
        super(Text.literal("Item Counter"));
        this.parent = parent;
        heading = label("选择计数物品", "Select items to count");
        selected = new LinkedHashSet<>(initialSelection);
        itemScales = null;
        selectedArtifacts = null;
        artifactEntries = null;
        List<Item> original = List.copyOf(initialSelection);
        saveChanges = () -> {
            List<Item> items = List.copyOf(selected);
            if (!items.equals(original)) onSave.accept(items);
        };
    }

    public ItemCounterScreen(Screen parent, Map<Item, Integer> initialScales, Consumer<Map<Item, Integer>> onSave) {
        super(Text.literal("Drop Item Size"));
        this.parent = parent;
        heading = label("掉落物大小", "Drop Item Size");
        itemScales = new LinkedHashMap<>(initialScales);
        selected = itemScales.keySet();
        selectedArtifacts = null;
        artifactEntries = null;
        saveChanges = () -> {
            if (!itemScales.equals(initialScales)) onSave.accept(itemScales);
        };
    }

    public ItemCounterScreen(Screen parent, Set<String> initialSelection, int initialScale,
                             BiConsumer<Set<String>, Integer> onSave) {
        super(Text.literal("Artifact Drop Size"));
        this.parent = parent;
        heading = label("神器掉落放大", "Artifact Drop Size");
        selected = Set.of();
        itemScales = null;
        selectedArtifacts = new LinkedHashSet<>(initialSelection);
        artifactEntries = HopliteArtifactIds.IDS.stream().map(Entry::new).toList();
        artifactScale = initialScale;
        saveChanges = () -> {
            if (artifactScale != initialScale || !selectedArtifacts.equals(initialSelection)) {
                onSave.accept(selectedArtifacts, artifactScale);
            }
        };
    }

    @Override
    protected void init() {
        String query = search == null ? "" : search.getText();
        boolean scaling = itemScales != null || artifactEntries != null;
        int extraHeight = scaling ? SCALE_ROW_HEIGHT : 0;
        columns = Math.clamp((width - 38) / CELL_SIZE, 1, MAX_COLUMNS);
        rows = Math.clamp((height - 104 - extraHeight) / CELL_SIZE, 1, MAX_ROWS);
        panelWidth = Math.min(width - 12, Math.max(232, columns * CELL_SIZE + 32));
        panelHeight = rows * CELL_SIZE + 90 + extraHeight;
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        gridX = left + (panelWidth - columns * CELL_SIZE) / 2;
        gridY = top + 58;

        Text searchLabel = artifactEntries == null
            ? label("搜索物品名称或 ID", "Search item name or ID")
            : label("搜索神器名称或 ID", "Search artifact name or ID");
        search = new TextFieldWidget(textRenderer, left + 18, top + 34, panelWidth - 126, 20, searchLabel);
        search.setDrawsBackground(false);
        search.setEditableColor(Theme.TEXT);
        search.setPlaceholder(searchLabel);
        search.setMaxLength(128);
        search.setText(query);
        search.setChangedListener(value -> {
            scroll = 0;
            filter(value);
        });
        addDrawableChild(search);
        setInitialFocus(search);

        addDrawableChild(ButtonWidget.builder(toggleLabel(), button -> {
            selectedOnly = !selectedOnly;
            button.setMessage(toggleLabel());
            scroll = 0;
            filter(search.getText());
        }).dimensions(left + panelWidth - 92, top + 28, 80, 20).build());
        if (scaling) {
            int scaleY = gridY + rows * CELL_SIZE + 4;
            int sliderX = artifactEntries == null ? 36 : 12;
            scaleSlider = addDrawableChild(new ScaleSlider(left + sliderX, scaleY, panelWidth - sliderX - 84));
            resetScale = addDrawableChild(ButtonWidget.builder(label("还原", "Reset"), button -> {
                setTargetScale(DropItemScale.DEFAULT_PERCENT);
                scaleSlider.showPercent(DropItemScale.DEFAULT_PERCENT);
            }).dimensions(left + panelWidth - 76, scaleY, 64, 20).build());
            updateScaleControls();
        }
        addDrawableChild(ButtonWidget.builder(label("完成", "Done"), button -> close())
            .dimensions(left + panelWidth - 76, top + panelHeight - 26, 64, 20).build());
        updateSelectionLabel();
        filter(query);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        context.fill(0, 0, width, height, 0xA0000000);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        context.fill(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, pvp ? BORDER : accent);
        context.fill(left, top, left + panelWidth, top + panelHeight, Theme.PANEL);
        context.fill(left, top, left + panelWidth, top + 23, Theme.BASE);
        context.drawText(textRenderer, heading, left + 12, top + 8, Theme.TEXT, false);

        context.fill(left + 12, top + 28, left + panelWidth - 98, top + 48, FIELD);
        context.fill(left + 12, top + 47, left + panelWidth - 98, top + 48, search.isFocused() ? accent : BORDER);
        context.drawText(textRenderer, selectedCount, left + 12, top + panelHeight - 19, Theme.MUTED, false);

        int gridWidth = columns * CELL_SIZE;
        int gridHeight = rows * CELL_SIZE;
        context.fill(gridX, gridY, gridX + gridWidth, gridY + gridHeight, FIELD);
        Entry hovered = renderItems(context, mouseX, mouseY);
        renderScrollbar(context, gridWidth, gridHeight);
        if (scaleTarget != null) {
            int iconX = left + 12;
            int iconY = gridY + gridHeight + 4;
            context.fill(iconX, iconY, iconX + 20, iconY + 20, FIELD);
            context.drawItem(scaleTarget.stack(), iconX + 2, iconY + 2);
            if (mouseX >= iconX && mouseX < iconX + 20 && mouseY >= iconY && mouseY < iconY + 20) {
                hovered = scaleTarget;
            }
        }
        super.render(context, mouseX, mouseY, deltaTicks);
        if (hovered != null) context.drawItemTooltip(textRenderer, hovered.stack(), mouseX, mouseY);
    }

    private Entry renderItems(DrawContext context, int mouseX, int mouseY) {
        if (results.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, emptyResults, left + panelWidth / 2,
                gridY + (rows * CELL_SIZE - textRenderer.fontHeight) / 2, Theme.MUTED);
            return null;
        }

        int first = scroll * columns;
        int last = Math.min(results.size(), first + rows * columns);
        int hoveredIndex = indexAt(mouseX, mouseY);
        Entry hovered = null;
        for (int index = first; index < last; index++) {
            Entry entry = results.get(index);
            int cell = index - first;
            int x = gridX + cell % columns * CELL_SIZE;
            int y = gridY + cell / columns * CELL_SIZE;
            boolean tracked = isSelected(entry);
            if (index == hoveredIndex) hovered = entry;
            int fill = tracked ? accent & 0xFFFFFF | (index == hoveredIndex ? 0x60000000 : 0x40000000)
                : index == hoveredIndex ? 0xFF343842 : Theme.SURFACE;
            context.fill(x + 1, y + 1, x + CELL_SIZE - 1, y + CELL_SIZE - 1, fill);
            if (tracked) context.fill(x + 2, y + CELL_SIZE - 3, x + CELL_SIZE - 2, y + CELL_SIZE - 2, accent);
            if (entry == scaleTarget) context.drawStrokedRectangle(x + 1, y + 1, CELL_SIZE - 2, CELL_SIZE - 2, accent);
            context.drawItem(entry.stack(), x + 4, y + 4);
        }
        return hovered;
    }

    private void renderScrollbar(DrawContext context, int gridWidth, int gridHeight) {
        int maxScroll = maxScroll();
        if (maxScroll == 0) return;
        int x = gridX + gridWidth + 4;
        int thumbHeight = Math.max(12, gridHeight * rows / (rows + maxScroll));
        int thumbY = gridY + (gridHeight - thumbHeight) * scroll / maxScroll;
        context.fill(x, gridY, x + 3, gridY + gridHeight, FIELD);
        context.fill(x, thumbY, x + 3, thumbY + thumbHeight, accent);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        if (click.button() != 0) return false;
        int index = indexAt(click.x(), click.y());
        if (index < 0 || index >= results.size()) return false;
        Entry entry = results.get(index);
        if (itemScales != null) {
            scaleTarget = entry;
            updateScaleControls();
        } else {
            if (selectedArtifacts != null) {
                if (!selectedArtifacts.remove(entry.id)) selectedArtifacts.add(entry.id);
            } else if (!selected.remove(entry.item)) {
                selected.add(entry.item);
            }
            updateSelectionLabel();
            if (selectedOnly) filter(search.getText());
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (indexAt(mouseX, mouseY) < 0 || verticalAmount == 0) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        int step = (int) Math.copySign(Math.max(1, Math.abs(verticalAmount)), verticalAmount);
        scroll = Math.clamp(scroll - step, 0, maxScroll());
        return true;
    }

    private int indexAt(double mouseX, double mouseY) {
        double x = mouseX - gridX;
        double y = mouseY - gridY;
        if (x < 0 || x >= columns * CELL_SIZE || y < 0 || y >= rows * CELL_SIZE) return -1;
        return (scroll + (int) (y / CELL_SIZE)) * columns + (int) (x / CELL_SIZE);
    }

    private int maxScroll() {
        return Math.max(0, (results.size() + columns - 1) / columns - rows);
    }

    private void filter(String query) {
        String term = query.trim().toLowerCase(Locale.ROOT);
        List<Entry> entries = artifactEntries == null ? entries() : artifactEntries;
        if (term.isEmpty() && !selectedOnly) {
            results = entries;
        } else {
            List<Entry> matches = new ArrayList<>();
            for (Entry entry : entries) {
                if ((!selectedOnly || isSelected(entry))
                    && (entry.id.contains(term) || entry.name.contains(term))) {
                    matches.add(entry);
                }
            }
            results = matches;
        }
        scroll = Math.min(scroll, maxScroll());
    }

    private static List<Entry> entries() {
        Language language = Language.getInstance();
        if (catalogLanguage != language) {
            List<Entry> entries = new ArrayList<>();
            for (Item item : Registries.ITEM) {
                if (item != Items.AIR) {
                    entries.add(new Entry(item));
                }
            }
            catalog = List.copyOf(entries);
            catalogLanguage = language;
        }
        return catalog;
    }

    private Text toggleLabel() {
        if (itemScales != null && !selectedOnly) return label("仅看已调整", "Resized only");
        return selectedOnly ? label("显示全部", "Show all") : label("仅看已选", "Selected only");
    }

    private boolean isSelected(Entry entry) {
        return selectedArtifacts == null ? selected.contains(entry.item) : selectedArtifacts.contains(entry.id);
    }

    private void updateSelectionLabel() {
        int count = selectedArtifacts == null ? selected.size() : selectedArtifacts.size();
        selectedCount = itemScales == null
            ? label("已选 " + count + " 项", "Selected: " + count)
            : label("已调整 " + count + " 项", "Resized: " + count);
    }

    private int targetScale() {
        if (artifactEntries != null) return artifactScale;
        return scaleTarget == null ? DropItemScale.DEFAULT_PERCENT
            : itemScales.getOrDefault(scaleTarget.item, DropItemScale.DEFAULT_PERCENT);
    }

    private void updateScaleControls() {
        scaleSlider.active = artifactEntries != null || scaleTarget != null;
        int percent = targetScale();
        scaleSlider.showPercent(percent);
        resetScale.active = percent != DropItemScale.DEFAULT_PERCENT;
    }

    private void setTargetScale(int percent) {
        if (artifactEntries != null) {
            artifactScale = percent;
            resetScale.active = percent != DropItemScale.DEFAULT_PERCENT;
            return;
        }
        Item item = scaleTarget.item;
        boolean tracked = selected.contains(item);
        boolean custom = percent != DropItemScale.DEFAULT_PERCENT;
        if (custom) itemScales.put(item, percent);
        else itemScales.remove(item);
        resetScale.active = custom;
        if (tracked != custom) {
            updateSelectionLabel();
            if (selectedOnly) filter(search.getText());
        }
    }

    private Text label(String zh, String en) {
        if (chinese) return Text.literal(zh);
        return pvp ? AsiaFonts.ui(en) : AsiaFonts.lato(en);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        saveChanges.run();
        client.setScreen(parent);
    }

    private final class ScaleSlider extends SliderWidget {
        private static final int RANGE = DropItemScale.MAX_PERCENT - DropItemScale.MIN_PERCENT;

        private ScaleSlider(int x, int y, int width) {
            super(x, y, width, 20, Text.empty(), 0.0D);
        }

        private void showPercent(int percent) {
            value = (double) (percent - DropItemScale.MIN_PERCENT) / RANGE;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            if (artifactEntries != null) {
                setMessage(label("所选大小 " + percent() + "%", "Selected size " + percent() + "%"));
            } else {
                setMessage(scaleTarget == null ? label("选择一个物品", "Pick an item")
                    : label("大小 " + percent() + "%", "Size " + percent() + "%"));
            }
        }

        @Override
        protected void applyValue() {
            if (artifactEntries != null || scaleTarget != null) setTargetScale(percent());
        }

        private int percent() {
            return DropItemScale.MIN_PERCENT + (int) Math.round(value * RANGE);
        }
    }

    private static final class Entry {
        private final Item item;
        private final String id;
        private final String name;
        private ItemStack stack;

        private Entry(Item item) {
            this.item = item;
            this.id = Registries.ITEM.getId(item).toString();
            this.name = item.getName().getString().toLowerCase(Locale.ROOT);
        }

        private Entry(String artifactId) {
            this.item = null;
            this.id = artifactId;
            this.name = HopliteArtifactIds.displayName(artifactId).toLowerCase(Locale.ROOT);
        }

        private ItemStack stack() {
            if (stack == null) {
                stack = item == null ? HopliteArtifactIds.previewStack(id) : item.getDefaultStack();
            }
            return stack;
        }
    }
}
