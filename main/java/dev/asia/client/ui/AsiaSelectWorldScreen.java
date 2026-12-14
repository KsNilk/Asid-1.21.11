package dev.asia.client.ui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;

public final class AsiaSelectWorldScreen extends SelectWorldScreen {
    private static final int BACKGROUND = 0xFF080808;
    public AsiaSelectWorldScreen(Screen parent) {
        super(parent);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        context.fill(0, 0, width, height, BACKGROUND);
    }

}
