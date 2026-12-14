package dev.asia.client.coolite;

import com.github.noamm9.nvgrenderer.helpers.NvgText;
import com.github.noamm9.nvgrenderer.nvg.Font;
import com.github.noamm9.nvgrenderer.nvg.NVG;
import dev.asia.client.AsiaClient;
import dev.asia.client.hud.AsiaHud;
import dev.asia.client.hud.HudScale;
import dev.asia.client.itemscale.HopliteArtifactIds;
import dev.asia.client.legendwatch.icons.LegendaryIcons;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.notification.AsiaNotificationManager;
import dev.asia.client.render.AsiaTextRenderer;
import dev.asia.client.ui.AsiaClickGuiScreen;
import dev.asia.client.ui.PvpClickGuiScreen;
import net.kztmc.mc.coolite.CooldownEntry;
import net.kztmc.mc.coolite.CooldownManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.system.MemoryStack;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class CooldownHud {
    private static final Font FONT = new Font("assets/asia/font/sf_ui_display.ttf");
    private static final int CELL_WIDTH = 20;
    private static final int CELL_STRIDE = 22;
    private static final int CELL_HEIGHT = 32;
    private static final int ICON_TILE = 64;
    private static final int ICON_COLUMNS = 8;
    private static final int FIRST_ATLAS_ROWS = 6;
    private static final Identifier ICON_ATLAS =
        Identifier.of("legendwatch", "textures/font/transparent_legendary_icons.png");
    private static final Identifier EXTRA_ICON_ATLAS =
        Identifier.of("legendwatch", "textures/font/transparent_legendary_icons_2.png");
    private static final Bridge BRIDGE = new Bridge();
    private static final Set<CooldownEntry> finishedCooldowns = Collections.newSetFromMap(new IdentityHashMap<>());
    private static RenderedCooldowns renderedCooldowns;
    private static boolean inWorld;

    private record Cooldown(String name, String itemId, int customModelData,
                            float progress, long remainingTicks) {
    }

    private record Layout(float x, float y, float width, float height, float scale, boolean leftward) {
    }

    private record RenderedCooldowns(List<Cooldown> cooldowns, Layout layout) {
    }

    private CooldownHud() {
    }

    public static void applyConfig() {
        AsiaClient client = AsiaClient.get();
        ClientModule module = client.modules().get("coolite");
        if (!client.config().values.containsKey("coolite.Scale")) module.setNumber("Scale", BRIDGE.scale());
        if (!client.config().values.containsKey("coolite.Direction")) {
            setting(module, "Direction").setOption(BRIDGE.leftward() ? "LEFT" : "RIGHT");
        }
        var window = MinecraftClient.getInstance().getWindow();
        double[] legacy = client.config().hudPositions.get("coolite");
        boolean savedPosition = legacy != null && legacy.length >= 2;
        if (!client.config().values.containsKey("coolite.Pos-X")) {
            module.setNumber("Pos-X", savedPosition && window.getScaledWidth() > 0
                ? legacy[0] * 1000.0D / window.getScaledWidth() : BRIDGE.offsetX());
        }
        if (!client.config().values.containsKey("coolite.Pos-Y")) {
            module.setNumber("Pos-Y", savedPosition && window.getScaledHeight() > 0
                ? legacy[1] * 1000.0D / window.getScaledHeight() : BRIDGE.offsetY());
        }
        if (savedPosition) {
            int count = activeCooldowns().size();
            layout(MinecraftClient.getInstance(), count == 0 ? 3 : count);
        }
        for (ClientSetting setting : module.settings()) {
            client.config().values.put("coolite." + setting.name(), setting.valueString());
        }
    }

    public static void setEditorPosition(float x, float y) {
        var window = MinecraftClient.getInstance().getWindow();
        if (window.getScaledWidth() <= 0 || window.getScaledHeight() <= 0) return;
        ClientModule module = AsiaClient.get().modules().get("coolite");
        int count = Math.max(1, displayedCooldowns().size());
        Layout layout = layout(MinecraftClient.getInstance(), count);
        float anchorX = x + (layout.leftward() ? (count - 1) * CELL_STRIDE * layout.scale() : 0);
        module.setNumber("Pos-X", anchorX * 1000.0D / window.getScaledWidth());
        module.setNumber("Pos-Y", y * 1000.0D / window.getScaledHeight());
    }

    public static void reset() {
        CooldownManager.COOLDOWNS.clear();
        finishedCooldowns.clear();
        beginFrame();
        inWorld = false;
    }

    public static void beginFrame() {
        renderedCooldowns = null;
    }

    public static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            if (inWorld) reset();
            return;
        }
        inWorld = true;
        updateFinishedCooldowns(AsiaClient.get().modules().isEnabled("coolite"));
    }

    private static void updateFinishedCooldowns(boolean enabled) {
        var entries = CooldownManager.COOLDOWNS.values();
        if (entries.isEmpty() && finishedCooldowns.isEmpty()) return;
        Set<String> activeNames = new HashSet<>();
        for (CooldownEntry cooldown : entries) {
            if (!cooldown.isFinished()) {
                activeNames.add(cooldown.name);
            } else if (finishedCooldowns.add(cooldown) && enabled) {
                String name = cooldownName(cooldown);
                int modelData = ((CooldownIconData) cooldown).asia$getCustomModelData();
                String artifact = artifactName(cooldown.name, cooldown.itemId, modelData);
                AsiaNotificationManager.success("Cooldown Ready", name, artifact != null ? artifact : name);
            }
        }
        // Keep completed siblings available for a late remove while a same-name timer is still active.
        entries.removeIf(cooldown -> finishedCooldowns.contains(cooldown) && !activeNames.contains(cooldown.name));
        finishedCooldowns.retainAll(entries);
    }

    private static String cooldownName(CooldownEntry cooldown) {
        String name = LegendaryIcons.getCanonicalName(cooldown.name);
        if (name != null) return name;
        if (containsFreezingChakram(cooldown.name) || containsFreezingChakram(cooldown.itemId)) {
            return "Freezing Chakram";
        }
        return cooldown.name;
    }

    private static boolean containsFreezingChakram(String value) {
        return value != null && value.toLowerCase(Locale.ROOT).contains("freezing chakram");
    }

    public static float[] bounds() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!visible(client)) return null;
        int count = displayedCooldowns().size();
        if (count == 0) return null;
        Layout layout = layout(client, count);
        return new float[]{layout.x(), layout.y(), layout.width(), layout.height()};
    }

    public static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!visible(client)) return;
        List<Cooldown> cooldowns = displayedCooldowns();
        if (cooldowns.isEmpty()) return;
        Layout layout = layout(client, cooldowns.size());
        renderedCooldowns = new RenderedCooldowns(cooldowns, layout);
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(layout.x(), layout.y());
        context.getMatrices().scale(layout.scale(), layout.scale());
        try {
            for (int index = 0; index < cooldowns.size(); index++) {
                Cooldown cooldown = cooldowns.get(index);
                int x = (layout.leftward() ? cooldowns.size() - 1 - index : index) * CELL_STRIDE;
                if (!circleStyle()) {
                    context.fill(x, 0, x + CELL_WIDTH, CELL_HEIGHT, 0x78010101);
                    context.fill(x + 2, 20, x + 18, 22, 0x88373737);
                    int barWidth = (int) (16 * MathHelper.clamp(1.0F - cooldown.progress(), 0.0F, 1.0F));
                    if (barWidth > 0) context.fill(x + 2, 20, x + 2 + barWidth, 22, accent());
                }
                drawIcon(context, cooldown, x + 2, 2);
            }
        } finally {
            context.getMatrices().popMatrix();
        }
    }

    public static void renderText(NVG nvg) {
        if (renderedCooldowns == null) return;
        List<Cooldown> cooldowns = renderedCooldowns.cooldowns();
        Layout layout = renderedCooldowns.layout();
        nvg.push();
        try {
            for (int index = 0; index < cooldowns.size(); index++) {
                Cooldown cooldown = cooldowns.get(index);
                int column = layout.leftward() ? cooldowns.size() - 1 - index : index;
                if (circleStyle()) {
                    drawCountdownRing(NVG.INSTANCE.getVg(),
                        layout.x() + (column * CELL_STRIDE + CELL_WIDTH * 0.5F) * layout.scale(),
                        layout.y() + 10.0F * layout.scale(), layout.scale(),
                        MathHelper.clamp(cooldown.progress(), 0.0F, 1.0F), accent());
                }
                String time = cooldown.remainingTicks() > 2000L ? Long.toString(cooldown.remainingTicks() / 20L)
                    : String.format(Locale.ROOT, "%.1f", cooldown.remainingTicks() / 20.0F);
                float size = 7.0F * layout.scale();
                float width = AsiaTextRenderer.width(time, size, FONT);
                float availableWidth = 18.0F * layout.scale();
                if (width > availableWidth) size *= availableWidth / width;
                AsiaTextRenderer.drawRow(time, layout.x() + (column * CELL_STRIDE + CELL_WIDTH * 0.5F) * layout.scale(),
                    layout.y() + 23 * layout.scale(), 9 * layout.scale(), new Color(220, 220, 220),
                    size, FONT, NvgText.Align.CENTER, false);
            }
        } finally {
            nvg.pop();
        }
    }

    private static void drawCountdownRing(long vg, float centerX, float centerY, float scale, float progress, int accent) {
        float radius = 8.8F * scale;
        float top = (float) (-Math.PI / 2.0D);
        float end = (float) (Math.PI * 1.5D);
        float head = MathHelper.lerp(progress, top, end);
        int alpha = accent & 0xFF000000;
        int middleColor = alpha | 0xF4BA55;
        int endColor = alpha | 0x61E6AD;
        int color = progress <= 0.5F
            ? ColorHelper.lerp(progress * 2.0F, accent, middleColor)
            : ColorHelper.lerp((progress - 0.5F) * 2.0F, middleColor, endColor);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            NVGColor trackColor = NVGColor.malloc(stack);
            NanoVG.nvgRGBA((byte) 105, (byte) 105, (byte) 105, (byte) 180, trackColor);
            NanoVG.nvgBeginPath(vg);
            NanoVG.nvgArc(vg, centerX, centerY, radius, top, end, NanoVG.NVG_CW);
            NanoVG.nvgStrokeColor(vg, trackColor);
            NanoVG.nvgStrokeWidth(vg, 0.85F * scale);
            NanoVG.nvgLineCap(vg, NanoVG.NVG_ROUND);
            NanoVG.nvgStroke(vg);

            NVGColor progressColor = NVGColor.malloc(stack);
            NanoVG.nvgRGBA((byte) (color >> 16), (byte) (color >> 8), (byte) color,
                (byte) (color >>> 24), progressColor);
            if (progress < 1.0F) {
                NanoVG.nvgBeginPath(vg);
                NanoVG.nvgArc(vg, centerX, centerY, radius, head, end, NanoVG.NVG_CW);
                NanoVG.nvgStrokeColor(vg, progressColor);
                NanoVG.nvgStroke(vg);
            }

            NanoVG.nvgBeginPath(vg);
            NanoVG.nvgCircle(vg, centerX + radius * (float) Math.cos(head),
                centerY + radius * (float) Math.sin(head), 1.1F * scale);
            NanoVG.nvgFillColor(vg, NanoVG.nvgRGBAf(1.0F, 1.0F, 1.0F, 1.0F, progressColor));
            NanoVG.nvgFill(vg);
        }
    }

    private static boolean visible(MinecraftClient client) {
        if (AsiaClient.get() == null || !AsiaClient.get().modules().isEnabled("coolite")
            || !AsiaClient.get().config().hudEnabled || client.world == null || client.player == null
            || client.options.hudHidden || client.getDebugHud().shouldShowDebugHud()) return false;
        return client.currentScreen == null || client.currentScreen instanceof ChatScreen
            || client.currentScreen instanceof AsiaClickGuiScreen || client.currentScreen instanceof PvpClickGuiScreen;
    }

    private static List<Cooldown> activeCooldowns() {
        return CooldownManager.COOLDOWNS.values().stream().filter(entry -> !entry.isFinished())
            .sorted(Comparator.comparing((CooldownEntry entry) -> entry.name).thenComparingLong(entry -> entry.duration))
            .map(entry -> new Cooldown(entry.name, entry.itemId,
                ((CooldownIconData) entry).asia$getCustomModelData(), entry.getProgress(), entry.getRemainingTicks()))
            .toList();
    }

    private static List<Cooldown> displayedCooldowns() {
        List<Cooldown> cooldowns = activeCooldowns();
        if (!cooldowns.isEmpty()) return cooldowns;
        MinecraftClient client = MinecraftClient.getInstance();
        if (!AsiaHud.isEditorMode() && !(client.currentScreen instanceof AsiaClickGuiScreen screen
            && screen.isModuleExpanded("coolite")) && !(client.currentScreen instanceof PvpClickGuiScreen pvpScreen
            && pvpScreen.isModuleExpanded("coolite"))) return cooldowns;
        return List.of(new Cooldown("Emerald Blade", "minecraft:diamond_sword", 0, 0.25F, 150L),
            new Cooldown("Golden Apple", "minecraft:golden_apple", 0, 0.5F, 100L),
            new Cooldown("Ender Pearl", "minecraft:ender_pearl", 0, 0.75F, 50L));
    }

    private static ClientSetting setting(ClientModule module, String name) {
        return module.settings().stream().filter(setting -> setting.name().equals(name)).findFirst().orElseThrow();
    }

    private static boolean circleStyle() {
        return "CIRCLE".equals(setting(AsiaClient.get().modules().get("coolite"), "Style").option());
    }

    private static int accent() {
        ClientSetting color = setting(AsiaClient.get().modules().get("coolite"), "Progress Color");
        return color == null ? 0xFF6F247F : color.color();
    }

    private static float screenPositionY(ClientModule module, float screenHeight) {
        return screenHeight * (float) module.number("Pos-Y", 100) / 1000.0F;
    }

    private static Layout layout(MinecraftClient client, int count) {
        float screenWidth = client.getWindow().getScaledWidth();
        float screenHeight = client.getWindow().getScaledHeight();
        ClientModule module = AsiaClient.get().modules().get("coolite");
        float width = (count - 1) * CELL_STRIDE + CELL_WIDTH;
        float scale = Math.min((float) module.number("Scale", 1.0D) * HudScale.get("coolite"),
            Math.min(screenWidth / width, screenHeight / CELL_HEIGHT));
        width *= scale;
        float height = CELL_HEIGHT * scale;
        boolean leftward = "LEFT".equals(setting(module, "Direction").option());
        double[] legacy = AsiaClient.get().config().hudPositions.get("coolite");
        if (legacy != null && legacy.length >= 2 && screenWidth > 0 && screenHeight > 0) {
            // Legacy coordinates describe the whole frame, not the first icon's anchor.
            float legacyX = MathHelper.clamp((float) legacy[0], 0, Math.max(0, screenWidth - width));
            float legacyY = MathHelper.clamp((float) legacy[1], 0, Math.max(0, screenHeight - height));
            float anchorX = legacyX + (leftward ? (count - 1) * CELL_STRIDE * scale : 0);
            module.setNumber("Pos-X", anchorX * 1000.0D / screenWidth);
            module.setNumber("Pos-Y", legacyY * 1000.0D / screenHeight);
            AsiaClient.get().config().values.put("coolite.Pos-X", setting(module, "Pos-X").valueString());
            AsiaClient.get().config().values.put("coolite.Pos-Y", setting(module, "Pos-Y").valueString());
            AsiaClient.get().config().hudPositions.remove("coolite");
        }
        float x = screenWidth * (float) module.number("Pos-X", 100) / 1000.0F
            - (leftward ? (count - 1) * CELL_STRIDE * scale : 0);
        float y = screenPositionY(module, screenHeight);
        return new Layout(MathHelper.clamp(x, 0, Math.max(0, screenWidth - width)),
            MathHelper.clamp(y, 0, Math.max(0, screenHeight - height)), width, height, scale, leftward);
    }

    private static String artifactName(String name, String itemId, int customModelData) {
        String strippedName = Formatting.strip(name);
        if ("Evoker Hand".equalsIgnoreCase(strippedName)) return "Evoker Wand";
        String translatedName = LegendaryIcons.findNameByTranslationKey(strippedName);
        String artifact = translatedName != null ? translatedName : LegendaryIcons.findLocalizedCanonicalName(strippedName);
        return artifact != null ? artifact : HopliteArtifactIds.findNameByModel(itemId, customModelData);
    }

    private static void drawIcon(DrawContext context, Cooldown cooldown, int x, int y) {
        String artifact = artifactName(cooldown.name(), cooldown.itemId(), cooldown.customModelData());
        int index = LegendaryIcons.iconIndex(artifact);
        if (index < 0) {
            context.drawItem(itemStack(cooldown.itemId(), cooldown.customModelData()), x, y);
            return;
        }
        int firstAtlasSize = ICON_COLUMNS * FIRST_ATLAS_ROWS;
        boolean extra = index >= firstAtlasSize;
        int tile = extra ? index - firstAtlasSize : index;
        int u = tile % ICON_COLUMNS * ICON_TILE;
        int v = tile / ICON_COLUMNS * ICON_TILE;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, extra ? EXTRA_ICON_ATLAS : ICON_ATLAS,
            x, y, u, v, 16, 16, ICON_TILE, ICON_TILE, ICON_COLUMNS * ICON_TILE,
            (extra ? 1 : FIRST_ATLAS_ROWS) * ICON_TILE);
    }

    private static ItemStack itemStack(String itemId, int customModelData) {
        String normalized = itemId.toLowerCase(Locale.ROOT);
        if (!normalized.contains(":")) normalized = "minecraft:" + normalized;
        Identifier id = Identifier.tryParse(normalized);
        Item item = id == null ? Items.DIAMOND_SWORD : Registries.ITEM.get(id);
        ItemStack stack = new ItemStack(item == null || item == Items.AIR ? Items.DIAMOND_SWORD : item);
        if (customModelData != 0) {
            stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
                new CustomModelDataComponent(List.of((float) customModelData), List.of(), List.of(), List.of()));
        }
        return stack;
    }

    private static final class Bridge {
        private final Object config;
        private final Field offsetX;
        private final Field offsetY;
        private final Field scale;
        private final Field direction;

        private Bridge() {
            try {
                Class<?> configClass = Class.forName("net.kztmc.mc.coolite.CooliteConfig");
                config = configClass.getMethod("get").invoke(null);
                offsetX = configClass.getField("offsetX");
                offsetY = configClass.getField("offsetY");
                scale = configClass.getField("scale");
                direction = configClass.getField("direction");
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Cannot initialize the bundled Coolite integration", exception);
            }
        }

        private float scale() {
            try {
                return scale.getFloat(config);
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException(exception);
            }
        }

        private int offsetX() {
            try {
                return offsetX.getInt(config);
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException(exception);
            }
        }

        private int offsetY() {
            try {
                return offsetY.getInt(config);
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException(exception);
            }
        }

        private boolean leftward() {
            try {
                return "L".equals(direction.get(config));
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException(exception);
            }
        }
    }
}
