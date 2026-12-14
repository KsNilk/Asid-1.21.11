package dev.asia.client.ui;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.github.noamm9.nvgrenderer.nvg.Font;
import com.github.noamm9.nvgrenderer.nvg.NVG;
import com.github.noamm9.nvgrenderer.nvg.NVGPIP;
import dev.asia.client.AsiaClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class AsidTitleScreen extends Screen {
    static final String LOGO_IMAGE = "assets/asia/textures/client/logo.png";
    private static final String RELEASE_DATE = AsiaClient.RELEASE_DATE;
    private static final String SETTINGS_ICON = "assets/asia/textures/client/icon/options.png";
    private static final String LANGUAGE_ICON = "assets/asia/textures/client/icon/language.png";
    private static final String CLOSE_ICON = "assets/asia/textures/client/icon/close.png";
    private static final int ASTOLFO_INDEX = ThreadLocalRandom.current().nextInt(1, 4);
    private static final String ASTOLFO = "assets/asia/textures/client/astolfos/" + ASTOLFO_INDEX + ".png";
    private static final int ASTOLFO_HEIGHT = 75;
    private static final float ASTOLFO_WIDTH = ASTOLFO_HEIGHT * switch (ASTOLFO_INDEX) {
        case 2 -> 230.0F / 422.0F;
        case 3 -> 230.0F / 242.0F;
        default -> 250.0F / 353.0F;
    };
    private static final Font UI_FONT = new Font("assets/asia/font/sf_ui_display.ttf");

    private final List<HitTarget> targets = new ArrayList<>();
    private final TitleScreen background = new TitleScreen(false);

    public AsidTitleScreen() {
        super(Text.literal("Asid Client"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        targets.clear();
        if (client.getOverlay() != null) {
            context.fill(0, 0, width, height, 0xFF000000);
            return;
        }

        background.width = width;
        background.height = height;
        background.renderBackground(context, mouseX, mouseY, deltaTicks);
        context.fill(0, 0, width, height, 0x18000000);
        renderChangelog(context, mouseX, mouseY);
        NVGPIP.drawNVG(context, () -> renderNvg(mouseX, mouseY));
    }

    private void renderNvg(int mouseX, int mouseY) {
        NVG nvg = NVG.INSTANCE;
        nvg.image(ASTOLFO, width - ASTOLFO_WIDTH - 7, height - ASTOLFO_HEIGHT - 20,
            ASTOLFO_WIDTH, ASTOLFO_HEIGHT, 0.0F);
        renderLogo(nvg);
        renderTopBar(nvg, mouseX, mouseY);
        renderMainButtons(nvg, mouseX, mouseY);
        renderFooter(nvg);
    }

    private void renderLogo(NVG nvg) {
        int logoX = width / 2 - 38;
        int logoY = height / 2 - height / 3;
        nvg.image(LOGO_IMAGE, logoX, logoY, 76, 75, 0.0F);
    }

    private void renderTopBar(NVG nvg, int mouseX, int mouseY) {
        int right = width - 10;
        String[] labels = {"Exit", "Options", "Language"};
        String[] icons = {CLOSE_ICON, SETTINGS_ICON, LANGUAGE_ICON};

        for (int index = 0; index < labels.length; index++) {
            float textWidth = width(labels[index], 9.2F, UI_FONT);
            int itemWidth = Math.round(textWidth + 32.0F);
            int x = right - itemWidth;
            boolean hovered = inside(mouseX, mouseY, x, 3, itemWidth, 29);

            nvg.image(icons[index], x + 8, 8, 12, 12, 0.0F);
            drawText(
                labels[index],
                x + 24,
                10,
                hovered ? Color.WHITE : new Color(205, 205, 205),
                9.2F,
                UI_FONT,
                false
            );

            final int actionIndex = index;
            targets.add(new HitTarget(x, 3, itemWidth, 29, () -> onTopAction(actionIndex)));
            right = x - 8;
        }
    }

    private void renderMainButtons(NVG nvg, int mouseX, int mouseY) {
        int x = width / 2 - 65;
        int y = height / 2 - 90 + 110;
        String[] labels = {"SINGLEPLAYER", "MULTIPLAYER", "CLIENT MENU"};

        for (int index = 0; index < labels.length; index++) {
            boolean hovered = inside(mouseX, mouseY, x, y, 130, 19);
            nvg.rect(x, y, 130, 19, new Color(0, 0, 0, hovered ? 154 : 112), 0.0F);
            drawText(
                labels[index],
                x + 65.0F,
                y + 6.2F,
                hovered ? Color.WHITE : new Color(226, 226, 226),
                9.0F,
                UI_FONT,
                NvgText.Align.CENTER,
                false
            );
            final int actionIndex = index;
            targets.add(new HitTarget(x, y, 130, 19, () -> onMainAction(actionIndex)));
            y += 21;
        }
    }

    private void renderChangelog(DrawContext context, int mouseX, int mouseY) {
        int titleWidth = client.textRenderer.getWidth("Changelog");
        boolean hovered = inside(mouseX, mouseY, 0, 0, titleWidth + 8, 15);
        int titleColor = hovered ? 0xFFFFFFFF : 0xFFE8E8E8;

        context.drawTextWithShadow(
            client.textRenderer,
            AsiaFonts.bit("Changelog"),
            3,
            2,
            titleColor
        );

        if (!hovered) {
            return;
        }

        drawScaledText(context, AsiaFonts.bit("Release " + RELEASE_DATE), 6, 15, 0.5F, 0xFFD0D0D0);
        String[] lines = {
            "Added Particle Changer for Minecraft 1.21.11",
        };

        for (int index = 0; index < lines.length; index++) {
            int y = 27 + index * 10;
            context.fill(8, y + 1, 11, y + 4, 0xFFB7E36E);
            drawScaledText(context, AsiaFonts.bit(lines[index]), 15, y, 0.5F, 0xFFE6E6E6);
        }
    }

    private void drawScaledText(DrawContext context, Text text, float x, float y, float scale, int color) {
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(x, y);
        context.getMatrices().scale(scale, scale);
        context.drawTextWithShadow(client.textRenderer, text, 0, 0, color);
        context.getMatrices().popMatrix();
    }

    private void renderFooter(NVG nvg) {
        String left = "Asid Client (" + RELEASE_DATE + ")";
        String right = "Welcome, " + client.getSession().getUsername();
        drawText(left, 7, height - 8, new Color(202, 202, 202), 8.0F, UI_FONT, false);
        drawText(right, width - 7, height - 8, new Color(235, 235, 235), 8.0F, UI_FONT, NvgText.Align.RIGHT, false);
    }

    private void onMainAction(int index) {
        switch (index) {
            case 0 -> client.setScreen(new AsiaSelectWorldScreen(this));
            case 1 -> client.setScreen(new MultiplayerScreen(this));
            case 2 -> client.setScreen(ClientGui.create(this));
        }
    }

    private void onTopAction(int index) {
        switch (index) {
            case 0 -> client.scheduleStop();
            case 1 -> client.setScreen(new OptionsScreen(this, client.options));
            case 2 -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager()));
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0) {
            for (int index = targets.size() - 1; index >= 0; index--) {
                HitTarget target = targets.get(index);
                if (target.contains((int) click.x(), (int) click.y())) {
                    target.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static void drawText(String value, float x, float y, Color color, float size, Font font, boolean shadow) {
        NvgText.INSTANCE.draw(value, x, y, color, size, font, NvgText.Align.LEFT, shadow);
    }

    private static void drawText(String value, float x, float y, Color color, float size, Font font, NvgText.Align align, boolean shadow) {
        NvgText.INSTANCE.draw(value, x, y, color, size, font, align, shadow);
    }

    private static float width(String value, float size, Font font) {
        return NvgText.INSTANCE.width(value, size, font);
    }

    private static boolean inside(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private record HitTarget(int x, int y, int width, int height, Runnable action) {
        private boolean contains(int mouseX, int mouseY) {
            return inside(mouseX, mouseY, x, y, width, height);
        }
    }
}
