package dev.asia.client.hitbox;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.Npc;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.entity.decoration.MannequinEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.AbstractFireballEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.WitherSkullEntity;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class Hitbox {
    public enum Category {
        GENERAL("General"), PLAYER("Players"), SELF("Self"), MOB("Mobs"), MONSTER("Monsters"),
        PROJECTILE("Projectiles"), ARROW("Arrows"), FIREBALL("Fireballs"), WITHER_SKULL("Wither Skulls"),
        FRAME("Frames"), ARMOR_STAND("Armor Stands"), ITEM("Items"), END_CRYSTAL("End Crystals"), XP("XP Orbs");

        final String label;

        Category(String label) {
            this.label = label;
        }
    }

    public record Element(boolean enabled, int color, int hoverColor, int iframeColor, float thickness) {
        int color(boolean hovered, boolean iframe) {
            return iframe ? iframeColor : hovered ? hoverColor : color;
        }
    }

    public record Style(String condition, boolean dashed, int dashFactor, boolean drawOverEntity,
                        boolean hoverColor, boolean iframeColor, Element outline, Element sides,
                        Element eyeHeight, Element viewRay) {
        boolean visible() {
            return !"Never".equals(condition)
                && (outline.enabled || sides.enabled || eyeHeight.enabled || viewRay.enabled);
        }
    }

    private Hitbox() {
    }

    public static ClientModule createModule() {
        ClientModule module = new ClientModule("hitbox", "Hitbox", "Custom entity hitboxes", ModuleCategory.VISUALS, false)
            .setting("Hide-with-HUD", "Hide hitboxes when the HUD is hidden with F1", true)
            .setting("Hide-NPCs", "Hide hitboxes for NPCs, unlisted players, displays and interactions", false)
            .setting("Thin-with-Distance", "Let distant lines thin down to one screen pixel", true)
            .setting("Toggled", "Visibility for the Toggled condition; also switched with F3+B", false)
            .setting("Retain-Toggle", "Remember the F3+B toggle across restarts", true);
        for (Category category : Category.values()) {
            ClientSetting group = categorySettings(category);
            module.settings().add(group);
        }
        return module;
    }

    private static ClientSetting categorySettings(Category category) {
        var settings = new java.util.ArrayList<ClientSetting>();
        if (category != Category.GENERAL) {
            settings.add(new ClientSetting("Override-General", "Use this category's settings instead of General", false));
        }
        settings.add(ClientSetting.enumValue("Show", "When to show these hitboxes", "Always",
            "Always", "Toggled", "Hovered", "Never"));
        settings.add(ClientSetting.enumValue("Line-Style", "Outline, eye height and view ray style", "Normal", "Normal", "Dashed"));
        settings.add(ClientSetting.number("Dash-Factor", "Length of each dash", 10, 1, 20, 1));
        settings.add(new ClientSetting("Draw-over-Entity", "Draw over the owning entity while respecting blocks in the way", false));
        settings.add(new ClientSetting("Hover-Color", "Use separate colors for the entity under the crosshair", false));
        settings.add(new ClientSetting("I-Frame-Color", "Use separate colors during hurt invulnerability frames", false));
        if (category == Category.ARROW) {
            settings.add(new ClientSetting("Show-Grounded", "Draw arrows embedded in blocks", true));
        }
        settings.add(elementSettings("Outline...", true, 0xFFFFFFFF, true));
        settings.add(elementSettings("Sides...", false, 0x3FFFFFFF, false));
        settings.add(elementSettings("Eye-Height...", true, 0xFFFF0000, true));
        settings.add(elementSettings("View-Ray...", true, 0xFF0000FF, true));
        return ClientSetting.group(category.label + "...", "Hitbox settings for " + category.label.toLowerCase(),
            settings.toArray(ClientSetting[]::new));
    }

    private static ClientSetting elementSettings(String name, boolean enabled, int color, boolean thickness) {
        var children = new java.util.ArrayList<>(List.of(
            new ClientSetting("Enabled", "Draw this hitbox element", enabled),
            ClientSetting.color("Color", "Normal color and opacity", color),
            ClientSetting.color("Hover-Color", "Color when the entity is under the crosshair", color),
            ClientSetting.color("I-Frame-Color", "Color while the entity is in hurt invulnerability frames", (color & 0xFF000000) | 0xFF5555)));
        if (thickness) {
            children.add(ClientSetting.number("Thickness", "Line width as a multiple of vanilla's 2.5 pixels", 1, 0.5, 3, 0.25));
        }
        return ClientSetting.group(name, "Appearance of this element", children.toArray(ClientSetting[]::new));
    }

    public static void initialize() {
        ClientModule module = module();
        if (module != null && !module.setting("Retain-Toggle", true)) {
            setting(module.settings(), "Toggled").setEnabled(false);
        }
    }

    public static boolean enabled() {
        ClientModule module = module();
        return module != null && module.enabled();
    }

    public static boolean drawingEnabled(MinecraftClient client) {
        ClientModule module = module();
        return module != null && module.enabled() && client.world != null && client.player != null
            && !client.hasReducedDebugInfo() && !(module.setting("Hide-with-HUD", true) && client.options.hudHidden);
    }

    public static void toggleDrawing() {
        ClientModule module = module();
        if (module == null) return;
        setting(module.settings(), "Toggled").toggle();
        AsiaClient.get().saveConfig();
    }

    static boolean toggled() {
        return module().setting("Toggled", false);
    }

    static boolean thinWithDistance() {
        return module().setting("Thin-with-Distance", true);
    }

    static boolean hideNpcs() {
        return module().setting("Hide-NPCs", false);
    }

    static boolean showGrounded() {
        return setting(module().findGroup("Arrows...").children(), "Show-Grounded").enabled();
    }

    static Map<Category, Style> styles() {
        Map<Category, Style> styles = new EnumMap<>(Category.class);
        ClientModule module = module();
        Style general = readStyle(module.findGroup("General...").children());
        styles.put(Category.GENERAL, general);
        for (Category category : Category.values()) {
            if (category == Category.GENERAL) continue;
            List<ClientSetting> children = module.findGroup(category.label + "...").children();
            styles.put(category, setting(children, "Override-General").enabled() ? readStyle(children) : general);
        }
        return styles;
    }

    private static Style readStyle(List<ClientSetting> settings) {
        return new Style(setting(settings, "Show").option(), "Dashed".equals(setting(settings, "Line-Style").option()),
            (int) setting(settings, "Dash-Factor").number(), setting(settings, "Draw-over-Entity").enabled(),
            setting(settings, "Hover-Color").enabled(), setting(settings, "I-Frame-Color").enabled(),
            readElement(setting(settings, "Outline...").children()), readElement(setting(settings, "Sides...").children()),
            readElement(setting(settings, "Eye-Height...").children()), readElement(setting(settings, "View-Ray...").children()));
    }

    private static Element readElement(List<ClientSetting> settings) {
        ClientSetting thickness = settings.stream().filter(setting -> setting.name().equals("Thickness")).findFirst().orElse(null);
        return new Element(setting(settings, "Enabled").enabled(), setting(settings, "Color").color(),
            setting(settings, "Hover-Color").color(), setting(settings, "I-Frame-Color").color(),
            thickness == null ? 1 : (float) thickness.number());
    }

    private static ClientSetting setting(List<ClientSetting> settings, String name) {
        return settings.stream().filter(setting -> setting.name().equals(name)).findFirst().orElseThrow();
    }

    static boolean shouldHideWithNpcs(Entity entity, MinecraftClient client) {
        if (entity instanceof Npc || entity instanceof MannequinEntity
            || entity instanceof DisplayEntity || entity instanceof InteractionEntity) return true;
        if (!(entity instanceof OtherClientPlayerEntity)) return false;
        var network = client.getNetworkHandler();
        if (network == null) return false;
        var entry = network.getPlayerListEntry(entity.getUuid());
        return entry == null || !network.getListedPlayerListEntries().contains(entry);
    }

    static Category category(Entity entity, MinecraftClient client) {
        if (entity == client.player) return Category.SELF;
        if (entity instanceof PlayerEntity) return Category.PLAYER;
        if (entity instanceof Monster) return Category.MONSTER;
        if (entity instanceof MobEntity) return Category.MOB;
        if (entity instanceof WitherSkullEntity) return Category.WITHER_SKULL;
        if (entity instanceof PersistentProjectileEntity) return Category.ARROW;
        if (entity instanceof AbstractFireballEntity) return Category.FIREBALL;
        if (entity instanceof ProjectileEntity) return Category.PROJECTILE;
        if (entity instanceof AbstractDecorationEntity) return Category.FRAME;
        if (entity instanceof ArmorStandEntity) return Category.ARMOR_STAND;
        if (entity instanceof ItemEntity) return Category.ITEM;
        if (entity instanceof EndCrystalEntity) return Category.END_CRYSTAL;
        if (entity instanceof ExperienceOrbEntity) return Category.XP;
        return Category.GENERAL;
    }

    private static ClientModule module() {
        return AsiaClient.get() == null ? null : AsiaClient.get().modules().get("hitbox");
    }
}
