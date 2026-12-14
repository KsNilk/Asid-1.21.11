package dev.asia.client.itemscale;

import dev.asia.client.AsiaClient;
import dev.asia.client.config.ClientConfig;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ModuleCategory;
import dev.asia.client.ui.ItemCounterScreen;
import it.unimi.dsi.fastutil.objects.Reference2FloatOpenHashMap;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

public final class DropItemScale {
    public static final String MODULE_ID = "drop_item_scale";
    public static final int MIN_PERCENT = 25;
    public static final int DEFAULT_PERCENT = 100;
    public static final int MAX_PERCENT = 300;

    private static ClientModule module;
    private static Reference2FloatOpenHashMap<Item> renderScales;

    private DropItemScale() {
    }

    public static ClientModule createModule() {
        return new ClientModule(MODULE_ID, "Drop Item Size", "Resize selected dropped items",
            ModuleCategory.OTHER, false);
    }

    public static void applyConfig(ClientModule configuredModule, ClientConfig config) {
        module = configuredModule;
        updateRenderScales(readScales(config));
    }

    public static float scaleFor(ItemStack stack) {
        float artifactScale = ArtifactDropScale.scaleFor(stack);
        if (artifactScale > 0.0F) return artifactScale;

        Reference2FloatOpenHashMap<Item> scales = renderScales;
        return scales == null || !module.enabled() ? 1.0F : scales.getFloat(stack.getItem());
    }

    public static Screen picker(Screen parent) {
        AsiaClient client = AsiaClient.get();
        return new ItemCounterScreen(parent, readScales(client.config()), scales -> {
            Map<String, Integer> saved = new LinkedHashMap<>();
            scales.forEach((item, percent) -> saved.put(Registries.ITEM.getId(item).toString(), percent));
            client.config().droppedItemScales = saved;
            updateRenderScales(scales);
            client.saveConfig();
        });
    }

    private static Map<Item, Integer> readScales(ClientConfig config) {
        Map<Item, Integer> scales = new LinkedHashMap<>();
        config.droppedItemScales.forEach((key, percent) -> {
            if (key == null || percent == null || percent == DEFAULT_PERCENT) return;
            Identifier id = Identifier.tryParse(key);
            if (id == null) return;
            Item item = Registries.ITEM.get(id);
            if (item != Items.AIR) scales.put(item, Math.clamp(percent, MIN_PERCENT, MAX_PERCENT));
        });
        return scales;
    }

    private static void updateRenderScales(Map<Item, Integer> scales) {
        if (scales.isEmpty()) {
            renderScales = null;
            return;
        }
        Reference2FloatOpenHashMap<Item> lookup = new Reference2FloatOpenHashMap<>(scales.size());
        lookup.defaultReturnValue(1.0F);
        scales.forEach((item, percent) -> lookup.put(item, percent / 100.0F));
        renderScales = lookup;
    }
}
