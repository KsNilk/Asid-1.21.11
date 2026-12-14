package dev.asia.client.itemscale;

import dev.asia.client.AsiaClient;
import dev.asia.client.config.ClientConfig;
import dev.asia.client.mixin.itemscale.NbtComponentAccessor;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ModuleCategory;
import dev.asia.client.ui.ItemCounterScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtString;

import java.util.List;
import java.util.Set;

public final class ArtifactDropScale {
    public static final String MODULE_ID = "artifact_drop_scale";

    private static ClientModule module;
    private static Set<String> selectedIds = Set.of();
    private static int percent = DropItemScale.DEFAULT_PERCENT;

    private ArtifactDropScale() {
    }

    public static ClientModule createModule() {
        return new ClientModule(MODULE_ID, "Artifact Drop Size", "Resize selected dropped artifacts",
            ModuleCategory.OTHER, false);
    }

    public static void applyConfig(ClientModule configuredModule, ClientConfig config) {
        module = configuredModule;
        List<String> configuredIds = config.droppedArtifactIds;
        selectedIds = Set.copyOf(HopliteArtifactIds.IDS.stream()
            .filter(configuredIds::contains)
            .toList());
        percent = Math.clamp(config.droppedArtifactScale, DropItemScale.MIN_PERCENT, DropItemScale.MAX_PERCENT);
    }

    static float scaleFor(ItemStack stack) {
        if (module == null || !module.enabled() || selectedIds.isEmpty()) return 0.0F;

        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (data != null
            && ((NbtComponentAccessor) (Object) data).asid$getNbt().get("PublicBukkitValues") instanceof NbtCompound values
            && values.get("hoplite:civid") instanceof NbtString id
            && selectedIds.contains(id.value())) {
            return percent / 100.0F;
        }
        return 0.0F;
    }

    public static Screen picker(Screen parent) {
        AsiaClient client = AsiaClient.get();
        return new ItemCounterScreen(parent, selectedIds, percent, (ids, scale) -> {
            ClientConfig config = client.config();
            config.droppedArtifactIds = HopliteArtifactIds.IDS.stream().filter(ids::contains).toList();
            config.droppedArtifactScale = scale;
            applyConfig(module, config);
            client.saveConfig();
        });
    }
}
