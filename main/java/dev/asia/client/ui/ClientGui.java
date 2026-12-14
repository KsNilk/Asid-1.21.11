package dev.asia.client.ui;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public final class ClientGui {
    private ClientGui() {
    }

    public static Screen create() {
        return create(null);
    }

    public static Screen create(Screen parent) {
        return isPvp() ? new PvpClickGuiScreen(parent) : new AsiaClickGuiScreen(parent);
    }

    public static boolean isPvp() {
        ClientSetting setting = setting("Interface");
        return setting == null || !"CLASSIC".equals(setting.option());
    }

    public static boolean isChinese() {
        ClientSetting setting = setting("Language");
        return setting == null || "ZH_CN".equals(setting.option());
    }

    public static void setLanguage(boolean chinese) {
        ClientSetting setting = setting("Language");
        if (setting != null) {
            setting.setOption(chinese ? "ZH_CN" : "EN_US");
            AsiaClient.get().saveConfig();
        }
    }

    public static String keyName(int key) {
        if (key == -1) return "Not bound";
        if (ClientModule.isMouseKeybind(key)) return "Mouse " + (ClientModule.mouseButton(key) + 1);
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
        if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) return "Numpad " + (key - GLFW.GLFW_KEY_KP_0);
        String name = GLFW.glfwGetKeyName(key, 0);
        if (name != null) return name.toUpperCase(Locale.ROOT);
        return switch (key) {
            case GLFW.GLFW_KEY_SPACE -> "Space";
            case GLFW.GLFW_KEY_ESCAPE -> "Escape";
            case GLFW.GLFW_KEY_ENTER -> "Enter";
            case GLFW.GLFW_KEY_TAB -> "Tab";
            case GLFW.GLFW_KEY_BACKSPACE -> "Backspace";
            case GLFW.GLFW_KEY_INSERT -> "Insert";
            case GLFW.GLFW_KEY_DELETE -> "Delete";
            case GLFW.GLFW_KEY_RIGHT -> "Right";
            case GLFW.GLFW_KEY_LEFT -> "Left";
            case GLFW.GLFW_KEY_DOWN -> "Down";
            case GLFW.GLFW_KEY_UP -> "Up";
            case GLFW.GLFW_KEY_PAGE_UP -> "Page Up";
            case GLFW.GLFW_KEY_PAGE_DOWN -> "Page Down";
            case GLFW.GLFW_KEY_HOME -> "Home";
            case GLFW.GLFW_KEY_END -> "End";
            case GLFW.GLFW_KEY_CAPS_LOCK -> "Caps Lock";
            case GLFW.GLFW_KEY_SCROLL_LOCK -> "Scroll Lock";
            case GLFW.GLFW_KEY_NUM_LOCK -> "Num Lock";
            case GLFW.GLFW_KEY_PRINT_SCREEN -> "Print Screen";
            case GLFW.GLFW_KEY_PAUSE -> "Pause";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "Left Shift";
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "Right Shift";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "Left Ctrl";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "Right Ctrl";
            case GLFW.GLFW_KEY_LEFT_ALT -> "Left Alt";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "Right Alt";
            case GLFW.GLFW_KEY_LEFT_SUPER -> "Left Super";
            case GLFW.GLFW_KEY_RIGHT_SUPER -> "Right Super";
            case GLFW.GLFW_KEY_MENU -> "Menu";
            case GLFW.GLFW_KEY_KP_ENTER -> "Numpad Enter";
            case GLFW.GLFW_KEY_KP_DECIMAL -> "Numpad .";
            case GLFW.GLFW_KEY_KP_ADD -> "Numpad +";
            case GLFW.GLFW_KEY_KP_SUBTRACT -> "Numpad -";
            case GLFW.GLFW_KEY_KP_MULTIPLY -> "Numpad *";
            case GLFW.GLFW_KEY_KP_DIVIDE -> "Numpad /";
            case GLFW.GLFW_KEY_KP_EQUAL -> "Numpad =";
            default -> "Key " + key;
        };
    }

    private static ClientSetting setting(String name) {
        AsiaClient asia = AsiaClient.get();
        ClientModule module = asia == null ? null : asia.modules().get("clickgui");
        return module == null ? null : module.settings().stream()
            .filter(setting -> name.equals(setting.name()))
            .findFirst()
            .orElse(null);
    }
}
