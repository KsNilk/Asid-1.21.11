package dev.asia.client.armorstatus;

import dev.asia.client.AsiaClient;
import dev.asia.client.attackindicator.AttackIndicatorSettings;
import dev.asia.client.hud.AsiaHud;
import dev.asia.client.hud.HudScale;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public final class ArmorStatusHud {
    public static final String MODULE_ID = "armor_status";
    private static final Identifier HOTBAR = Identifier.ofVanilla("hud/hotbar");
    private static final int HOTBAR_WIDTH = 182;
    private static final int HOTBAR_SLOT_STEP = 20;
    private static final int SLOT_SIZE = 22;
    private static final int ITEM_SIZE = 16;
    private static final int ICON_PADDING = 3;
    private static final int TEXT_GAP = 2;
    private static final int SCREEN_MARGIN = 2;
    private static final int HOTBAR_GAP = 7;
    private static final int OFFHAND_WIDTH = 29;
    private static final int ATTACK_INDICATOR_WIDTH = 18;
    private static final int STATUS_BAR_SPACE = 64;
    private static final Equipment[] EQUIPMENT = {
        new Equipment(EquipmentSlot.MAINHAND, example(Items.DIAMOND_SWORD, 72), null),
        new Equipment(EquipmentSlot.HEAD, example(Items.DIAMOND_HELMET, 86), emptyIcon("helmet")),
        new Equipment(EquipmentSlot.CHEST, example(Items.DIAMOND_CHESTPLATE, 63), emptyIcon("chestplate")),
        new Equipment(EquipmentSlot.LEGS, example(Items.DIAMOND_LEGGINGS, 41), emptyIcon("leggings")),
        new Equipment(EquipmentSlot.FEET, example(Items.DIAMOND_BOOTS, 24), emptyIcon("boots")),
        new Equipment(EquipmentSlot.OFFHAND, example(Items.SHIELD, 54), emptyIcon("shield"))
    };

    private static ArmorStatusHud hud;

    private final ClientModule module;
    private final ClientSetting style;
    private final ClientSetting layout;
    private final ClientSetting durability;
    private final ClientSetting durabilityBar;
    private final ClientSetting mainHand;
    private final ClientSetting offHand;
    private final ClientSetting hideEmptySlots;
    private final ClientSetting itemCount;

    private record Equipment(EquipmentSlot slot, ItemStack preview, Identifier emptyIcon) {
    }

    private record Slot(ItemStack stack, Identifier emptyIcon, String label, int labelWidth, int reservedLabelWidth) {
    }

    private record Layout(List<Slot> slots, float x, float y, float scale, int width, int height,
                          int textHeight, boolean hotbar, boolean vertical) {
    }

    private ArmorStatusHud(ClientModule module) {
        this.module = module;
        style = setting("Style");
        layout = setting("Layout");
        durability = setting("Durability");
        durabilityBar = setting("Durability Bar");
        mainHand = setting("Main Hand");
        offHand = setting("Off Hand");
        hideEmptySlots = setting("Hide Empty Slots");
        itemCount = setting("Item Count");
    }

    public static void initialize() {
        hud = new ArmorStatusHud(AsiaClient.get().modules().get(MODULE_ID));
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,
            Identifier.of(AsiaClient.MOD_ID, MODULE_ID), (context, tickCounter) -> renderHud(context));
    }

    private ClientSetting setting(String name) {
        return module.settings().stream().filter(setting -> setting.name().equals(name)).findFirst().orElseThrow();
    }

    private static void renderHud(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!available(client) || AsiaHud.isEditorMode() || client.player.isSpectator()
            || client.options.hudHidden || client.getDebugHud().shouldShowDebugHud()
            || !AsiaClient.get().config().hudEnabled
            || client.currentScreen != null && !(client.currentScreen instanceof ChatScreen)) return;
        hud.render(context, client, false);
    }

    public static void renderEditor(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (available(client) && AsiaHud.isEditorMode()) hud.render(context, client, true);
    }

    public static float[] editorBounds(MinecraftClient client) {
        if (!available(client) || !AsiaHud.isEditorMode()) return null;
        Layout frame = hud.layout(client, true);
        return frame == null ? null : new float[]{frame.x(), frame.y(), frame.width() * frame.scale(), frame.height() * frame.scale()};
    }

    private static boolean available(MinecraftClient client) {
        return hud != null && hud.module.enabled() && client.world != null && client.player != null;
    }

    private Layout layout(MinecraftClient client, boolean editing) {
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();
        if (screenWidth < 1 || screenHeight < 1) return null;

        boolean hotbar = style.option().equals("HOTBAR");
        boolean vertical = layout.option().equals("VERTICAL");
        boolean hideEmpty = hideEmptySlots.enabled();
        List<Slot> slots = slots(client.player, client.textRenderer, hideEmpty, false);
        if (editing && slots.stream().allMatch(slot -> slot.stack().isEmpty())) {
            slots = slots(client.player, client.textRenderer, hideEmpty, true);
        }
        if (slots.isEmpty()) return null;

        int widestLabel = 0;
        for (Slot slot : slots) widestLabel = Math.max(widestLabel, slot.reservedLabelWidth());
        int textHeight = !vertical && widestLabel > 0 ? client.textRenderer.fontHeight + TEXT_GAP : 0;
        int width = vertical ? SLOT_SIZE + (widestLabel == 0 ? 0 : widestLabel + TEXT_GAP + 1)
            : hotbar ? slots.size() * HOTBAR_SLOT_STEP + 2 : slots.size() * SLOT_SIZE;
        int height = vertical ? slots.size() * (hotbar ? HOTBAR_SLOT_STEP : SLOT_SIZE) + (hotbar ? 2 : 0)
            : SLOT_SIZE + textHeight;
        float scale = Math.min(HudScale.get(MODULE_ID), Math.min(screenWidth / (float) width, screenHeight / (float) height));
        float displayWidth = width * scale;
        float displayHeight = height * scale;

        float x = screenWidth / 2 + HOTBAR_WIDTH / 2 + HOTBAR_GAP + hotbarSideSpace(client);
        float y = screenHeight - displayHeight;
        if (x + displayWidth > screenWidth - SCREEN_MARGIN) {
            x = screenWidth - SCREEN_MARGIN - displayWidth;
            y -= STATUS_BAR_SPACE;
        }
        double[] saved = AsiaClient.get().config().hudPositions.get(MODULE_ID);
        if (saved != null && saved.length >= 2 && Double.isFinite(saved[0]) && Double.isFinite(saved[1])) {
            x = (float) saved[0];
            y = (float) saved[1];
        }
        x = Math.clamp(x, 0.0F, Math.max(0.0F, screenWidth - displayWidth));
        y = Math.clamp(y, 0.0F, Math.max(0.0F, screenHeight - displayHeight));
        return new Layout(slots, x, y, scale, width, height, textHeight, hotbar, vertical);
    }

    private static int hotbarSideSpace(MinecraftClient client) {
        if (client.player.getMainArm() == Arm.LEFT) {
            return client.player.getOffHandStack().isEmpty() ? 0 : OFFHAND_WIDTH;
        }
        boolean indicatorOnHotbar = AttackIndicatorSettings.isEnabled()
            ? AttackIndicatorSettings.get().style == AttackIndicatorSettings.Style.VANILLA_HOTBAR
            : client.options.getAttackIndicator().getValue() == AttackIndicator.HOTBAR;
        return indicatorOnHotbar ? ATTACK_INDICATOR_WIDTH : 0;
    }

    private List<Slot> slots(PlayerEntity player, TextRenderer font, boolean hideEmpty, boolean preview) {
        List<Slot> slots = new ArrayList<>(EQUIPMENT.length);
        String durabilityMode = durability.option();
        for (Equipment equipment : EQUIPMENT) {
            EquipmentSlot slot = equipment.slot();
            if ((slot == EquipmentSlot.MAINHAND && !mainHand.enabled())
                || (slot == EquipmentSlot.OFFHAND && !offHand.enabled())) continue;
            ItemStack stack = preview ? equipment.preview() : player.getEquippedStack(slot);
            if (hideEmpty && stack.isEmpty()) continue;
            String label = durabilityLabel(stack, durabilityMode);
            int labelWidth = label.isEmpty() ? 0 : font.getWidth(label);
            int reservedWidth = label.isEmpty() ? 0 : font.getWidth(durabilityMode.equals("PERCENT")
                ? "100%" : Integer.toString(stack.getMaxDamage()));
            slots.add(new Slot(stack, equipment.emptyIcon(), label, labelWidth, Math.max(labelWidth, reservedWidth)));
        }
        return slots;
    }

    private static String durabilityLabel(ItemStack stack, String mode) {
        if (mode.equals("OFF") || !stack.isDamageable()) return "";
        int max = stack.getMaxDamage();
        if (max <= 0) return "";
        int remaining = Math.clamp(max - stack.getDamage(), 0, max);
        return mode.equals("PERCENT") ? Math.round(100.0 * remaining / max) + "%" : Integer.toString(remaining);
    }

    private void render(DrawContext context, MinecraftClient client, boolean editing) {
        Layout frame = layout(client, editing);
        if (frame == null) return;

        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(frame.x(), frame.y());
            matrices.scale(frame.scale(), frame.scale());
            boolean joined = frame.hotbar() && !frame.vertical();
            int step = frame.hotbar() ? HOTBAR_SLOT_STEP : SLOT_SIZE;
            if (joined) drawHotbar(context, 0, frame.textHeight(), frame.slots().size());

            for (int index = 0; index < frame.slots().size(); index++) {
                int x = frame.vertical() ? 0 : index * step;
                int y = frame.vertical() ? index * step : frame.textHeight();
                if (frame.hotbar() && frame.vertical()) drawHotbar(context, x, y, 1);

                Slot slot = frame.slots().get(index);
                int itemX = x + ICON_PADDING;
                int itemY = y + ICON_PADDING;
                if (slot.stack().isEmpty()) {
                    if (slot.emptyIcon() != null) {
                        context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, slot.emptyIcon(), itemX, itemY, ITEM_SIZE, ITEM_SIZE);
                    }
                    continue;
                }
                context.drawItem(slot.stack(), itemX, itemY);
                drawOverlays(context, client.textRenderer, slot.stack(), itemX, itemY);
                if (!slot.label().isEmpty()) drawDurability(context, client.textRenderer, slot, x, y, frame.vertical());
            }
        } finally {
            matrices.popMatrix();
        }
    }

    private static void drawHotbar(DrawContext context, int x, int y, int slots) {
        int bodyWidth = slots * HOTBAR_SLOT_STEP;
        context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, HOTBAR,
            HOTBAR_WIDTH, SLOT_SIZE, 0, 0, x, y, bodyWidth, SLOT_SIZE);
        context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, HOTBAR,
            HOTBAR_WIDTH, SLOT_SIZE, HOTBAR_WIDTH - 2, 0, x + bodyWidth, y, 2, SLOT_SIZE);
    }

    private static void drawDurability(DrawContext context, TextRenderer font, Slot slot, int x, int y, boolean vertical) {
        if (vertical) {
            context.drawTextWithShadow(font, slot.label(), x + SLOT_SIZE + TEXT_GAP,
                y + (SLOT_SIZE - font.fontHeight) / 2, 0xFFFFFFFF);
            return;
        }
        float scale = Math.min(1.0F, (HOTBAR_SLOT_STEP - 2.0F) / Math.max(1, slot.labelWidth()));
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(x + (SLOT_SIZE - slot.labelWidth() * scale) * 0.5F, font.fontHeight * (1.0F - scale));
            matrices.scale(scale, scale);
            context.drawTextWithShadow(font, slot.label(), 0, 0, 0xFFFFFFFF);
        } finally {
            matrices.popMatrix();
        }
    }

    private void drawOverlays(DrawContext context, TextRenderer font, ItemStack stack, int x, int y) {
        if (durabilityBar.enabled() && stack.isDamageable() && stack.isItemBarVisible()) {
            int barX = x + 2;
            int barY = y + 13;
            context.fill(barX, barY, barX + 13, barY + 2, 0xFF000000);
            context.fill(barX, barY, barX + stack.getItemBarStep(), barY + 1, 0xFF000000 | stack.getItemBarColor());
        }
        if (itemCount.enabled() && stack.getCount() > 1) {
            String count = Integer.toString(stack.getCount());
            context.drawTextWithShadow(font, count, x + 17 - font.getWidth(count), y + 9, 0xFFFFFFFF);
        }
    }

    private static Identifier emptyIcon(String name) {
        return Identifier.ofVanilla("container/slot/" + name);
    }

    private static ItemStack example(Item item, int durabilityPercent) {
        ItemStack stack = item.getDefaultStack();
        stack.setDamage(stack.getMaxDamage() * (100 - durabilityPercent) / 100);
        return stack;
    }
}
