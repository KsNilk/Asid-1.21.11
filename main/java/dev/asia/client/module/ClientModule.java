package dev.asia.client.module;

import dev.asia.client.music.MusicController;

import java.util.ArrayList;
import java.util.List;

public final class ClientModule {
    private final String id;
    private final String name;
    private final String description;
    private final ModuleCategory category;
    private final List<ClientSetting> settings = new ArrayList<>();
    private final boolean defaultEnabled;
    private boolean enabled;
    private int keybind = -1;

    public ClientModule(String id, String name, String description, ModuleCategory category, boolean enabled) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = category;
        this.defaultEnabled = enabled;
        this.enabled = enabled;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public ModuleCategory category() {
        return category;
    }

    public boolean enabled() {
        return enabled;
    }

    public int keybind() {
        return keybind;
    }

    public static int mouseKeybind(int button) {
        return button >= 0 && button <= 7 ? -button - 2 : -1;
    }

    public static boolean isMouseKeybind(int keybind) {
        return keybind >= -9 && keybind <= -2;
    }

    public static int mouseButton(int keybind) {
        return -keybind - 2;
    }

    public void setKeybind(int keybind) {
        this.keybind = (keybind >= 32 && keybind <= 348) || isMouseKeybind(keybind) ? keybind : -1;
    }

    public void toggle() {
        if (id.equals("music")) {
            MusicController.open();
            return;
        }
        enabled = !enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    void resetConfig() {
        enabled = defaultEnabled;
        keybind = -1;
        settings.forEach(ClientSetting::resetValue);
    }

    public ClientModule setting(String name, String description, boolean enabled) {
        settings.add(new ClientSetting(name, description, enabled));
        return this;
    }

    public ClientModule group(String name, String description, ClientSetting... children) {
        settings.add(ClientSetting.group(name, description, children));
        return this;
    }

    public ClientModule action(String name, String description, Runnable action) {
        settings.add(ClientSetting.action(name, description, action));
        return this;
    }

    public ClientModule number(String name, String description, double value, double min, double max, double step) {
        settings.add(ClientSetting.number(name, description, value, min, max, step));
        return this;
    }

    public ClientModule enumValue(String name, String description, String value, String... options) {
        settings.add(ClientSetting.enumValue(name, description, value, options));
        return this;
    }

    public ClientModule color(String name, String description, int argb) {
        settings.add(ClientSetting.color(name, description, argb));
        return this;
    }

    public List<ClientSetting> settings() {
        return settings;
    }

    public boolean setting(String name, boolean fallback) {
        return settings.stream()
            .filter(setting -> setting.name().equals(name))
            .findFirst()
            .map(ClientSetting::enabled)
            .orElse(fallback);
    }

    public double number(String name, double fallback) {
        return settings.stream()
            .filter(setting -> setting.type() == ClientSetting.Type.NUMBER && setting.name().equals(name))
            .findFirst()
            .map(ClientSetting::number)
            .orElse(fallback);
    }

    public void setNumber(String name, double value) {
        settings.stream()
            .filter(setting -> setting.type() == ClientSetting.Type.NUMBER && setting.name().equals(name))
            .findFirst()
            .ifPresent(setting -> setting.setNumber(value));
    }

    public ClientSetting findGroup(String name) {
        return findGroup(settings, name);
    }

    public ClientSetting findChild(String group, String name) {
        ClientSetting parent = findGroup(group);
        if (parent == null) {
            return null;
        }
        return findSetting(parent.children(), name);
    }

    private static ClientSetting findGroup(List<ClientSetting> settings, String name) {
        for (ClientSetting setting : settings) {
            if (setting.type() == ClientSetting.Type.GROUP && setting.name().equals(name)) return setting;
            ClientSetting nested = findGroup(setting.children(), name);
            if (nested != null) return nested;
        }
        return null;
    }

    private static ClientSetting findSetting(List<ClientSetting> settings, String name) {
        for (ClientSetting setting : settings) {
            if (setting.name().equals(name)) return setting;
            ClientSetting nested = findSetting(setting.children(), name);
            if (nested != null) return nested;
        }
        return null;
    }
}
