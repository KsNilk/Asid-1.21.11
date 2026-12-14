package dev.asia.client.hud;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import dev.asia.client.ping.PingDisplay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.util.math.MathHelper;

import java.util.List;

public final class PlayerListPosition {
    private static final int TOP = 9;

    private record Layout(int left, int width, int height) {
    }

    private PlayerListPosition() {
    }

    public static void transform(DrawContext context, int screenWidth) {
        ClientModule module = module();
        Layout layout = measure(MinecraftClient.getInstance(), screenWidth, module);
        if (layout == null) return;
        int screenHeight = context.getScaledWindowHeight();
        float scale = fitScale(layout, screenWidth, screenHeight);
        float[] bounds = bounds(layout, module, screenWidth, screenHeight, scale);
        context.getMatrices().translate(bounds[0], bounds[1]).scale(scale, scale).translate(-layout.left(), -TOP);
    }

    public static float[] bounds() {
        MinecraftClient client = MinecraftClient.getInstance();
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();
        ClientModule module = module();
        Layout layout = measure(client, screenWidth, module);
        return layout == null ? null : bounds(layout, module, screenWidth, screenHeight,
            fitScale(layout, screenWidth, screenHeight));
    }

    public static void setPosition(float x, float y) {
        MinecraftClient client = MinecraftClient.getInstance();
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();
        ClientModule module = module();
        Layout layout = measure(client, screenWidth, module);
        if (layout == null) return;
        float scale = fitScale(layout, screenWidth, screenHeight);
        float width = layout.width() * scale;
        float height = layout.height() * scale;
        float left = clampPosition(x, screenWidth, width);
        float top = clampPosition(y, screenHeight, height);
        module.setNumber("Pos-X", left - defaultLeft(screenWidth, width));
        module.setNumber("Pos-Y", top + 1.0F);
    }

    public static void renderPreview(DrawContext context) {
        HopliteKillsHud.render(context, context.getScaledWindowWidth(), true);
    }

    private static Layout measure(MinecraftClient client, int screenWidth, ClientModule module) {
        var connection = client.getNetworkHandler();
        if (client.world == null || client.player == null || connection == null || module == null || !module.enabled()) {
            return null;
        }
        List<PlayerListEntry> entries = HopliteKillsHud.entries();
        if (entries.isEmpty()) return null;

        int columns = (entries.size() + 9) / 10;
        int rows = (entries.size() + columns - 1) / columns;
        int widestName = 0;
        var playerList = client.inGameHud.getPlayerListHud();
        for (PlayerListEntry entry : entries) {
            widestName = Math.max(widestName, client.textRenderer.getWidth(playerList.getPlayerName(entry)));
        }
        boolean showsHeads = client.isInSingleplayer() || connection.getConnection().isEncrypted();
        int entryWidth = widestName + 13 + (showsHeads ? 9 : 0)
            + PingDisplay.extraWidth(entries) + HopliteKillsHud.extraCountWidth(entries);
        int columnWidth = Math.max(1, Math.min(columns * entryWidth, screenWidth - 50) / columns);
        int listWidth = columnWidth * columns + (columns - 1) * 5;
        int halfWidth = listWidth / 2 + 1;
        return new Layout(screenWidth / 2 - halfWidth, halfWidth * 2, rows * 9 + 1);
    }

    private static float[] bounds(Layout layout, ClientModule module, int screenWidth, int screenHeight, float scale) {
        float width = layout.width() * scale;
        float height = layout.height() * scale;
        float x = defaultLeft(screenWidth, width) + (float) module.number("Pos-X", 0.0D);
        float y = (float) module.number("Pos-Y", 10.0D) - 1.0F;
        return new float[]{clampPosition(x, screenWidth, width), clampPosition(y, screenHeight, height), width, height};
    }

    private static float fitScale(Layout layout, int screenWidth, int screenHeight) {
        return Math.min(HudScale.get(HopliteKillsHud.MODULE_ID),
            Math.min(screenWidth / (float) layout.width(), screenHeight / (float) layout.height()));
    }

    private static float defaultLeft(int screenWidth, float width) {
        return screenWidth / 2 - width * 0.5F;
    }

    private static float clampPosition(float position, int screenSize, float size) {
        return MathHelper.clamp(position, 0.0F, Math.max(0.0F, screenSize - size));
    }

    private static ClientModule module() {
        AsiaClient asia = AsiaClient.get();
        return asia == null ? null : asia.modules().get(HopliteKillsHud.MODULE_ID);
    }
}
