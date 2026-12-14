package dev.asia.client.hud;

import dev.asia.client.AsiaClient;
import dev.asia.client.itemcounter.ItemCounterHud;
import dev.asia.client.reachdisplay.ReachDisplay;
import net.minecraft.util.math.MathHelper;

public final class HudScale {
    static final float MIN = 0.5F;
    static final float MAX = 3.0F;

    private HudScale() {
    }

    public static float get(String id) {
        if (ItemCounterHud.isEditorElement(id)) return ItemCounterHud.getEditorScale(id);
        if (ReachDisplay.MODULE_ID.equals(id)) return ReachDisplay.getScale();
        AsiaClient asia = AsiaClient.get();
        Float scale = asia == null ? null : asia.config().hudScales.get(id);
        return scale == null || !Float.isFinite(scale) ? 1.0F : MathHelper.clamp(scale, MIN, MAX);
    }

    public static void set(String id, float scale) {
        if (ItemCounterHud.isEditorElement(id)) {
            ItemCounterHud.setEditorScale(id, scale);
        } else if (ReachDisplay.MODULE_ID.equals(id)) {
            ReachDisplay.setScale(scale);
        } else {
            AsiaClient.get().config().hudScales.put(id, scale);
        }
    }
}
