package dev.asia.client.module;

import dev.asia.client.armorstatus.ArmorStatusHud;
import dev.asia.client.attackindicator.AttackIndicatorSettings;
import dev.asia.client.betterchat.BetterChat;
import dev.asia.client.blockhighlight.BlockHighlightSettings;
import dev.asia.client.config.ClientConfig;
import dev.asia.client.confirmedhit.ConfirmedHit;
import dev.asia.client.crosshair.CrosshairSettings;
import dev.asia.client.hitcolor.HitColorController;
import dev.asia.client.hitbox.Hitbox;
import dev.asia.client.hud.AsiaHud;
import dev.asia.client.hud.HopliteKillsHud;
import dev.asia.client.hud.ScoreboardHud;
import dev.asia.client.itemcounter.ItemCounterHud;
import dev.asia.client.itemscale.ArtifactDropScale;
import dev.asia.client.itemscale.DropItemScale;
import dev.asia.client.nametags.Nametags;
import dev.asia.client.nightvision.NightVision;
import dev.asia.client.particlechanger.ParticleChanger;
import dev.asia.client.ping.PingDisplay;
import dev.asia.client.reachdisplay.ReachDisplay;
import dev.asia.client.sprint.Sprint;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class ModuleManager {
    private final Map<String, ClientModule> modules = new LinkedHashMap<>();

    public ModuleManager() {
        register(new ClientModule("hit_color", "Hit Color", "Customize entity damage tint", ModuleCategory.COMBAT, false)
            .color("Color", "Default damage tint color", 0x4DFF0000)
            .setting(HitColorController.ARMOR_TINT, "Apply damage tint to equipped armor", true)
            .setting("Separate-Colors", "Use a color for each damage type", false)
            .group("Damage-Types...", "Damage type colors",
                ClientSetting.color("Melee", "Melee damage color", 0x4DFF0000),
                ClientSetting.color("Mace", "Mace damage color", 0x4DFF0000),
                ClientSetting.color("Ranged", "Ranged damage color", 0x4DFF0000),
                ClientSetting.color("Explosion", "Explosion damage color", 0x4DFF0000),
                ClientSetting.color("Magic", "Magic damage color", 0x4DFF0000),
                ClientSetting.color("Critical", "Critical hit damage color", 0x66CFA62B))
            .setting("Fade", "Fade the damage tint", false)
            .number("Fade-Duration", "Fade duration in ticks", 10.0D, 1.0D, 10.0D, 1.0D)
            .setting("Fade-Death", "Fade tint on dying entities", false));
        register(new ClientModule(ConfirmedHit.MODULE_ID, "ConfirmedHit",
            "Shows early hit feedback when the attack is likely to connect", ModuleCategory.COMBAT, false)
            .setting(ConfirmedHit.ENABLE_HITREG, "Enable predicted hit feedback", true)
            .number(ConfirmedHit.HITREG_DELAY, "Delay predicted hit feedback after attacking", 0, 0, 200, 1));
        register(new ClientModule(CrosshairSettings.MODULE_ID, "Custom Crosshair",
            "Customize the crosshair and its combat and flight effects", ModuleCategory.COMBAT, false));
        register(new ClientModule(AttackIndicatorSettings.MODULE_ID, "Attack Indicator",
            "Customize attack cooldown and item charge indicators", ModuleCategory.COMBAT, false));
        register(ReachDisplay.createModule());
        register(Hitbox.createModule());
        register(Nametags.createModule());
        register(BlockHighlightSettings.createModule());
        register(ParticleChanger.createModule());
        register(NightVision.createModule());
        register(new ClientModule("animatium", "Animatium", "Apply the swing offset during item use",
            ModuleCategory.VISUALS, true));
        register(new ClientModule("nickname", "Nickname", "Replace other players' names with Player aliases", ModuleCategory.VISUALS, false));
        register(new ClientModule(ArmorStatusHud.MODULE_ID, "Armor Status",
            "Show equipped armor and held items on the HUD", ModuleCategory.VISUALS, false)
            .enumValue("Style", "Appearance of armor and held item slots", "HOTBAR", "HOTBAR", "CLEAN")
            .enumValue("Layout", "Arrange equipment in a row or column", "HORIZONTAL", "HORIZONTAL", "VERTICAL")
            .enumValue("Durability", "Show remaining durability as a percentage or a number", "OFF", "OFF", "PERCENT", "REMAINING")
            .setting("Durability Bar", "Show the durability bar on damageable items", true)
            .setting("Main Hand", "Show the item in your main hand", false)
            .setting("Off Hand", "Show the item in your off hand", false)
            .setting("Hide Empty Slots", "Skip equipment slots with no item", false)
            .setting("Item Count", "Show item stack counts", false));
        register(new ClientModule("hud", "HUD", "Asid HUD configuration", ModuleCategory.VISUALS, true)
            .group("Array...", "Array options",
                ClientSetting.enumValue("Animation", "Animates array", "IN", "OFF", "IN", "IN_VERTICAL"),
                ClientSetting.number("Spacing", "Spacing of each module", 0.0D, 0.0D, 2.0D, 1.0D),
                ClientSetting.number("Background", "Background opacity", 60.0D, 0.0D, 255.0D, 1.0D),
                new ClientSetting("Enabled", "Enables array", true),
                ClientSetting.enumValue("Sort", "Array sorting", "WIDTH", "WIDTH", "ABC"),
                ClientSetting.color("Color", "Array color for static and wavy modes", 0xFF6F247F),
                ClientSetting.enumValue("Mode", "Array color mode", "WAVY", "STATIC", "WAVY", "RAINBOW", "RAINBOW_2", "CATEGORY", "TRANS", "HUD_PALETTE"),
                ClientSetting.enumValue("Bar", "Array bar mode", "NONE", "NONE", "LEFT", "RIGHT", "FULL"),
                ClientSetting.enumValue("Position", "Array position", "UP", "UP", "DOWN"))
            .group("Watermark...", "Watermark options",
                ClientSetting.string("Display", "Watermark text template", "Asid"),
                new ClientSetting("Enabled", "Enables watermark", true),
                ClientSetting.enumValue("Mode", "Watermark mode", "COLOR", "WHITE", "COLOR", "BREATH", "SOLID", "RAINBOW"))
            .group(ScoreboardHud.SETTINGS_GROUP, "Scoreboard options",
                new ClientSetting(ScoreboardHud.SERVER_IP_ENABLED_SETTING, "Enable the custom scoreboard address", true),
                ClientSetting.string(ScoreboardHud.SERVER_IP_SETTING, "Override the server address shown on the scoreboard", ""))
            .group("Information...", "HUD information",
                new ClientSetting("Vanilla-Font", "Use Minecraft's font for all HUD information", false),
                informationItem("Version", "Shows client version", true),
                informationItem("TPS", "Shows server tick rate", false),
                informationItem("Speed", "Shows movement speed", false),
                informationItem("Cords", "Shows coordinates", false),
                ClientSetting.group("Potions...", "Potion list options",
                    new ClientSetting("Enabled", "Shows active effects", false),
                    ClientSetting.enumValue("Mode", "Potion display mode", "NORMAL", "NORMAL", "CLARITY"),
                    new ClientSetting("Effect Icons", "Shows the vanilla icon for each potion effect", true),
                    ClientSetting.number("Background", "Black background opacity; 0 disables it", 150.0D, 0.0D, 255.0D, 1.0D),
                    new ClientSetting("Shadow", "Shows the potion background shadow", true)),
                informationItem("Ping", "Shows server latency", false),
                informationItem("FPS", "Shows frame rate", false),
                ClientSetting.group(Sprint.HUD_GROUP, "Movement status background",
                    ClientSetting.number("Background", "Black background opacity; 0 disables it", 0.0D, 0.0D, 255.0D, 1.0D)),
                ClientSetting.group("Direction...", "Compass options",
                    new ClientSetting("Enabled", "Shows the compass", false),
                    ClientSetting.number("Background", "Black background opacity; 0 disables it", 180.0D, 0.0D, 255.0D, 1.0D),
                    ClientSetting.number("Pos-X", "Compass center X", 150.0D, 0.0D, 4020.0D, 1.0D),
                    ClientSetting.number("Pos-Y", "Compass top Y", 150.0D, 0.0D, 4076.0D, 1.0D)))
            .group("Palette...", "Shared HUD and PvP GUI palette",
                ClientSetting.enumValue("Color Mode", "Sets the shared HUD and PvP GUI colors", "RAINBOW",
                    "RAINBOW", "CHROMA", "ASTOLFO", "CUSTOM1", "CUSTOM12", "CUSTOM123"),
                ClientSetting.number("Color Speed", "Speed of the palette animation", 0.9D, 0.5D, 1.5D, 0.05D),
                ClientSetting.number("Saturation", "Saturation of the palette colors", 50.0D, 0.0D, 100.0D, 1.0D),
                ClientSetting.number("Brightness", "Brightness of the palette colors", 100.0D, 0.0D, 100.0D, 1.0D),
                ClientSetting.color("Accent", "First custom palette color", 0xFF6F247F),
                ClientSetting.color("Accent 2", "Second custom palette color", 0xFFFFFFFF),
                ClientSetting.color("Accent 3", "Third custom palette color", 0xFFFFFFFF))
            .number("HUD-Scale", "Scale of HUD", 2.0D, 1.0D, 4.0D, 0.1D)
            .setting(AsiaHud.CACHING_SETTING, "Reuse HUD information for up to 50 ms between updates", false)
            .setting("Tab-Gui", "Tab gui", true)
            .setting("Text-Shadow", "Enable text shadow", true));
        register(new ClientModule("notification", "Notification", "Client notifications and display position", ModuleCategory.VISUALS, true)
            .enumValue("Mode", "Notification display mode", "normal", "normal", "Dynamic Island")
            .number("Pos-X", "Normal notification left edge (-1 for default)", -1.0D, -1.0D, 4096.0D, 1.0D)
            .number("Pos-Y", "Normal notification top edge (-1 for default)", -1.0D, -1.0D, 4096.0D, 1.0D));
        register(new ClientModule("zoom", "Zoom", "Allows you to smoothly zoom in and out.", ModuleCategory.VISUALS, true)
            .setting("Toggle Zoom", "Quickly pressing and releasing the key will toggle zoom", false)
            .setting("Smooth Zoom In/Out", "Add a transition when zooming in and out.", true)
            .setting("Scroll to Zoom", "Adjust the zoom depth using Mouse Scroll Wheel", false)
            .number("Scroll Zoom Speed", "", 1.0D, 0.25D, 5.0D, 0.0D)
            .number("Zoom Level", "Change the initial zoom depth.", 4.0D, 2.0D, 10.0D, 1.0D)
            .number("Zoomed Sensitivity", "Change the camera sensitivity when zoomed in.", 1.0D, 0.1D, 2.0D, 0.0D));
        register(new ClientModule("coolite", "Coolite", "Item cooldown icons and ready notifications", ModuleCategory.VISUALS, true)
            .number("Pos-X", "Horizontal position (screen per mille)", 100.0D, 0.0D, 1000.0D, 0.0D)
            .number("Pos-Y", "Vertical position (screen per mille)", 100.0D, 0.0D, 1000.0D, 0.0D)
            .number("Scale", "Cooldown HUD scale", 1.0D, 0.1D, 10.0D, 0.1D)
            .color("Progress Color", "Cooldown progress color", 0xFF6F247F)
            .enumValue("Style", "Cooldown indicator style", "SQUARE", "SQUARE", "CIRCLE")
            .enumValue("Direction", "Cooldown icon direction", "RIGHT", "RIGHT", "LEFT"));
        register(BetterChat.createModule());
        register(Sprint.createModule());
        register(new ClientModule("clickgui", "GUI", "ClickGUI appearance", ModuleCategory.OTHER, true)
            .enumValue("Interface", "GUI interface style", "PVP", "PVP", "CLASSIC")
            .enumValue("Language", "Language of the PvP GUI; Classic always uses English", "ZH_CN", "ZH_CN", "EN_US")
            .enumValue("Mode", "GUI mode", "DEFAULT", "DEFAULT", "TRANSPARENT")
            .number("Scale", "Scale of GUI", 1.0D, 0.5D, 2.0D, 0.1D)
            .setting("Category-Colors", "Category colors", true)
            .setting("Left-Align", "Left align settings", true));
        register(new ClientModule("music", "Music", "Open the music player", ModuleCategory.OTHER, false));
        register(PingDisplay.createModule());
        register(ItemCounterHud.createModule());
        register(DropItemScale.createModule());
        register(ArtifactDropScale.createModule());
        register(new ClientModule("waypoint", "Waypoint", "Named world coordinate markers", ModuleCategory.OTHER, true)
            .number("Scale", "Scale of waypoint labels", 0.5D, 0.1D, 3.0D, 0.1D));
        register(new ClientModule("airdrop_locating", "Airdrop locating", "Detect and mark airdrop coordinates",
            ModuleCategory.OTHER, false));
        register(new ClientModule("legendwatch", "LegendWatch", "Legendary item nameplate tracker", ModuleCategory.PLAYER, true)
            .group("Display...", "Legendary display options",
                new ClientSetting("Icons", "Show legendary icons", true),
                new ClientSetting("Transparent-Icons", "Use transparent legendary icons", true),
                new ClientSetting("Predicted", "Show predicted legendaries", true),
                ClientSetting.group("Midas-Display...", "Midas Sword progress display",
                    ClientSetting.enumValue("Mode", "Progress display", "SHARPNESS_ESTIMATE",
                        "SHARPNESS_ESTIMATE", "KILL_COUNT", "OFF")))
            .group("Tracking...", "Legendary tracking options",
                new ClientSetting("Gerald-Tracking", "Track Gerald's copied legendary", true)));
        register(new ClientModule(HopliteKillsHud.MODULE_ID, "Hoplite Kills",
                "Automatically show kills in Solo Royale and Civilization Royale", ModuleCategory.PLAYER, true)
            .number("Player Limit", "Number of players shown; the final slider step shows all", 3.0D, 1.0D, 11.0D, 1.0D)
            .color("Kill Count Color", "Text color for the Sx kill count", 0xFFFFFFFF)
            .setting("Track only after mining phase", "Ignore eliminations while the scoreboard shows the Mining Phase countdown", false)
            .number("Pos-X", "Horizontal HUD position", 0.0D, -2048.0D, 2048.0D, 1.0D)
            .number("Pos-Y", "Vertical HUD position", 10.0D, 0.0D, 4096.0D, 1.0D));
        register(new ClientModule("teammates", "Teammates", "Server-provided teammate markers", ModuleCategory.PLAYER, false)
            .setting("Show-Distance", "Show distance text above teammate markers", true)
            .number("Marker-Scale", "Teammate marker size", 1.0D, 0.1D, 5.0D, 0.1D)
            .number("Height-Offset", "Vertical marker offset", 0.0D, -5.0D, 10.0D, 0.1D)
            .number("Hide-Distance", "Hide teammate markers within this distance in meters", 20.0D, 0.0D, 256.0D, 1.0D));
    }

    private static ClientSetting informationItem(String name, String description, boolean enabled) {
        return ClientSetting.group(name + "...", description,
            new ClientSetting("Enabled", description, enabled),
            ClientSetting.number("Background", "Black background opacity; 0 disables it", 0.0D, 0.0D, 255.0D, 1.0D));
    }

    public void register(ClientModule module) {
        modules.put(module.id(), module);
    }

    public ClientModule get(String id) {
        return modules.get(id);
    }

    public Collection<ClientModule> all() {
        return modules.values();
    }

    public boolean isEnabled(String id) {
        ClientModule module = modules.get(id);
        return module != null && module.enabled();
    }

    public List<ClientModule> byCategory(ModuleCategory category) {
        return modules.values()
            .stream()
            .filter(module -> module.category() == category)
            .collect(Collectors.toList());
    }

    public void applyConfig(ClientConfig config) {
        migratePotionSettings(config);
        migrateInformationSettings(config);
        migrateZoomSettings(config);
        BetterChat.migrateSettings(config);
        modules.values().forEach(ClientModule::resetConfig);
        modules.get("zoom").setKeybind(GLFW.GLFW_KEY_C);
        config.modules.forEach((id, enabled) -> {
            ClientModule module = modules.get(id);
            if (module != null && enabled != null) {
                module.setEnabled(enabled);
            }
        });
        config.settings.forEach((key, enabled) -> {
            if (enabled != null && config.values.get(key) == null) {
                applyValue(key, enabled.toString(), true);
            }
        });
        config.values.forEach((key, value) -> applyValue(key, value, false));
        DropItemScale.applyConfig(modules.get(DropItemScale.MODULE_ID), config);
        ArtifactDropScale.applyConfig(modules.get(ArtifactDropScale.MODULE_ID), config);
    }

    private void applyValue(String key, String value, boolean legacyBoolean) {
        if (value == null) return;
        int separator = key.indexOf('.');
        if (separator < 0) return;
        ClientModule module = modules.get(key.substring(0, separator));
        if (module == null) return;

        String settingPath = key.substring(separator + 1);
        try {
            if ("$keybind".equals(settingPath) && !legacyBoolean) {
                module.setKeybind(readKeybind(value));
                return;
            }
            if ("legendwatch".equals(module.id()) && "Display.../Midas-Display".equals(settingPath)) {
                settingPath = "Display.../Midas-Display.../Mode";
            }
            ClientSetting setting = findSetting(module.settings(), settingPath);
            if (setting != null && (!legacyBoolean || setting.type() == ClientSetting.Type.BOOLEAN)) {
                setting.setValueString(value);
            }
        } catch (NumberFormatException ignored) {
            // Keep the default for malformed numeric values.
        }
    }

    private static int readKeybind(String value) {
        if (!value.startsWith("key.")) return Integer.parseInt(value);
        try {
            InputUtil.Key key = InputUtil.fromTranslationKey(value);
            return key.getCategory() == InputUtil.Type.MOUSE ? ClientModule.mouseKeybind(key.getCode()) : key.getCode();
        } catch (IllegalArgumentException ignored) {
            return GLFW.GLFW_KEY_UNKNOWN;
        }
    }

    private static void migrateZoomSettings(ClientConfig config) {
        String level = config.values.get("zoom.Level");
        if (level != null) config.values.putIfAbsent("zoom.Zoom Level", level);
        String scroll = config.values.get("zoom.Scroll");
        Boolean legacyScroll = config.settings.get("zoom.Scroll");
        if (scroll == null && legacyScroll != null) scroll = legacyScroll.toString();
        if (scroll != null && config.settings.get("zoom.Scroll to Zoom") == null) {
            config.values.putIfAbsent("zoom.Scroll to Zoom", scroll);
        }
    }

    private static void migratePotionSettings(ClientConfig config) {
        Map<String, String> legacyNames = Map.of(
            "Enabled", "Potions",
            "Background", "Potions-Shadow",
            "Shadow", "Potions-Shadow");
        legacyNames.forEach((name, legacyName) -> {
            String key = "hud.Information.../Potions.../" + name;
            if (config.values.containsKey(key)) return;
            String legacyKey = "hud.Information.../" + legacyName;
            String value = config.values.get(legacyKey);
            Boolean saved = config.settings.get(key);
            if (saved == null && value == null) saved = config.settings.get(legacyKey);
            if (saved != null) value = Boolean.toString(saved);
            if (value != null) config.values.put(key, value);
        });
    }

    private static void migrateInformationSettings(ClientConfig config) {
        for (String name : List.of("Version", "TPS", "Speed", "Cords", "Ping", "FPS")) {
            String oldKey = "hud.Information.../" + name;
            String newKey = oldKey + ".../Enabled";
            if (config.values.containsKey(newKey)) continue;
            String value = config.values.get(oldKey);
            Boolean saved = config.settings.get(oldKey);
            if (value == null && saved != null) {
                value = saved.toString();
            }
            if (value != null) config.values.put(newKey, value);
        }
        for (String group : List.of("Potions...", "Direction...")) {
            String key = "hud.Information.../" + group + "/Background";
            String value = config.values.get(key);
            Boolean saved = config.settings.get(key);
            if (value == null && saved != null) value = saved.toString();
            if ("true".equals(value) || "false".equals(value)) {
                config.values.put(key, "true".equals(value) ? (group.equals("Potions...") ? "150" : "180") : "0");
            }
        }
    }

    public void writeConfig(ClientConfig config) {
        modules.forEach((id, module) -> config.modules.put(id, module.enabled()));
        modules.forEach((id, module) -> writeSettings(config, id, module.settings(), ""));
        modules.forEach((id, module) -> config.values.put(id + ".$keybind", Integer.toString(module.keybind())));
    }

    private static void writeSettings(ClientConfig config, String moduleId, List<ClientSetting> settings, String parentPath) {
        for (ClientSetting setting : settings) {
            if (setting.type() == ClientSetting.Type.ACTION) continue;
            if (setting.type() == ClientSetting.Type.GROUP) {
                writeSettings(config, moduleId, setting.children(), parentPath + setting.name() + "/");
                continue;
            }
            String key = moduleId + "." + parentPath + setting.name();
            if (setting.type() == ClientSetting.Type.BOOLEAN) {
                config.settings.put(key, setting.enabled());
            }
            config.values.put(key, setting.valueString());
        }
    }

    private static ClientSetting findSetting(List<ClientSetting> settings, String path) {
        if (path.contains("/")) {
            String[] parts = path.split("/");
            List<ClientSetting> current = settings;
            for (int i = 0; i < parts.length - 1; i++) {
                ClientSetting group = findDirect(current, parts[i], ClientSetting.Type.GROUP);
                if (group == null) return null;
                current = group.children();
            }
            return findDirect(current, parts[parts.length - 1], null);
        }
        List<ClientSetting> matches = new ArrayList<>();
        collectNamed(settings, path, matches);
        return matches.size() == 1 ? matches.getFirst() : null;
    }

    private static ClientSetting findDirect(List<ClientSetting> settings, String name, ClientSetting.Type type) {
        return settings.stream()
            .filter(setting -> setting.name().equals(name) && (type == null || setting.type() == type))
            .findFirst()
            .orElse(null);
    }

    private static void collectNamed(List<ClientSetting> settings, String name, List<ClientSetting> matches) {
        for (ClientSetting setting : settings) {
            if (setting.type() != ClientSetting.Type.GROUP && setting.name().equals(name)) matches.add(setting);
            collectNamed(setting.children(), name, matches);
        }
    }
}
