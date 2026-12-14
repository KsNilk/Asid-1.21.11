package dev.asia.client.command;

import dev.asia.client.AsiaClient;
import dev.asia.client.module.ClientModule;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public final class BindCommand {
    private static final String USAGE = "Usage: .bind <module> <key|NONE> (example: .bind Coolite R)";

    private BindCommand() {
    }

    public static void initialize() {
        ClientSendMessageEvents.ALLOW_CHAT.register(BindCommand::allowChat);
    }

    private static boolean allowChat(String message) {
        String[] parts = message.strip().split("\\s+", 2);
        if (!parts[0].equalsIgnoreCase(".bind")) return true;
        if (parts.length < 2) {
            feedback(USAGE);
            return false;
        }
        String[] arguments = parts[1].split("\\s+");
        if (arguments.length < 2) {
            feedback(USAGE);
            return false;
        }
        String keyName = arguments[arguments.length - 1];
        String moduleName = parts[1].substring(0, parts[1].length() - keyName.length()).strip();
        if (moduleName.length() >= 2 && moduleName.startsWith("\"") && moduleName.endsWith("\"")) {
            moduleName = moduleName.substring(1, moduleName.length() - 1);
        }
        String lookup = normalizeModuleName(moduleName);
        ClientModule module = AsiaClient.get().modules().all().stream()
            .filter(candidate -> normalizeModuleName(candidate.id()).equals(lookup)
                || normalizeModuleName(candidate.name()).equals(lookup))
            .findFirst().orElse(null);
        if (module == null) {
            feedback("Unknown module: " + moduleName);
            return false;
        }
        if (keyName.equalsIgnoreCase("NONE")) {
            AsiaClient.get().setModuleKeybind(module, -1);
            feedback("Unbound " + module.name());
            return false;
        }
        InputUtil.Key key;
        try {
            key = parseKey(keyName);
        } catch (IllegalArgumentException exception) {
            feedback("Unknown keyboard key: " + keyName + ". Use names like R, F6, RSHIFT or NUMPAD1.");
            return false;
        }
        AsiaClient.get().setModuleKeybind(module, key.getCode());
        feedback("Bound " + module.name() + " to " + key.getLocalizedText().getString());
        return false;
    }

    private static String normalizeModuleName(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[\\s_-]+", "");
    }

    private static InputUtil.Key parseKey(String name) {
        String keyName = name.toLowerCase(Locale.ROOT).replace('_', '.');
        if (keyName.startsWith("key.keyboard.")) keyName = keyName.substring(13);
        keyName = switch (keyName) {
            case "shift", "lshift", "leftshift" -> "left.shift";
            case "rshift", "rightshift" -> "right.shift";
            case "ctrl", "control", "lctrl", "leftctrl", "lcontrol" -> "left.control";
            case "rctrl", "rightctrl", "rcontrol" -> "right.control";
            case "alt", "lalt", "leftalt" -> "left.alt";
            case "ralt", "rightalt" -> "right.alt";
            case "esc" -> "escape";
            case "return" -> "enter";
            case "del" -> "delete";
            case "ins" -> "insert";
            case "pgup", "pageup" -> "page.up";
            case "pgdn", "pagedown" -> "page.down";
            case "capslock" -> "caps.lock";
            case "numlock" -> "num.lock";
            case "scrolllock" -> "scroll.lock";
            case "grave", "`" -> "grave.accent";
            case "-" -> "minus";
            case "=" -> "equal";
            case "[" -> "left.bracket";
            case "]" -> "right.bracket";
            case ";" -> "semicolon";
            case "'" -> "apostrophe";
            case "," -> "comma";
            case "." -> "period";
            case "/" -> "slash";
            case "\\" -> "backslash";
            default -> keyName;
        };
        if (keyName.startsWith("numpad")) {
            keyName = "keypad." + keyName.substring(6).replaceFirst("^\\.", "");
        } else if (keyName.startsWith("kp.")) {
            keyName = "keypad." + keyName.substring(3);
        }
        InputUtil.Key key = InputUtil.fromTranslationKey("key.keyboard." + keyName);
        if (key.getCategory() != InputUtil.Type.KEYSYM || key.getCode() < GLFW.GLFW_KEY_SPACE
            || key.getCode() > GLFW.GLFW_KEY_LAST || key.getTranslationKey().matches("key\\.keyboard\\.[0-9]{2,}")) {
            throw new IllegalArgumentException("Unknown keyboard key");
        }
        return key;
    }

    private static void feedback(String message) {
        MinecraftClient.getInstance().inGameHud.getChatHud().addMessage(Text.literal("[Asid] " + message));
    }
}
