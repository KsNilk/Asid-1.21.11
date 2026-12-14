package dev.asia.client.attackindicator;

import dev.asia.client.AsiaClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

import java.util.EnumSet;
import java.util.Set;

public final class AttackIndicatorSettings {
    public static final String MODULE_ID = "attack_indicator";
    public static final int MAX_OFFSET = 200;

    public Style style = Style.VANILLA_CROSSHAIR;
    public boolean horizontal = true;
    public boolean showIcon = true;
    public boolean alwaysShow = true;
    public boolean showInHudEditor = true;
    public boolean lockToVanillaPosition;
    public boolean background;
    public boolean border;
    public boolean vanillaBlending;
    public boolean dynamicColor;
    public int color = 0xFFFFFFFF;
    public int lowColor = 0xFFFF4444;
    public int highColor = 0xFF44FF66;
    public int backgroundColor = 0x6F000000;
    public int borderColor = 0x9F000000;
    public int borderThickness = 1;
    public int offsetX;
    public int offsetY;
    public float scale = 1.0F;
    public Sound vanillaSound = Sound.OFF;
    public Sound customSound = Sound.OFF;
    public Set<Channel> channels = defaultChannels();

    public enum Style {
        VANILLA_CROSSHAIR, VANILLA_HOTBAR, PROGRESS, CHECK, DOT;

        public boolean isVanilla() {
            return this == VANILLA_CROSSHAIR || this == VANILLA_HOTBAR;
        }
    }

    public enum Channel {
        SWORDS, AXES, PICKAXES, SHOVELS, NON_WEAPONS, ENDER_PEARL, CHORUS_FRUIT, BOW, TRIDENT,
        SPEAR, SHIELD, WIND_CHARGE, CONSUMABLE, STORAGE, SLEEP, BLOCK_BREAKING
    }

    public enum Sound {
        OFF, CLICK, PLING, CHIME
    }

    public static AttackIndicatorSettings get() {
        return AsiaClient.get().config().attackIndicatorSettings;
    }

    public static boolean isEnabled() {
        AsiaClient client = AsiaClient.get();
        return client != null && client.modules().isEnabled(MODULE_ID);
    }

    public static void save() {
        AsiaClient.get().saveConfig();
    }

    public void normalize() {
        if (style == null) style = Style.VANILLA_CROSSHAIR;
        if (vanillaSound == null) vanillaSound = Sound.OFF;
        if (customSound == null) customSound = Sound.OFF;
        if (channels == null) channels = defaultChannels();
        else channels.removeIf(channel -> channel == null);
        borderThickness = Math.clamp(borderThickness, 1, 3);
        offsetX = Math.clamp(offsetX, -MAX_OFFSET, MAX_OFFSET);
        offsetY = Math.clamp(offsetY, -MAX_OFFSET, MAX_OFFSET);
        scale = Float.isFinite(scale) ? Math.clamp(scale, 0.5F, 3.0F) : 1.0F;
    }

    private static Set<Channel> defaultChannels() {
        return EnumSet.of(Channel.SWORDS, Channel.AXES, Channel.PICKAXES, Channel.SHOVELS, Channel.TRIDENT, Channel.SPEAR);
    }

    public void playSound(Sound sound) {
        RegistryEntry<SoundEvent> event = switch (sound) {
            case OFF -> null;
            case CLICK -> SoundEvents.UI_BUTTON_CLICK;
            case PLING -> SoundEvents.BLOCK_NOTE_BLOCK_PLING;
            case CHIME -> SoundEvents.BLOCK_NOTE_BLOCK_CHIME;
        };
        if (event != null) {
            MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(event, 1.0F));
        }
    }
}
