package dev.asia.client.reachdisplay;

import dev.asia.client.AsiaClient;
import dev.asia.client.hud.AsiaHud;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttackRangeComponent;
import net.minecraft.component.type.PiercingWeaponComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.world.RaycastContext;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ReachDisplay {
    public static final String MODULE_ID = "reach_display";
    public static final float MIN_SCALE = 0.25F;
    public static final float MAX_SCALE = 5.0F;

    private static final String SCALE = "Scale";
    private static final String NUMBER_ONLY = "Number Only";
    private static final String REVERSE_ORDER = "Reverse Order";
    private static final String HIDE_ZERO = "Hide Zero";
    private static final String TEXT_SHADOW = "Text Shadow";
    private static final String BRACKETS = "Brackets";
    private static final String BRACKET_COLOR = "Bracket Color";
    private static final String BACKGROUND = "Background";
    private static final String STATIC_WIDTH = "Static Background Width";
    private static final String STATIC_HEIGHT = "Static Background Height";
    private static final String BACKGROUND_WIDTH = "Background Width";
    private static final String BACKGROUND_HEIGHT = "Background Height";
    private static final String BORDER = "Border";
    private static final String BORDER_THICKNESS = "Border Thickness";
    private static final String BORDER_COLOR = "Border Color";
    private static final String BACKGROUND_COLOR = "Background Color";
    private static final String TEXT_COLOR = "Text Color";

    private static final int CONFIRMATION_TICKS = 20;
    private static final int DISPLAY_TICKS = 80;
    private static final int PADDING = 2;
    private static final int BORDER_UNITS_PER_PIXEL = 10;
    private static final double EDITOR_DISTANCE = 2.95;
    private static final DecimalFormat DISTANCE_FORMAT = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));
    private static final Map<Entity, Attack> pendingAttacks = new IdentityHashMap<>();

    private static ClientModule module;
    private static List<ClientSetting> menuSettings;
    private static ClientWorld level;
    private static ClientPlayerEntity player;
    private static int displayedAttackTick;
    private static double displayedDistance = Double.NaN;

    private record Attack(double distance, int tick) {
    }

    private record Layout(String text, int textWidth, int textHeight, boolean brackets, boolean shadow, boolean background, int border,
                          int width, int height, float x, float y, float scale, float textScale) {
    }

    private ReachDisplay() {
    }

    public static ClientModule createModule() {
        return new ClientModule(MODULE_ID, "Reach Display", "Show the distance of your last confirmed hit on the HUD",
            ModuleCategory.COMBAT, false)
            .number(SCALE, "Scale of the reach display", 1, MIN_SCALE, MAX_SCALE, 0.01)
            .setting(NUMBER_ONLY, "Show only the distance value with a fitted box", false)
            .setting(REVERSE_ORDER, "Show Blocks: 2.95 instead of 2.95 blocks", false)
            .setting(HIDE_ZERO, "Hide the display before a hit and after it expires", false)
            .setting(TEXT_SHADOW, "Draw a shadow behind the reach text", true)
            .setting(BRACKETS, "Show brackets around the reach text", true)
            .color(BRACKET_COLOR, "Color of the brackets", 0xFFFFFFFF)
            .setting(BACKGROUND, "Draw a background behind the reach text", true)
            .setting(STATIC_WIDTH, "Keep the box width fixed as the distance changes", true)
            .setting(STATIC_HEIGHT, "Use a fixed height for the box", true)
            .number(BACKGROUND_WIDTH, "Fixed box width in pixels", 65, 40, 72, 1)
            .number(BACKGROUND_HEIGHT, "Fixed box height in pixels", 18, 10, 22, 1)
            .setting(BORDER, "Draw a border around the reach display", false)
            .number(BORDER_THICKNESS, "Border thickness in pixels", 0.5, 0.5, 3, 0.1)
            .color(BORDER_COLOR, "Color of the border", 0x9F000000)
            .color(BACKGROUND_COLOR, "Color of the background", 0x6F000000)
            .color(TEXT_COLOR, "Color of the reach text", 0xFFFFFFFF);
    }

    public static void initialize() {
        module = AsiaClient.get().modules().get(MODULE_ID);
        menuSettings = List.of(
            findSetting(HIDE_ZERO), findSetting(SCALE),
            ClientSetting.group("Reach Text", "Set the number format and text appearance",
                findSetting(NUMBER_ONLY), findSetting(REVERSE_ORDER), findSetting(TEXT_COLOR), findSetting(TEXT_SHADOW),
                findSetting(BRACKETS), findSetting(BRACKET_COLOR)),
            ClientSetting.group("Reach Box", "Set the background, border, and box size",
                findSetting(BACKGROUND), findSetting(BACKGROUND_COLOR), findSetting(BORDER),
                findSetting(BORDER_THICKNESS), findSetting(BORDER_COLOR), findSetting(STATIC_WIDTH),
                findSetting(BACKGROUND_WIDTH), findSetting(STATIC_HEIGHT), findSetting(BACKGROUND_HEIGHT)));
        ClientTickEvents.END_CLIENT_TICK.register(ReachDisplay::tick);
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
            Identifier.of(AsiaClient.MOD_ID, MODULE_ID), (context, tickCounter) -> renderHud(context));
    }

    public static List<ClientSetting> menuSettings() {
        return menuSettings;
    }

    public static List<ClientSetting> visibleGroupSettings(ClientSetting group) {
        boolean numberOnly = module.setting(NUMBER_ONLY, false);
        boolean background = module.setting(BACKGROUND, true);
        boolean border = module.setting(BORDER, false);
        boolean fixedSizeAvailable = !numberOnly && (background || border);
        return group.children().stream().filter(setting -> switch (setting.name()) {
            case REVERSE_ORDER, BRACKETS -> !numberOnly;
            case BRACKET_COLOR -> !numberOnly && module.setting(BRACKETS, true);
            case BACKGROUND_COLOR -> background;
            case BORDER_THICKNESS, BORDER_COLOR -> border;
            case STATIC_WIDTH, STATIC_HEIGHT -> fixedSizeAvailable;
            case BACKGROUND_WIDTH -> fixedSizeAvailable && module.setting(STATIC_WIDTH, true);
            case BACKGROUND_HEIGHT -> fixedSizeAvailable && module.setting(STATIC_HEIGHT, true);
            default -> true;
        }).toList();
    }

    private static void tick(MinecraftClient client) {
        if (!isEnabled() || client.world == null || client.player == null || client.player.isSpectator()) {
            reset(null, null);
        } else if (level != client.world || player != client.player) {
            reset(client.world, client.player);
        } else {
            pendingAttacks.values().removeIf(attack -> player.age - attack.tick() > CONFIRMATION_TICKS);
            if (player.age - displayedAttackTick >= DISPLAY_TICKS) displayedDistance = Double.NaN;
        }
    }

    private static void reset(ClientWorld currentLevel, ClientPlayerEntity currentPlayer) {
        level = currentLevel;
        player = currentPlayer;
        pendingAttacks.clear();
        displayedAttackTick = 0;
        displayedDistance = Double.NaN;
    }

    public static void recordAttack(PlayerEntity attacker, Entity target) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (attacker != client.player || !(client.crosshairTarget instanceof EntityHitResult hit) || hit.getEntity() != target
            || !prepareAttack(client)) return;

        Entity camera = client.getCameraEntity();
        double distance = (camera == null ? attacker : camera).getEyePos().distanceTo(hit.getPos());
        AttackRangeComponent range = attacker.getMainHandStack().get(DataComponentTypes.ATTACK_RANGE);
        double maximum = range == null ? attacker.getEntityInteractionRange() : range.getEffectiveMaxRange(attacker);
        rememberAttack(target, Math.min(distance, maximum));
    }

    public static void recordPiercingAttack() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!prepareAttack(client)) return;

        AttackRangeComponent range = player.getAttackRange();
        var eyePosition = player.getEyePos();
        float maximum = range.getEffectiveMaxRange(player);
        ProjectileUtil.collectPiercingCollisions(player, range, target -> PiercingWeaponComponent.canHit(player, target), RaycastContext.ShapeType.COLLIDER)
            .right().ifPresent(hits -> {
                for (EntityHitResult hit : hits) {
                    rememberAttack(hit.getEntity(), Math.min(eyePosition.distanceTo(hit.getPos()), maximum));
                }
            });
    }

    private static boolean prepareAttack(MinecraftClient client) {
        if (!isEnabled() || client.world == null || client.player == null || client.player.isSpectator()) return false;
        if (level != client.world || player != client.player) reset(client.world, client.player);
        return true;
    }

    private static void rememberAttack(Entity target, double distance) {
        Entity damagedEntity = target instanceof EnderDragonPart part ? part.owner : target;
        pendingAttacks.put(damagedEntity, new Attack(distance, player.age));
    }

    public static void confirmAttack(Entity target, DamageSource source) {
        Attack attack = pendingAttacks.get(target);
        if (attack == null || !isEnabled()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (level != client.world || player != client.player || player.age - attack.tick() > CONFIRMATION_TICKS) return;

        Entity directEntity = source.getSource();
        if (!source.isIn(DamageTypeTags.IS_PLAYER_ATTACK) || source.getAttacker() != player || (directEntity != null && directEntity != player)) return;

        displayedDistance = attack.distance();
        displayedAttackTick = attack.tick();
        pendingAttacks.remove(target);
    }

    public static float getScale() {
        if (isEnabled() && AsiaHud.isEditorMode()) return layout(MinecraftClient.getInstance(), EDITOR_DISTANCE).scale();
        return configuredScale();
    }

    private static float configuredScale() {
        double value = module == null ? 1 : module.number(SCALE, 1);
        return Double.isFinite(value) ? (float) value : 1.0F;
    }

    public static void setScale(float scale) {
        if (module != null) module.setNumber(SCALE, scale);
    }

    public static void renderEditor(DrawContext graphics) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (isEnabled() && AsiaHud.isEditorMode()) render(graphics, client.textRenderer, layout(client, EDITOR_DISTANCE));
    }

    public static float[] editorBounds(MinecraftClient client) {
        if (!isEnabled() || !AsiaHud.isEditorMode()) return null;
        Layout layout = layout(client, EDITOR_DISTANCE);
        return new float[]{layout.x(), layout.y(), layout.width() * layout.scale(), layout.height() * layout.scale()};
    }

    private static void renderHud(DrawContext graphics) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!isEnabled() || client.player == null || client.world == null || client.player.isSpectator()
            || AsiaHud.isEditorMode() || !AsiaClient.get().config().hudEnabled || client.options.hudHidden
            || client.getDebugHud().shouldShowDebugHud()
            || client.currentScreen != null && !(client.currentScreen instanceof ChatScreen)) return;
        double distance = level == client.world && player == client.player ? displayedDistance : Double.NaN;
        if (Double.isNaN(distance)) {
            if (module.setting(HIDE_ZERO, false)) return;
            distance = 0;
        }
        render(graphics, client.textRenderer, layout(client, distance));
    }

    private static Layout layout(MinecraftClient client, double distance) {
        String number = DISTANCE_FORMAT.format(distance);
        boolean numberOnly = module.setting(NUMBER_ONLY, false);
        String text = number;
        if (!numberOnly) text = module.setting(REVERSE_ORDER, false) ? "Blocks: " + number : number + " blocks";
        TextRenderer font = client.textRenderer;
        boolean brackets = !numberOnly && module.setting(BRACKETS, true);
        boolean shadow = module.setting(TEXT_SHADOW, true);
        boolean background = module.setting(BACKGROUND, true);
        int border = module.setting(BORDER, false)
            ? (int) Math.round(module.number(BORDER_THICKNESS, 0.5) * BORDER_UNITS_PER_PIXEL) : 0;
        boolean fixedSizeAvailable = !numberOnly && (background || border > 0);
        int inset = Math.max(PADDING, (int) Math.ceil(border / (float) BORDER_UNITS_PER_PIXEL) + 1);
        int shadowSize = shadow ? 1 : 0;
        // The vanilla glyphs used here have a trailing pixel of advance and two pixels below the ink in the line box.
        int textWidth = Math.max(1, font.getWidth(text) + (brackets ? font.getWidth("[") + font.getWidth("]") : 0) - 1 + shadowSize);
        int textHeight = font.fontHeight - 2 + shadowSize;
        int width = fixedSizeAvailable && module.setting(STATIC_WIDTH, true)
            ? (int) module.number(BACKGROUND_WIDTH, 65) : textWidth + inset * 2;
        int height = fixedSizeAvailable && module.setting(STATIC_HEIGHT, true)
            ? (int) module.number(BACKGROUND_HEIGHT, 18) : textHeight + inset * 2;
        float textScale = Math.min(1, Math.min((width - inset * 2) / (float) textWidth,
            (height - inset * 2) / (float) textHeight));
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();
        float scale = Math.min(configuredScale(), Math.min(Math.max(1, screenWidth) / (float) width,
            Math.max(1, screenHeight) / (float) height));
        float x = 2;
        float y = 16;
        double[] position = AsiaClient.get().config().hudPositions.get(MODULE_ID);
        if (position != null && position.length >= 2 && Double.isFinite(position[0]) && Double.isFinite(position[1])) {
            x = (float) position[0];
            y = (float) position[1];
        }
        x = Math.clamp(x, 0, Math.max(0, screenWidth - width * scale));
        y = Math.clamp(y, 0, Math.max(0, screenHeight - height * scale));
        return new Layout(text, textWidth, textHeight, brackets, shadow, background, border, width, height, x, y, scale, textScale);
    }

    private static void render(DrawContext graphics, TextRenderer font, Layout layout) {
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            pose.translate(layout.x(), layout.y());
            pose.scale(layout.scale(), layout.scale());
            int width = layout.width();
            int height = layout.height();
            if (layout.background()) {
                graphics.fill(0, 0, width, height, color(BACKGROUND_COLOR));
            }
            int thickness = layout.border();
            if (thickness > 0) {
                int borderColor = color(BORDER_COLOR);
                int right = width * BORDER_UNITS_PER_PIXEL;
                int bottom = height * BORDER_UNITS_PER_PIXEL;
                float borderScale = 1.0F / BORDER_UNITS_PER_PIXEL;
                pose.pushMatrix();
                pose.scale(borderScale, borderScale);
                graphics.fill(0, 0, right, thickness, borderColor);
                graphics.fill(0, bottom - thickness, right, bottom, borderColor);
                graphics.fill(0, thickness, thickness, bottom - thickness, borderColor);
                graphics.fill(right - thickness, thickness, right, bottom - thickness, borderColor);
                pose.popMatrix();
            }

            float textScale = layout.textScale();
            boolean shadow = layout.shadow();
            pose.translate((width - layout.textWidth() * textScale) / 2,
                (height - layout.textHeight() * textScale) / 2);
            pose.scale(textScale, textScale);
            int x = 0;
            if (layout.brackets()) {
                int bracketColor = color(BRACKET_COLOR);
                graphics.drawText(font, "[", 0, 0, bracketColor, shadow);
                x = font.getWidth("[");
                graphics.drawText(font, "]", x + font.getWidth(layout.text()), 0, bracketColor, shadow);
            }
            graphics.drawText(font, layout.text(), x, 0, color(TEXT_COLOR), shadow);
        } finally {
            pose.popMatrix();
        }
    }

    private static int color(String name) {
        return findSetting(name).color();
    }

    private static ClientSetting findSetting(String name) {
        for (ClientSetting setting : module.settings()) {
            if (setting.name().equals(name)) return setting;
        }
        throw new IllegalArgumentException("Unknown reach setting: " + name);
    }

    private static boolean isEnabled() {
        return module != null && module.enabled();
    }
}
