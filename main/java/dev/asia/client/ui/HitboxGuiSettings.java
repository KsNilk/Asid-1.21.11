package dev.asia.client.ui;

import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class HitboxGuiSettings {
    private final Map<ClientSetting, CategorySettings> categories = new HashMap<>();
    private final Map<ClientSetting, Label> labels = new HashMap<>();
    private final List<ClientSetting> root;
    private final List<ClientSetting> classic;

    HitboxGuiSettings(ClientModule module) {
        ClientSetting general = module.findGroup("General...");
        List<ClientSetting> common = commonSettings(general);

        List<ClientSetting> entityTypes = new ArrayList<>();
        List<ClientSetting> extra = new ArrayList<>();
        for (ClientSetting setting : module.settings()) {
            if (setting.type() != ClientSetting.Type.GROUP) {
                extra.add(setting);
            } else if (setting != general) {
                entityTypes.add(setting);
                categories.put(setting, categorySettings(setting));
            }
        }
        extra.addAll(otherSettings(general, common));

        ClientSetting more = group("More settings", "Fine-tune hitbox appearance and behavior", extra);
        List<ClientSetting> settings = new ArrayList<>(common);
        settings.add(group("Entity types", "Set a different hitbox style for each entity type", entityTypes));
        settings.add(more);
        root = List.copyOf(settings);

        List<ClientSetting> classicSettings = new ArrayList<>(common);
        classicSettings.removeIf(setting -> setting.type() == ClientSetting.Type.COLOR);
        classicSettings.add(more);
        classic = List.copyOf(classicSettings);
    }

    List<ClientSetting> root() {
        return root;
    }

    List<ClientSetting> classic() {
        return classic;
    }

    List<ClientSetting> children(ClientSetting group) {
        CategorySettings category = categories.get(group);
        if (category == null) return group.children();
        return category.override().enabled() ? category.custom() : category.inherited();
    }

    String name(ClientSetting setting, boolean chinese) {
        Label label = labels.get(setting);
        return label == null ? PvpGuiText.settingName(setting, chinese)
            : PvpGuiText.text(chinese, label.chinese(), label.english());
    }

    static boolean isInheritanceSwitch(ClientSetting setting) {
        return setting.name().equals("Override-General");
    }

    private CategorySettings categorySettings(ClientSetting category) {
        ClientSetting override = child(category, "Override-General");
        List<ClientSetting> common = commonSettings(category);

        List<ClientSetting> inherited = new ArrayList<>();
        inherited.add(override);
        category.children().stream().filter(setting -> setting.name().equals("Show-Grounded"))
            .forEach(inherited::add);

        List<ClientSetting> custom = new ArrayList<>(inherited);
        custom.addAll(common);
        List<ClientSetting> extras = otherSettings(category, common);
        extras.removeAll(inherited);
        custom.add(group("More settings", "Fine-tune hitbox appearance and behavior", extras));
        return new CategorySettings(override, List.copyOf(inherited), List.copyOf(custom));
    }

    private List<ClientSetting> commonSettings(ClientSetting category) {
        ClientSetting outline = child(category, "Outline...");
        return List.of(
            label(child(category, "Show"), "显示时机", "Show when"),
            label(child(outline, "Enabled"), "显示外框", "Show outline"),
            label(child(outline, "Thickness"), "外框粗细", "Outline width"),
            label(child(outline, "Color"), "外框颜色", "Outline color"),
            label(child(child(category, "Eye-Height..."), "Enabled"), "显示眼睛高度线", "Eye-height line"),
            label(child(child(category, "View-Ray..."), "Enabled"), "显示朝向线", "Look direction")
        );
    }

    private static List<ClientSetting> otherSettings(ClientSetting category, List<ClientSetting> common) {
        List<ClientSetting> extras = new ArrayList<>();
        for (ClientSetting setting : category.children()) {
            if (common.contains(setting) || isInheritanceSwitch(setting)) continue;
            if (setting.type() == ClientSetting.Type.GROUP) {
                List<ClientSetting> children = setting.children().stream()
                    .filter(child -> !common.contains(child)).toList();
                extras.add(group(setting.name(), setting.description(), children));
            } else {
                extras.add(setting);
            }
        }
        return extras;
    }

    private ClientSetting label(ClientSetting setting, String chinese, String english) {
        labels.put(setting, new Label(chinese, english));
        return setting;
    }

    private static ClientSetting group(String name, String description, List<ClientSetting> children) {
        return ClientSetting.group(name, description, children.toArray(ClientSetting[]::new));
    }

    private static ClientSetting child(ClientSetting parent, String name) {
        return parent.children().stream().filter(setting -> setting.name().equals(name)).findFirst().orElseThrow();
    }

    private record CategorySettings(ClientSetting override, List<ClientSetting> inherited, List<ClientSetting> custom) {
    }

    private record Label(String chinese, String english) {
    }
}
